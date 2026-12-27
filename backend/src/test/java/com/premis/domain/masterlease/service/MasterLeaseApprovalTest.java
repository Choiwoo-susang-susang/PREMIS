package com.premis.domain.masterlease.service;

/*
 * 1227_백종민_마스터리스 결재를 처리하면 마스터리스와 결재 화면 정보가 맞게 바뀌는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.approval.dto.ApprovalDetailResponse;
import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.masterlease.dto.MasterLeaseCondition;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.domain.notification.service.NotificationService;
import com.premis.global.audit.AuditLogService;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import({JpaAuditingConfig.class, AuditLogService.class,
        ApprovalService.class, ApprovalSubmitService.class, ApprovalNotifier.class, NotificationService.class,
        MasterLeaseService.class, MasterLeaseApprovalHandler.class, MasterLeaseApprovalReader.class})
class MasterLeaseApprovalTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2028, 12, 31);
    private static final LocalDate CHANGE_START = LocalDate.of(2027, 1, 1);

    @Autowired
    private MasterLeaseService masterLeaseService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private MasterLeaseRepository masterLeaseRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    // 강남빌딩 1개, PM과 경영진 1명씩
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.user_account(id, keycloak_sub, username, name, email, role, is_active, created_at) "
                + "values (2, 'sub-pm', '170001', '피엠', 'pm@premis.example', 'PM', true, now()), "
                + "(7, 'sub-ex', '120001', '경영진', 'ex@premis.example', 'EXECUTIVE', true, now())");
    }

    // 처음 등록한 마스터리스를 승인하면 승인으로 바뀌고, 기존 조건은 없다
    @Test
    void approve_startsLease_whenFirst() {
        MasterLeaseCreateResponse created = create(START, END, 70_000_000);

        ApprovalDetailResponse detail = approve(created);

        assertThat(find(created).getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(detail.before()).isNull();
        assertCondition(detail.after(), END, 70_000_000);
    }

    // 기간 중에 바꾸면 기존 것은 새 시작일 전날로 끝나고, 상세에는 줄이기 전 조건이 남는다
    @Test
    void approve_endsCurrent_whenChangedMidway() {
        MasterLeaseCreateResponse current = create(START, END, 70_000_000);
        approve(current);
        MasterLeaseCreateResponse changed = create(CHANGE_START, END, 80_000_000);

        ApprovalDetailResponse detail = approve(changed);

        assertThat(find(current).getEndDate()).isEqualTo(CHANGE_START.minusDays(1));
        assertThat(find(current).getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(find(changed).getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertCondition(detail.before(), END, 70_000_000);
        assertCondition(detail.after(), END, 80_000_000);
    }

    // 나중에 기간이 줄어도 예전 결재 상세는 승인할 때 조건 그대로 보인다
    @Test
    void getApproval_keepsApprovedCondition_whenEndedLater() {
        MasterLeaseCreateResponse current = create(START, END, 70_000_000);
        approve(current);
        approve(create(CHANGE_START, END, 80_000_000));

        ApprovalDetailResponse detail = approvalService.getApproval(current.approvalId());

        assertThat(detail.before()).isNull();
        assertCondition(detail.after(), END, 70_000_000);
    }

    // 반려하거나 기각하면 올린 것만 닫히고 이미 승인된 것은 그대로다
    @Test
    void rejectAndDismiss_closeOnlySubmitted_whenCurrentExists() {
        MasterLeaseCreateResponse current = create(START, END, 70_000_000);
        approve(current);
        MasterLeaseCreateResponse rejected = create(CHANGE_START, END, 80_000_000);
        approvalService.reject(executive(), rejected.approvalId(), "금액 확인");
        reload();
        MasterLeaseCreateResponse dismissed = create(CHANGE_START, END, 90_000_000);
        approvalService.dismiss(executive(), dismissed.approvalId(), "진행 안 함");
        reload();

        assertThat(find(rejected).getApprovalStatus()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(find(dismissed).getApprovalStatus()).isEqualTo(ApprovalStatus.DISMISSED);
        assertThat(find(current).getEndDate()).isEqualTo(END);
    }

    // 승인을 기다리는 사이에 기존 기간이 바뀌어 이을 수 없으면 승인을 막는다
    @Test
    void approve_throws409_whenCurrentStartsLater() {
        MasterLeaseCreateResponse current = create(START, END, 70_000_000);
        approve(current);
        MasterLeaseCreateResponse changed = create(CHANGE_START, END, 80_000_000);
        jdbc.update("update app.master_lease set start_date = ? where id = ?",
                CHANGE_START, current.masterLeaseId());
        entityManager.clear();

        assertThatThrownBy(() -> approve(changed))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.MASTER_LEASE_OVERLAP);
    }

    // 대기 중이면 지금 승인된 조건과 올린 조건을 같이 보여 준다
    @Test
    void getApproval_showsCurrentAndNew_whenPending() {
        approve(create(START, END, 70_000_000));
        MasterLeaseCreateResponse changed = create(CHANGE_START, END, 80_000_000);

        ApprovalDetailResponse detail = approvalService.getApproval(changed.approvalId());

        assertCondition(detail.before(), END, 70_000_000);
        assertCondition(detail.after(), END, 80_000_000);
    }

    // 결재함 목록에는 건물 이름이 나온다
    @Test
    void getApprovals_showsBuildingName_whenMasterLease() {
        create(START, END, 70_000_000);

        assertThat(approvalService.getApprovals(executive(), null, null, "received", 0).content())
                .extracting(ApprovalResponse::targetName).containsExactly("강남빌딩");
    }

    private MasterLeaseCreateResponse create(LocalDate start, LocalDate end, long payment) {
        MasterLeaseCreateResponse created = masterLeaseService.createMasterLease(token("sub-pm"), 1L,
                new MasterLeaseCreateRequest(start, end, BigDecimal.valueOf(payment), BigDecimal.ZERO, null, null, 7L));
        reload();
        return created;
    }

    private ApprovalDetailResponse approve(MasterLeaseCreateResponse created) {
        ApprovalDetailResponse detail = approvalService.approve(executive(), created.approvalId(), null);
        reload();
        return detail;
    }

    private MasterLease find(MasterLeaseCreateResponse created) {
        return masterLeaseRepository.findById(created.masterLeaseId()).orElseThrow();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Jwt executive() {
        return token("sub-ex");
    }

    private Jwt token(String sub) {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject(sub).build();
    }

    private void assertCondition(Object condition, LocalDate end, long payment) {
        MasterLeaseCondition actual = (MasterLeaseCondition) condition;
        assertThat(actual.endDate()).isEqualTo(end);
        assertThat(actual.monthlyPayment()).isEqualByComparingTo(BigDecimal.valueOf(payment));
    }
}
