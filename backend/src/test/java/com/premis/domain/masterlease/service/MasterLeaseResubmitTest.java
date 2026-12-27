package com.premis.domain.masterlease.service;

/*
 * 1227_백종민_반려된 마스터리스를 고쳐 올리면 같은 마스터리스가 다시 승인 대기가 되는지 테스트 추가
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
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.approval.dto.ApprovalDetailResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalResubmitService;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.masterlease.dto.MasterLeaseCondition;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.domain.notification.service.NotificationService;
import com.premis.global.audit.AuditLogService;
import com.premis.global.common.RequestBodyReader;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

import jakarta.validation.ConstraintViolationException;
import tools.jackson.databind.ObjectMapper;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ImportAutoConfiguration({JacksonAutoConfiguration.class, ValidationAutoConfiguration.class})
@Import({JpaAuditingConfig.class, AuditLogService.class, RequestBodyReader.class,
        ApprovalService.class, ApprovalSubmitService.class, ApprovalResubmitService.class,
        ApprovalNotifier.class, NotificationService.class, MasterLeaseService.class,
        MasterLeaseApprovalHandler.class, MasterLeaseApprovalReader.class, MasterLeaseApprovalResubmitter.class})
class MasterLeaseResubmitTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2028, 12, 31);

    @Autowired
    private MasterLeaseService masterLeaseService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private ApprovalResubmitService approvalResubmitService;

    @Autowired
    private MasterLeaseRepository masterLeaseRepository;

    @Autowired
    private ObjectMapper objectMapper;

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

    // 고쳐 올리면 새 행을 만들지 않고 같은 마스터리스가 승인 대기로 돌아가고, 승인하면 고친 금액이 된다
    @Test
    void resubmit_revisesSameLease_whenRejected() {
        Long rejected = createAndReject(80_000_000);

        Long resubmitted = resubmit(rejected, body(END, 70_000_000));
        assertLease(ApprovalStatus.PENDING, 70_000_000);

        approvalService.approve(token("sub-ex"), resubmitted, null);
        reload();
        assertLease(ApprovalStatus.APPROVED, 70_000_000);
    }

    // 새 결재는 이전 결재와 이어지고, 반려된 결재에는 고치기 전 금액과 사유가 그대로 남는다
    @Test
    void resubmit_keepsRejected_whenResubmitted() {
        Long rejected = createAndReject(80_000_000);

        Long resubmitted = resubmit(rejected, body(END, 70_000_000));

        ApprovalDetailResponse before = approvalService.getApproval(rejected);
        ApprovalDetailResponse after = approvalService.getApproval(resubmitted);
        assertThat(before.rejectReason()).isEqualTo("금액 확인");
        assertPayment(before, 80_000_000);
        assertThat(after.prevApprovalId()).isEqualTo(rejected);
        assertPayment(after, 70_000_000);
    }

    // 반려된 뒤 같은 건물에 새로 등록한 것이 승인 대기면 막는다
    @Test
    void resubmit_throws409_whenOtherPending() {
        Long rejected = createAndReject(80_000_000);
        create(75_000_000);

        assertError(rejected, body(END, 70_000_000), ErrorCode.MASTER_LEASE_PENDING);
    }

    // 고친 내용도 처음 등록할 때처럼 검사하고, 틀리면 아무것도 바뀌지 않는다
    @Test
    void resubmit_changesNothing_whenInvalid() {
        Long rejected = createAndReject(80_000_000);

        assertError(rejected, body(START, 70_000_000), ErrorCode.INVALID_CONTRACT_PERIOD);
        assertThatThrownBy(() -> resubmit(rejected, body(END, 0))).isInstanceOf(ConstraintViolationException.class);

        reload();
        assertLease(ApprovalStatus.REJECTED, 80_000_000);
        assertThat(jdbc.queryForObject("select count(*) from app.approval", Integer.class)).isEqualTo(1);
    }

    // 기각된 마스터리스는 다시 올릴 수 없다
    @Test
    void resubmit_throws409_whenDismissed() {
        Long dismissed = create(80_000_000);
        approvalService.dismiss(token("sub-ex"), dismissed, "진행 안 함");
        reload();

        assertError(dismissed, body(END, 70_000_000), ErrorCode.APPROVAL_DISMISSED);
    }

    private Long create(long payment) {
        Long approvalId = masterLeaseService.createMasterLease(token("sub-pm"), 1L, new MasterLeaseCreateRequest(
                START, END, BigDecimal.valueOf(payment), BigDecimal.ZERO, null, null, 7L)).approvalId();
        reload();
        return approvalId;
    }

    private Long createAndReject(long payment) {
        Long approvalId = create(payment);
        approvalService.reject(token("sub-ex"), approvalId, "금액 확인");
        reload();
        return approvalId;
    }

    private Long resubmit(Long approvalId, String body) {
        Long resubmitted = approvalResubmitService
                .resubmit(token("sub-pm"), approvalId, objectMapper.readTree(body)).approvalId();
        reload();
        return resubmitted;
    }

    private String body(LocalDate end, long payment) {
        return """
                {"startDate":"%s","endDate":"%s","monthlyPayment":%d,"deposit":0,"assigneeId":7}
                """.formatted(START, end, payment);
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Jwt token(String sub) {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject(sub).build();
    }

    // 마스터리스는 1건뿐이어야 한다
    private void assertLease(ApprovalStatus status, long payment) {
        assertThat(masterLeaseRepository.findAll()).singleElement().satisfies(lease -> {
            assertThat(lease.getApprovalStatus()).isEqualTo(status);
            assertThat(lease.getMonthlyPayment()).isEqualByComparingTo(BigDecimal.valueOf(payment));
        });
    }

    private void assertPayment(ApprovalDetailResponse detail, long payment) {
        assertThat(((MasterLeaseCondition) detail.after()).monthlyPayment())
                .isEqualByComparingTo(BigDecimal.valueOf(payment));
    }

    private void assertError(Long approvalId, String body, ErrorCode expected) {
        assertThatThrownBy(() -> resubmit(approvalId, body))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
