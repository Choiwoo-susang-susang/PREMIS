package com.premis.domain.upload.service;

/*
 * 1230_이관용_파일 업로드 테스트 코드 작성
 */


import com.premis.domain.upload.dto.UploadBatchResponse;
import com.premis.domain.upload.dto.UploadErrorResponse;
import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadError;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.user.entity.UserAccount;
import com.premis.global.common.PageResponse;
import com.premis.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true")
@ActiveProfiles("test")
@Import({JpaAuditingConfig.class, UploadService.class})
public class UploadServiceTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UploadService uploadService;

    private UploadBatch deposit;
    private UploadBatch contract;

    private Jwt token(String role) {
        return Jwt.withTokenValue("sample").header("alg", "RS256")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
    }

    @BeforeEach
    void setUp() {
        UserAccount accountant =
                UserAccount.create("a", "accountant", "회계", "a@example.com","ACCOUNTANT",OffsetDateTime.now());
        UserAccount admin =
                UserAccount.create("b", "admin", "관리자", "b@example.com","ADMIN",OffsetDateTime.now());

        entityManager.persist(accountant);
        entityManager.persist(admin);

        deposit = new UploadBatch(UploadType.DEPOSIT,"입급.xlsx","a".repeat(64),accountant.getId());
        deposit.finishValidation(1,BigDecimal.TEN,false);

        contract = new UploadBatch(UploadType.LEGACY_CONTRACT,"계약 대장.xlsx","b".repeat(64),admin.getId());
        contract.finishValidation(30,null,true);

        entityManager.persist(deposit);
        entityManager.persist(contract);
        entityManager.persist(new UploadError(contract, "계약",27,"시작일 누락"));
        entityManager.persist(new UploadError(contract, "계약",4,"금액 형식 오류"));

        entityManager.flush();
        entityManager.clear();

    }

    @Test
    @DisplayName("F-09 관리자는 이관 파일 이력만 조회할 수 있음")
    void adminSeesOnlyMigraionHistory() {
        PageResponse<UploadBatchResponse> result = uploadService.getUploads(
                token("ADMIN"),null,null,0);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content()).extracting(UploadBatchResponse::uploadId)
                .containsExactly(contract.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PM","EXECUTIVE","ACCOUNTANT"})
    @DisplayName("F-09 업무역할은 모든 파일 종류를 조회할 수 있음")
    void businessRoleCanSearchAllTypes(String role) {
        Jwt jwt = token(role);
        assertThat(uploadService.getUploads(jwt,null,null,0)
                .totalElements()).isEqualTo(2);

        PageResponse<UploadBatchResponse> result =
                uploadService.getUploads(jwt,UploadType.DEPOSIT,UploadStatus.DONE,0);
        assertThat(result.content()).extracting(UploadBatchResponse::uploadId)
                .containsExactly(deposit.getId());
        assertThat(uploadService.getErrors(jwt,deposit.getId())).isEmpty();
    }


    @Test
    @DisplayName("F-09 관리자는 입금 파일을 조회할 수 없다")
    void adminCannotSelectDeposit() {
        assertThatThrownBy(() -> uploadService.getUploads(token("ADMIN"),UploadType.DEPOSIT,null,0))
                .isInstanceOf(AccessDeniedException.class);
    }



    @Test
    @DisplayName("F-09 이관 파일 오류는 저장된 수서대로 조회한다")
    void migrationErrorsKeepSaveOrder() {
        assertThat(uploadService.getErrors(token("ADMIN"),contract.getId()))
                .containsExactly(new UploadErrorResponse("계약",27,"시작일 누락"),new UploadErrorResponse("계약",4,"금액 형식 오류"));
    }





}
