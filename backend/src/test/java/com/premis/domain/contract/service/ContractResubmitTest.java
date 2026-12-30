package com.premis.domain.contract.service;

/*
 * 1224_백종민_반려된 계약 결재를 고쳐 올리고 승인하면 계약이 바뀌는지 테스트 추가
 * 1224_백종민_승인할 때 쓰는 가상계좌번호 서비스 연결 추가
 * 1225_백종민_결재를 올리고 처리할 때 쓰는 알림 서비스 연결 추가
 * 1229_백종민_신규 계약을 다시 올릴 때 쓰는 계약 등록 서비스 연결 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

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
import com.premis.domain.approval.dto.ApprovalEventResponse;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalResubmitService;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.domain.contract.dto.ContractCondition;
import com.premis.domain.notification.service.NotificationService;
import com.premis.global.audit.AuditLogService;
import com.premis.global.common.RequestBodyReader;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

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
        ApprovalNotifier.class, NotificationService.class,
        ContractService.class, ContractChangeService.class, ContractConditionService.class, VirtualAccountService.class,
        ContractApprovalHandler.class, ContractApprovalReader.class, ContractApprovalResubmitter.class})
class ContractResubmitTest {

    private static final Long CONTRACT = 10L;
    private static final Long EXECUTIVE = 7L;

    // 계약은 여섯 달 전 1일에 시작해 다섯 달 뒤 말일에 끝난다
    private static final LocalDate THIS_MONTH = LocalDate.now(ZoneId.of("Asia/Seoul")).withDayOfMonth(1);
    private static final LocalDate START = THIS_MONTH.minusMonths(6);
    private static final LocalDate END = THIS_MONTH.plusMonths(6).minusDays(1);

    @Autowired
    private ApprovalResubmitService approvalResubmitService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private ContractChangeService contractChangeService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    // 승인된 계약의 임대료는 100만 원이다
    @BeforeEach
    void setUp() {
        insertUsers();
        insertContract();
    }

    // 반려된 정정을 110만 원으로 고쳐 올리고 승인하면 계약 임대료가 110만 원이 된다
    @Test
    void resubmit_changesContract_whenApprovedAfterFix() {
        Long rejected = submitAndReject(1_200_000);

        Long resubmitted = resubmit(rejected, correction(1_100_000));
        assertThat(findRent()).isEqualByComparingTo("1000000");

        approve(resubmitted);
        assertThat(findRent()).isEqualByComparingTo("1100000");
    }

    // 새 결재는 이전 결재와 이어지고, 반려된 결재는 반려 사유와 내용이 그대로 남는다
    @Test
    void resubmit_keepsRejected_whenResubmitted() {
        Long rejected = submitAndReject(1_200_000);

        Long resubmitted = resubmit(rejected, correction(1_100_000));

        assertResubmitted(approvalService.getApproval(resubmitted), rejected);
        assertStillRejected(approvalService.getApproval(rejected));
    }

    // 반려된 결재 1건은 한 번만 다시 올릴 수 있고, 또 반려되면 새 결재를 다시 올린다
    @Test
    void resubmit_allowsOnlyLatest_whenRejectedTwice() {
        Long first = submitAndReject(1_200_000);
        Long second = resubmit(first, correction(1_150_000));
        reject(second);

        assertError(first, correction(1_100_000), ErrorCode.APPROVAL_ALREADY_RESUBMITTED);
        assertThat(approvalService.getApproval(resubmit(second, correction(1_100_000))).prevApprovalId())
                .isEqualTo(second);
    }

    // 고친 내용도 처음 올릴 때처럼 검사하고, 틀리면 새 결재가 생기지 않는다
    @Test
    void resubmit_savesNothing_whenConditionWrong() {
        Long rejected = submitAndReject(1_200_000);

        assertError(rejected, request("CORRECTION", START, END.plusDays(1), 1_100_000),
                ErrorCode.CORRECTION_PERIOD_MISMATCH);
        assertError(rejected, "{\"changeType\":\"없는 종류\"}", ErrorCode.INVALID_INPUT);
        assertThat(countApprovals()).isEqualTo(1);
    }

    // 종류를 잘못 골라 반려됐으면 종류를 바꿔서 다시 올릴 수 있다
    @Test
    void resubmit_changesType_whenTypeWasWrong() {
        Long rejected = submitAndReject(1_200_000);

        Long resubmitted = resubmit(rejected, request("CHANGE", THIS_MONTH.plusMonths(1), END, 1_200_000));

        assertThat(approvalService.getApproval(resubmitted).changeType()).isEqualTo("CHANGE");
    }

    // 승인되지 않은 계약의 정정은 다시 올릴 수 없다
    @Test
    void resubmit_throwsNotActive_whenContractNeverApproved() {
        Long rejected = submitAndReject(1_200_000);
        jdbc.update("update app.contract set approval_status = 'REJECTED'");

        assertError(rejected, correction(1_100_000), ErrorCode.CONTRACT_NOT_ACTIVE);
    }

    private void insertUsers() {
        jdbc.update("insert into app.user_account(id, keycloak_sub, username, name, email, role, is_active, created_at) "
                + "values (2, 'sub-pm', '170001', '피엠', 'pm@premis.example', 'PM', true, now()), "
                + "(7, 'sub-ex', '120001', '경영진', 'ex@premis.example', 'EXECUTIVE', true, now())");
    }

    private void insertContract() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now())");
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, "
                + "deposit, source, renewal_status, created_at) "
                + "values (?, 1, 1, 'APPROVED', 0, 'MANUAL', 'NONE', now())", CONTRACT);
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (?, 1, ?, ?, 1000000, now())", CONTRACT, START, END);
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now())");
    }

    // PM이 정정을 올렸다가 반려된 상태
    private Long submitAndReject(long rent) {
        ContractChangeSubmitRequest request =
                objectMapper.readValue(correction(rent), ContractChangeSubmitRequest.class);
        Long approvalId = contractChangeService.submit(pm(), CONTRACT, request).approvalId();
        reject(approvalId);
        return approvalId;
    }

    private Long resubmit(Long approvalId, String body) {
        Long resubmitted = approvalResubmitService.resubmit(pm(), approvalId, objectMapper.readTree(body)).approvalId();
        reload();
        return resubmitted;
    }

    private void reject(Long approvalId) {
        approvalService.reject(executive(), approvalId, "임대료 확인");
        reload();
    }

    private void approve(Long approvalId) {
        approvalService.approve(executive(), approvalId, null);
        reload();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private String correction(long rent) {
        return request("CORRECTION", START, END, rent);
    }

    private String request(String type, LocalDate start, LocalDate end, long rent) {
        return """
                {"changeType":"%s","newStart":"%s","newEnd":"%s","newRent":%d,
                 "mgmtItems":[{"itemId":1,"amount":100000}],"assigneeId":%d}
                """.formatted(type, start, end, rent, EXECUTIVE);
    }

    private Jwt pm() {
        return token("sub-pm");
    }

    private Jwt executive() {
        return token("sub-ex");
    }

    private Jwt token(String sub) {
        return Jwt.withTokenValue("sample").header("alg", "RS256").subject(sub).build();
    }

    private BigDecimal findRent() {
        return jdbc.queryForObject("select rent from app.contract_term", BigDecimal.class);
    }

    private int countApprovals() {
        return jdbc.queryForObject("select count(*) from app.approval", Integer.class);
    }

    private void assertResubmitted(ApprovalDetailResponse detail, Long rejected) {
        assertThat(detail.status()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(detail.prevApprovalId()).isEqualTo(rejected);
        assertThat(((ContractCondition) detail.after()).rent()).isEqualByComparingTo("1100000");
        assertThat(detail.events()).extracting(ApprovalEventResponse::action)
                .containsExactly(ApprovalAction.RESUBMIT);
    }

    private void assertStillRejected(ApprovalDetailResponse detail) {
        assertThat(detail.status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(detail.rejectReason()).isEqualTo("임대료 확인");
        assertThat(((ContractCondition) detail.after()).rent()).isEqualByComparingTo("1200000");
    }

    private void assertError(Long approvalId, String body, ErrorCode expected) {
        assertThatThrownBy(() -> resubmit(approvalId, body))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
