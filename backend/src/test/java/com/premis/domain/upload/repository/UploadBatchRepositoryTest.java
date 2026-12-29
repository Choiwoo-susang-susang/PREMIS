package com.premis.domain.upload.repository;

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

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
public class UploadBatchRepositoryTest {
    @Autowired
    private EntityManager entityManager;

    private UploadBatch batch;

    @BeforeEach
    void setup() {
        UserAccount user = UserAccount.create(
                "upload-test", "tester","테스트", "test@example.com",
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
        batch.finishValidation(3,new BigDecimal("150000"),false);

        UploadBatch saved = reloadBatch();

        assertThat(saved.getStatus()).isEqualTo(UploadStatus.DONE);
        assertThat(saved.getTotalRows()).isEqualTo(3);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("150000");
    }

    @Test
    @DisplayName("F-09 파일 전체는 실패로 기록하고 각 오류는 같은 업로드에 연결한다")
    void storesErrorsForFailedBatch() {
        batch.finishValidation(100,null,true);

        UploadError first = new UploadError(
                batch,"입금",4, "금액 형식 오류");
        UploadError second = new UploadError(
                batch,"입금",27, "거래번호 누락");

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
        batch.finishValidation(1,null,true);

        assertThatThrownBy(() -> batch.finishValidation(1,BigDecimal.TEN,false))
                .isInstanceOf(IllegalStateException.class);

        assertThat(reloadBatch().getStatus()).isEqualTo(UploadStatus.FAILED);
    }
}
