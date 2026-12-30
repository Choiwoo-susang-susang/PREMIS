package com.premis.domain.upload.repository;

/*
 * 1229_이관용_파일 업로드 테스트 코드 작성
 */

import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadError;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.user.entity.UserAccount;
import com.premis.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;


import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
public class UploadBatchRepositoryTest {
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private UploadBatchRepository batchRepository;
    @Autowired
    private UploadErrorRepository errorRepository;

    private UploadBatch batch;

    @BeforeEach
    void setup() {
        UserAccount user = UserAccount.create(
                "upload-test", "tester", "테스트", "test@example.com",
                "ACCOUNTANT", OffsetDateTime.now());

        entityManager.persist(user);

        batch = new UploadBatch(
                UploadType.DEPOSIT, "입금.xlsx", "a".repeat(64), user.getId());

        entityManager.persist(batch);
    }

    private UploadBatch reloadBatch() {
        entityManager.flush();
        entityManager.clear();

        return entityManager.find(UploadBatch.class, batch.getId());
    }

    @Test
    @DisplayName("F-09 새 업로드는 검증 중으로 저장된다")
    void startsValidation() {
        UploadBatch saved = reloadBatch();

        assertThat(saved.getStatus()).isEqualTo(UploadStatus.VALIDATING);
        assertThat(saved.getType()).isEqualTo(UploadType.DEPOSIT);
        assertThat(saved.getFileName()).isEqualTo("입금.xlsx");
        assertThat(saved.getFileHash()).isEqualTo("a".repeat(64));
        assertThat(saved.getUploadedBy()).isEqualTo(batch.getUploadedBy());
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getTotalRows()).isZero();
        assertThat(saved.getTotalAmount()).isNull();
    }

    @Test
    @DisplayName("F-09 오류가 없으면 검증 완료 상태와 합계를 저장한다")
    void completesValidation() {
        batch.finishValidation(3, new BigDecimal("150000"), false);

        UploadBatch saved = reloadBatch();

        assertThat(saved.getStatus()).isEqualTo(UploadStatus.DONE);
        assertThat(saved.getTotalRows()).isEqualTo(3);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("150000");
    }

    @Test
    @DisplayName("F-09 파일 전체는 실패로 기록하고 각 오류는 같은 업로드에 연결한다")
    void storesErrorsForFailedBatch() {
        batch.finishValidation(100, null, true);

        UploadError first = new UploadError(
                batch, "입금", 4, "금액 형식 오류");
        UploadError second = new UploadError(
                batch, "입금", 27, "거래번호 누락");

        entityManager.persist(first);
        entityManager.persist(second);

        UploadBatch saved = reloadBatch();

        assertThat(saved.getStatus()).isEqualTo(UploadStatus.FAILED);
        assertThat(saved.getTotalRows()).isEqualTo(100);

        UploadError error = entityManager.find(UploadError.class, first.getId());

        assertThat(error.getBatch().getId()).isEqualTo(saved.getId());
        assertThat(error.getSheetName()).isEqualTo("입금");
        assertThat(error.getRowNo()).isEqualTo(4);
        assertThat(error.getMessage()).isEqualTo("금액 형식 오류");
        assertThat(error.getCreatedAt()).isNotNull();

        UploadError another = entityManager.find(
                UploadError.class, second.getId());

        assertThat(another.getBatch().getId()).isEqualTo(saved.getId());
        assertThat(another.getRowNo()).isEqualTo(27);
        assertThat(another.getMessage()).isEqualTo("거래번호 누락");


    }

    @Test
    @DisplayName("F-09 실패한 검증 결과를 완료로 덮어 쓰지 않는다")
    void preventsOverwritingFailure() {
        batch.finishValidation(1, null, true);

        assertThatThrownBy(() -> batch.finishValidation(1, BigDecimal.TEN, false))
                .isInstanceOf(IllegalStateException.class);

        assertThat(reloadBatch().getStatus()).isEqualTo(UploadStatus.FAILED);
    }

    private UploadBatch saveBatch(UploadType type, String fileName) {
        return batchRepository.save(new UploadBatch(type, fileName, "b".repeat(64), batch.getUploadedBy()));
    }

    @Test
    @DisplayName("F-09 전체 이력을 최신순으로 한페이지씩")
    void searchesLatestFirst() {
        UploadBatch latest = saveBatch(UploadType.EXPENSE, "운영비.xlsx");
        EnumSet<UploadType> allTypes = EnumSet.allOf(UploadType.class);

        Page<UploadBatch> first = batchRepository.search(allTypes, null, null, PageRequest.of(0, 1));
        Page<UploadBatch> second = batchRepository.search(allTypes, null, null, PageRequest.of(1, 1));

        assertThat(first.getContent()).containsExactly(latest);
        assertThat(second.getContent()).containsExactly(batch);
        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(second.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("F-09 파일 종류와 검증 상태를 따로 또는 함께 검색한다")
    void filtersByTypeAndStatus() {
        batch.finishValidation(1, null, true);

        UploadBatch expense = saveBatch(UploadType.EXPENSE, "운영비.xlsx");
        expense.finishValidation(2, null, true);

        UploadBatch deposit = saveBatch(UploadType.DEPOSIT, "입금.xlsx");
        deposit.finishValidation(3, BigDecimal.TEN, false);

        EnumSet<UploadType> allTypes = EnumSet.allOf(UploadType.class);
        PageRequest page = PageRequest.of(0, 10);

        assertThat(batchRepository.search(allTypes, UploadType.DEPOSIT, null, page).getContent())
                .containsExactly(deposit, batch);

        assertThat(batchRepository.search(allTypes, null, UploadStatus.FAILED, page).getContent())
                .containsExactly(expense, batch);
        assertThat(batchRepository.search(allTypes, UploadType.DEPOSIT, UploadStatus.FAILED, page).getContent())
                .containsExactly(batch);
    }

    @Test
    @DisplayName("F-09 이관만 허용하면 종류를 생략해도 입금과 운영비는 조회되지 않는다")
    void restrictsHistoryToAllowedTypes() {
        saveBatch(UploadType.EXPENSE, "운영비.xlsx");

        UploadBatch contract = saveBatch(UploadType.LEGACY_CONTRACT,"계약대장.xlsx");
        UploadBatch payment = saveBatch(UploadType.LEGACY_PAYMENT, "수납대장.xlsx");

        EnumSet<UploadType> migration = EnumSet.of(
                UploadType.LEGACY_CONTRACT,UploadType.LEGACY_PAYMENT);

        PageRequest page = PageRequest.of(0, 10);

        Page<UploadBatch> result = batchRepository.search(
                migration, null, null, page);


        assertThat(result.getContent()).containsExactly(payment,contract);
        assertThat(result.getTotalElements()).isEqualTo(2);

        assertThat(batchRepository.search(migration, UploadType.DEPOSIT, null, page).getContent()).isEmpty();

    }

    @Test
    @DisplayName("F-09 선택한 업로드의 오류만 저장한 순서대로 나타냅니다")
    void findsErrorInSavedOrder() {
        batch.finishValidation(100, null, true);

        UploadBatch other = saveBatch(UploadType.DEPOSIT,"입금2.xlsx");
        other.finishValidation(10, null, true);

        UploadError first = errorRepository.save(new UploadError(batch,"입금",27,"거래번호 누락"));

        errorRepository.save(new UploadError(other,"입금",5, "금액 형식 오류"));

        UploadError last = errorRepository.save(new UploadError(batch,"입금", 4, "금액 형식 오류"));

        entityManager.flush();
        entityManager.clear();

        List<UploadError> errors =
                errorRepository.findByBatchIdOrderByIdAsc(batch.getId());

        assertThat(errors).extracting(UploadError::getId)
                .containsExactly(first.getId(),last.getId());

        assertThat(errors).extracting(UploadError::getRowNo)
                .containsExactly(27,4);

    }

    @Test
    @DisplayName("F-09 오류가 없는 업로드는 빈 목록을 반환 한다")
    void returnsEmptyListWhenNoErrors() {
        batch.finishValidation(1, BigDecimal.TEN, false);

        assertThat(errorRepository.findByBatchIdOrderByIdAsc(batch.getId())).isEmpty();
    }
}
