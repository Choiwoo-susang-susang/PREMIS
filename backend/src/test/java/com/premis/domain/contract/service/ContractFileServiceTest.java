package com.premis.domain.contract.service;

/*
 * 1224_김주형_계약서 첨부, 교체, 다운로드 테스트 생성
 */

import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.contract.dto.ContractFileResponse;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.repository.ContractRepository;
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
@Import({JpaAuditingConfig.class, ContractFileService.class, LocalFileStorage.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ContractFileServiceTest {

    private static final byte[] PDF = "%PDF-1.7 test".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};

    @TempDir
    static Path root;

    @Autowired
    private ContractFileService contractFileService;
    @Autowired
    private ContractRepository contractRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long contractId;

    @DynamicPropertySource
    static void storageRoot(DynamicPropertyRegistry registry) {
        registry.add("premis.storage.root", () -> root.toString());
    }

    @BeforeEach
    void setUp() {
        contractId = contractRepository.save(new Contract(1L, 1L, BigDecimal.ZERO, 1L)).getId();
    }

    @AfterEach
    void cleanUp() throws IOException {
        contractRepository.deleteAll();
        for (Path file : files()) {
            Files.delete(file);
        }
    }

    @Test
    @DisplayName("첨부하면 계약에 경로가 기록되고 같은 파일을 내려받는다")
    void attachesAndDownloads() throws IOException {
        ContractFileResponse response = contractFileService.attachFile(contractId, PDF);

        assertThat(response.fileName()).isEqualTo("계약서_" + contractId + ".pdf");
        assertThat(response.size()).isEqualTo(PDF.length);
        assertThat(savedPath()).startsWith("contracts/").endsWith(".pdf");
        ContractFile file = contractFileService.getFile(contractId);
        assertThat(file.mediaType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(file.resource().getContentAsByteArray()).isEqualTo(PDF);
    }

    @Test
    @DisplayName("다시 첨부하면 새 파일로 바뀌고 옛 파일은 지워진다")
    void replacesFile() throws IOException {
        contractFileService.attachFile(contractId, PDF);
        contractFileService.attachFile(contractId, JPG);

        assertThat(savedPath()).endsWith(".jpg");
        assertThat(files()).hasSize(1);
        assertThat(contractFileService.getFile(contractId).resource().getContentAsByteArray()).isEqualTo(JPG);
    }

    @Test
    @DisplayName("DB 저장이 취소되면 옛 파일은 남고 새 파일만 지워진다")
    void keepsOldFileOnRollback() throws IOException {
        contractFileService.attachFile(contractId, PDF);
        String oldPath = savedPath();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            contractFileService.attachFile(contractId, JPG);
            status.setRollbackOnly();
        });

        assertThat(savedPath()).isEqualTo(oldPath);
        assertThat(files()).containsExactly(root.resolve(oldPath));
    }

    @Test
    @DisplayName("PDF, JPG, PNG가 아니거나 빈 파일이면 막고 아무것도 저장하지 않는다")
    void rejectsInvalidType() throws IOException {
        assertError(() -> contractFileService.attachFile(contractId, "hello".getBytes()), ErrorCode.INVALID_FILE_TYPE);
        assertError(() -> contractFileService.attachFile(contractId, new byte[0]), ErrorCode.INVALID_FILE_TYPE);

        assertThat(savedPath()).isNull();
        assertThat(files()).isEmpty();
    }

    @Test
    @DisplayName("없는 계약이거나, 첨부한 파일이 없거나, 파일이 사라졌으면 404로 막는다")
    void rejectsNotFound() throws IOException {
        assertError(() -> contractFileService.attachFile(-1L, PDF), ErrorCode.CONTRACT_NOT_FOUND);
        assertError(() -> contractFileService.getFile(-1L), ErrorCode.CONTRACT_NOT_FOUND);
        assertError(() -> contractFileService.getFile(contractId), ErrorCode.CONTRACT_FILE_NOT_FOUND);

        contractFileService.attachFile(contractId, PDF);
        Files.delete(root.resolve(savedPath()));
        assertError(() -> contractFileService.getFile(contractId), ErrorCode.CONTRACT_FILE_NOT_FOUND);
    }

    private String savedPath() {
        return contractRepository.findById(contractId).orElseThrow().getContractFilePath();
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
