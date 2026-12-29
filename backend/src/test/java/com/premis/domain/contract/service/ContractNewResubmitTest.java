package com.premis.domain.contract.service;

/*
 * 1229_백종민_반려된 신규 계약을 고쳐 올리고 승인하면 계약이 시작되는지 테스트 추가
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
import org.springframework.test.context.jdbc.Sql;

import com.premis.domain.approval.dto.ApprovalDetailResponse;
import com.premis.domain.approval.dto.ApprovalEventResponse;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalResubmitService;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.contract.dto.ContractCondition;
import com.premis.domain.contract.dto.ContractCreateRequest;
import com.premis.domain.contract.dto.ContractCreateResponse;
import com.premis.domain.contract.dto.ContractResubmitLog;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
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
        ApprovalNotifier.class, NotificationService.class,
        ContractService.class, ContractChangeService.class, ContractConditionService.class, VirtualAccountService.class,
        ContractApprovalHandler.class, ContractApprovalReader.class, ContractApprovalResubmitter.class})
// 표는 엔티티를 보고 만들어지지만 시퀀스는 아니라서 테스트 DB에 직접 만든다
@Sql(statements = "create sequence if not exists app.virtual_account_seq",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ContractNewResubmitTest {

    private static final Long PM = 2L;
    private static final LocalDate START = LocalDate.of(2027, 1, 1);
    private static final LocalDate END = LocalDate.of(2027, 12, 31);

    @Autowired
    private ApprovalResubmitService approvalResubmitService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private ContractService contractService;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private ContractTermRepository termRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    // 강남빌딩 302호와 303호가 비어 있고, 임차인 가나상사와 다라상사가 있다
    @BeforeEach
    void setUp() {
        insertUsers();
        insertUnitsAndTenants();
    }

    // 반려된 신규 계약을 고쳐 올리면 같은 계약이 고친 보증금으로 다시 승인 대기가 된다
    @Test
    void resubmit_returnsSameContractToPending_whenNew() {
        ContractCreateResponse rejected = registerAndReject();
        assertContract(rejected, ApprovalStatus.REJECTED, "10000000");

        resubmit(rejected.approvalId(), body(20_000_000, END, 900_000));

        assertContract(rejected, ApprovalStatus.PENDING, "20000000");
        assertThat(count("contract")).isEqualTo(1);
    }

    // 고쳐 올린 것을 승인하면 고친 조건으로 계약이 시작되고 가상계좌번호가 생긴다
    @Test
    void resubmit_startsContract_whenApprovedAfterFix() {
        ContractCreateResponse rejected = registerAndReject();

        approve(resubmit(rejected.approvalId(), body(20_000_000, END.minusMonths(1), 900_000)));

        assertContract(rejected, ApprovalStatus.APPROVED, "20000000");
        assertThat(findContract(rejected).getVirtualAccountNo()).matches("9001\\d{8}");
        assertOnlyTerm(rejected, END.minusMonths(1), "900000");
    }

    // 새 결재는 이전 결재와 이어지고, 반려된 결재는 반려 사유와 내용이 그대로 남는다
    @Test
    void resubmit_keepsRejected_whenNew() {
        Long rejected = registerAndReject().approvalId();

        Long resubmitted = resubmit(rejected, body(20_000_000, END, 900_000));

        assertResubmitted(approvalService.getApproval(resubmitted), rejected);
        assertStillRejected(approvalService.getApproval(rejected));
    }

    // 덮어써서 사라지는 고치기 전 보증금은 감사 로그에 남는다
    @Test
    void resubmit_logsBeforeDeposit_whenNew() {
        ContractCreateResponse rejected = registerAndReject();

        resubmit(rejected.approvalId(), body(20_000_000, END, 900_000));

        assertThat(findLog(rejected).rejectedApprovalId()).isEqualTo(rejected.approvalId());
        assertThat(findLog(rejected).beforeDeposit()).isEqualByComparingTo("10000000");
        assertThat(findLog(rejected).afterDeposit()).isEqualByComparingTo("20000000");
    }

    // 본문에 다른 호실과 임차인을 넣어도 처음 등록한 호실과 임차인 그대로다
    @Test
    void resubmit_ignoresUnitAndTenant_whenSent() {
        ContractCreateResponse rejected = registerAndReject();
        String body = body(20_000_000, END, 900_000).replaceFirst("\\{", "{\"unitId\":2,\"tenantId\":2,");

        resubmit(rejected.approvalId(), body);

        assertThat(findContract(rejected).getUnitId()).isEqualTo(1L);
        assertThat(findContract(rejected).getTenantId()).isEqualTo(1L);
    }

    // 반려된 사이에 같은 호실로 다른 신규 계약이 올라왔으면 막고, 겹치지 않게 고치면 올라간다
    @Test
    void resubmit_throwsOverlap_whenUnitPendingByOther() {
        ContractCreateResponse rejected = registerAndReject();
        register(END, END.plusYears(1));

        assertError(rejected, body(20_000_000, END, 900_000), ErrorCode.CONTRACT_PERIOD_OVERLAP);
        assertUnchanged(rejected);

        resubmit(rejected.approvalId(), body(20_000_000, END.minusDays(1), 900_000));
        assertContract(rejected, ApprovalStatus.PENDING, "20000000");
    }

    // 반려된 사이에 같은 호실의 다른 계약이 승인됐으면 막는다
    @Test
    void resubmit_throwsOverlap_whenUnitTaken() {
        ContractCreateResponse rejected = registerAndReject();
        approve(register(START, END).approvalId());

        assertError(rejected, body(20_000_000, END, 900_000), ErrorCode.CONTRACT_PERIOD_OVERLAP);
        assertUnchanged(rejected);
    }

    // 고친 내용도 처음 등록할 때처럼 검사하고, 틀리면 계약과 결재가 그대로다
    @Test
    void resubmit_changesNothing_whenConditionWrong() {
        ContractCreateResponse rejected = registerAndReject();

        assertError(rejected, body(20_000_000, START, 900_000), ErrorCode.INVALID_CONTRACT_PERIOD);
        assertError(rejected, body(20_000_000, END, 900_000).replace("\"itemId\":1", "\"itemId\":99"),
                ErrorCode.INVALID_MGMT_ITEM);
        assertError(rejected, body(20_000_000, END, 900_000).replace("\"assigneeId\":7", "\"assigneeId\":2"),
                ErrorCode.INVALID_ASSIGNEE);
        assertThatThrownBy(() -> resubmit(rejected.approvalId(), "{\"changeType\":\"CORRECTION\"}"))
                .isInstanceOf(ConstraintViolationException.class);

        assertUnchanged(rejected);
        assertThat(count("approval")).isEqualTo(1);
    }

    // 기각된 신규 계약은 끝난 것이라 다시 올릴 수 없다
    @Test
    void resubmit_throwsDismissed_whenNewDismissed() {
        ContractCreateResponse dismissed = register(START, END);
        approvalService.dismiss(executive(), dismissed.approvalId(), "계약하지 않기로 함");
        reload();

        assertError(dismissed, body(20_000_000, END, 900_000), ErrorCode.APPROVAL_DISMISSED);
    }

    // 또 반려되면 새로 올린 결재를 다시 올린다. 처음 결재로는 다시 올릴 수 없다
    @Test
    void resubmit_allowsOnlyLatest_whenNewRejectedTwice() {
        ContractCreateResponse first = registerAndReject();
        Long second = resubmit(first.approvalId(), body(20_000_000, END, 900_000));
        reject(second);

        assertError(first, body(30_000_000, END, 800_000), ErrorCode.APPROVAL_ALREADY_RESUBMITTED);
        approve(resubmit(second, body(30_000_000, END, 800_000)));

        assertContract(first, ApprovalStatus.APPROVED, "30000000");
        assertOnlyTerm(first, END, "800000");
    }

    private void insertUsers() {
        jdbc.update("insert into app.user_account(id, keycloak_sub, username, name, email, role, is_active, created_at) "
                + "values (2, 'sub-pm', '170001', '피엠', 'pm@premis.example', 'PM', true, now()), "
                + "(7, 'sub-ex', '120001', '경영진', 'ex@premis.example', 'EXECUTIVE', true, now())");
    }

    private void insertUnitsAndTenants() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 1, '303', 3, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now()), (2, 'T00002', '다라상사', true, now())");
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now())");
    }

    // PM이 302호 계약을 보증금 1000만 원, 임대료 100만 원으로 등록했다가 반려된 상태
    private ContractCreateResponse registerAndReject() {
        ContractCreateResponse registered = register(START, END);
        reject(registered.approvalId());
        return registered;
    }

    private ContractCreateResponse register(LocalDate start, LocalDate end) {
        ContractCreateResponse registered = contractService.createContract(pm(), objectMapper.readValue("""
                {"unitId":1,"tenantId":1,"deposit":10000000,"startDate":"%s","endDate":"%s","rent":1000000,
                 "mgmtItems":[{"itemId":1,"amount":100000}],"assigneeId":7}
                """.formatted(start, end), ContractCreateRequest.class));
        reload();
        return registered;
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

    private String body(long deposit, LocalDate end, long rent) {
        return """
                {"deposit":%d,"startDate":"%s","endDate":"%s","rent":%d,
                 "mgmtItems":[{"itemId":1,"amount":100000}],"assigneeId":7}
                """.formatted(deposit, START, end, rent);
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

    private Contract findContract(ContractCreateResponse registered) {
        return entityManager.find(Contract.class, registered.contractId());
    }

    private ContractResubmitLog findLog(ContractCreateResponse registered) {
        return auditLogService.findLatestDetail(ContractResubmitLog.TARGET_TYPE, registered.contractId(),
                ContractResubmitLog.class).orElseThrow();
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from app." + table, Integer.class);
    }

    private void assertContract(ContractCreateResponse registered, ApprovalStatus status, String deposit) {
        assertThat(findContract(registered).getApprovalStatus()).isEqualTo(status);
        assertThat(findContract(registered).getDeposit()).isEqualByComparingTo(deposit);
    }

    // 실패한 뒤에도 반려된 상태와 처음 보증금 그대로다
    private void assertUnchanged(ContractCreateResponse registered) {
        reload();
        assertContract(registered, ApprovalStatus.REJECTED, "10000000");
    }

    private void assertOnlyTerm(ContractCreateResponse registered, LocalDate end, String rent) {
        assertThat(termRepository.findByContractIdOrderByStartDateAsc(registered.contractId()))
                .singleElement()
                .satisfies(term -> assertTerm(term, end, rent));
    }

    private void assertTerm(ContractTerm term, LocalDate end, String rent) {
        assertThat(term.getStartDate()).isEqualTo(START);
        assertThat(term.getEndDate()).isEqualTo(end);
        assertThat(term.getRent()).isEqualByComparingTo(rent);
        assertThat(term.getCreatedBy()).isEqualTo(PM);
    }

    private void assertResubmitted(ApprovalDetailResponse detail, Long rejected) {
        assertThat(detail.status()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(detail.changeType()).isEqualTo("NEW");
        assertThat(detail.prevApprovalId()).isEqualTo(rejected);
        assertThat(detail.before()).isNull();
        assertThat(((ContractCondition) detail.after()).rent()).isEqualByComparingTo("900000");
        assertThat(detail.events()).extracting(ApprovalEventResponse::action)
                .containsExactly(ApprovalAction.RESUBMIT);
    }

    private void assertStillRejected(ApprovalDetailResponse detail) {
        assertThat(detail.status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(detail.rejectReason()).isEqualTo("임대료 확인");
        assertThat(((ContractCondition) detail.after()).rent()).isEqualByComparingTo("1000000");
    }

    private void assertError(ContractCreateResponse registered, String body, ErrorCode expected) {
        assertThatThrownBy(() -> resubmit(registered.approvalId(), body))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
