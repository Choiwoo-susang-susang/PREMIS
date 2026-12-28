package com.premis.domain.masterlease.service;

/*
 * 1227_김주형_마스터리스 계약서 첨부, 교체, 다운로드 테스트 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.masterlease.dto.MasterLeaseFileResponse;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.storage.LocalFileStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 파일 정리는 커밋된 뒤에 일어나므로 테스트를 트랜잭션으로 묶지 않는다
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, MasterLeaseFileService.class, LocalFileStorage.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MasterLeaseFileServiceTest {

    private static final byte[] PDF = "%PDF-1.7 test".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};

    @TempDir
    static Path root;

    @Autowired
    private MasterLeaseFileService masterLeaseFileService;
    @Autowired
    private MasterLeaseRepository masterLeaseRepository;
    @Autowired
    private BuildingRepository buildingRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long masterLeaseId;

    @DynamicPropertySource
    static void storageRoot(DynamicPropertyRegistry registry) {
        registry.add("premis.storage.root", () -> root.toString());
    }

    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        masterLeaseId = masterLeaseRepository.save(new MasterLease(buildingRepository.findById(1L).orElseThrow(),
                LocalDate.of(2027, 1, 1), LocalDate.of(2029, 12, 31), BigDecimal.TEN, BigDecimal.ZERO,
                null, null, 1L)).getId();
    }

    @AfterEach
    void cleanUp() throws IOException {
        masterLeaseRepository.deleteAll();
        jdbc.update("delete from app.building");
        jdbc.update("delete from app.owner");
        for (Path file : files()) {
            Files.delete(file);
        }
    }

    @Test
    @DisplayName("첨부하면 마스터리스에 경로가 기록되고 같은 파일을 내려받는다")
    void attachesAndDownloads() throws IOException {
        MasterLeaseFileResponse response = masterLeaseFileService.attachFile(masterLeaseId, PDF);

        assertThat(response.fileName()).isEqualTo("마스터리스_계약서_" + masterLeaseId + ".pdf");
        assertThat(response.size()).isEqualTo(PDF.length);
        assertThat(savedPath()).startsWith("master-leases/").endsWith(".pdf");
        ContractFile file = masterLeaseFileService.getFile(masterLeaseId);
        assertThat(file.mediaType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(file.resource().getContentAsByteArray()).isEqualTo(PDF);
    }

    @Test
    @DisplayName("다시 첨부하면 새 파일로 바뀌고 옛 파일은 지워진다")
    void replacesFile() throws IOException {
        masterLeaseFileService.attachFile(masterLeaseId, PDF);
        masterLeaseFileService.attachFile(masterLeaseId, JPG);

        assertThat(savedPath()).endsWith(".jpg");
        assertThat(files()).hasSize(1);
        assertThat(masterLeaseFileService.getFile(masterLeaseId).resource().getContentAsByteArray()).isEqualTo(JPG);
    }

    @Test
    @DisplayName("DB 저장이 취소되면 옛 파일은 남고 새 파일만 지워진다")
    void keepsOldFileOnRollback() throws IOException {
        masterLeaseFileService.attachFile(masterLeaseId, PDF);
        String oldPath = savedPath();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            masterLeaseFileService.attachFile(masterLeaseId, JPG);
            status.setRollbackOnly();
        });

        assertThat(savedPath()).isEqualTo(oldPath);
        assertThat(files()).containsExactly(root.resolve(oldPath));
    }

    @Test
    @DisplayName("PDF, JPG, PNG가 아니거나 빈 파일이면 막고 아무것도 저장하지 않는다")
    void rejectsInvalidType() throws IOException {
        assertError(() -> masterLeaseFileService.attachFile(masterLeaseId, "hello".getBytes()), ErrorCode.INVALID_FILE_TYPE);
        assertError(() -> masterLeaseFileService.attachFile(masterLeaseId, new byte[0]), ErrorCode.INVALID_FILE_TYPE);

        assertThat(savedPath()).isNull();
        assertThat(files()).isEmpty();
    }

    @Test
    @DisplayName("기각된 건은 409로 막고, 반려된 건은 다시 올릴 수 있으므로 첨부할 수 있다")
    void rejectsDismissed() throws IOException {
        changeStatus(ApprovalStatus.DISMISSED);
        assertError(() -> masterLeaseFileService.attachFile(masterLeaseId, PDF), ErrorCode.MASTER_LEASE_DISMISSED);
        assertThat(files()).isEmpty();

        changeStatus(ApprovalStatus.REJECTED);
        masterLeaseFileService.attachFile(masterLeaseId, PDF);
        assertThat(savedPath()).isNotNull();
    }

    @Test
    @DisplayName("없는 마스터리스이거나, 첨부한 파일이 없거나, 파일이 사라졌으면 404로 막는다")
    void rejectsNotFound() throws IOException {
        assertError(() -> masterLeaseFileService.attachFile(-1L, PDF), ErrorCode.MASTER_LEASE_NOT_FOUND);
        assertError(() -> masterLeaseFileService.getFile(-1L), ErrorCode.MASTER_LEASE_NOT_FOUND);
        assertError(() -> masterLeaseFileService.getFile(masterLeaseId), ErrorCode.CONTRACT_FILE_NOT_FOUND);

        masterLeaseFileService.attachFile(masterLeaseId, PDF);
        Files.delete(root.resolve(savedPath()));
        assertError(() -> masterLeaseFileService.getFile(masterLeaseId), ErrorCode.CONTRACT_FILE_NOT_FOUND);
    }

    private void changeStatus(ApprovalStatus status) {
        jdbc.update("update app.master_lease set approval_status = ? where id = ?", status.name(), masterLeaseId);
    }

    private String savedPath() {
        return masterLeaseRepository.findById(masterLeaseId).orElseThrow().getContractFilePath();
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).toList();
        }
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }
}
