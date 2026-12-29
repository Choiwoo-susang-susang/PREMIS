package com.premis.domain.contract.service;

/*
 * 1223_김주형_계약 등록이 저장되는 값과 막는 조건 테스트 생성
 * 1225_백종민_결재를 올릴 때 쓰는 알림 서비스 연결 추가
 * 1229_백종민_계약 등록 서비스가 쓰는 감사 로그 서비스 연결 추가
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.repository.ApprovalEventRepository;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.contract.dto.ContractCreateRequest;
import com.premis.domain.contract.dto.ContractCreateResponse;
import com.premis.domain.contract.dto.MgmtItemRequest;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import com.premis.domain.contract.entity.ContractSource;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.notification.service.NotificationService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.global.audit.AuditLogService;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import({JpaAuditingConfig.class, AuditLogService.class, ContractService.class, ApprovalSubmitService.class,
        ApprovalNotifier.class, NotificationService.class})
class ContractCreateTest {

    private static final LocalDate START = LocalDate.of(2027, 1, 1);
    private static final LocalDate END = LocalDate.of(2027, 12, 31);
    private static final List<MgmtItemRequest> ITEMS = List.of(item(1L, 100_000), item(2L, 50_000));

    @Autowired
    private ContractService contractService;
    @Autowired
    private ContractRepository contractRepository;
    @Autowired
    private ContractChangeRequestRepository changeRequestRepository;
    @Autowired
    private ContractChangeMgmtItemRepository changeMgmtItemRepository;
    @Autowired
    private ApprovalEventRepository approvalEventRepository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private final Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("pm").build();
    private Long pmId;
    private Long executiveId;

    // 302호, 임차인 가나상사, 관리비 항목 3개(일괄은 사용 안 함), PM과 경영진이 있다
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now())");
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now()), (2, 'SECURITY', '경비비', true, true, now()), "
                + "(3, 'LUMP', '일괄', true, false, now())");
        pmId = saveUser("pm", "PM");
        executiveId = saveUser("executive", "EXECUTIVE");
    }

    @Test
    @DisplayName("등록하면 계약은 승인 대기로, 등록자는 PM으로 저장되고 가상계좌번호는 비어 있다")
    void savesPendingContract() {
        ContractCreateResponse response = create(START, END);

        assertThat(response.mgmtFeeTotal()).isEqualByComparingTo("150000");
        Contract contract = contractRepository.findById(response.contractId()).orElseThrow();
        assertThat(contract.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(contract.getDeposit()).isEqualByComparingTo("10000000");
        assertThat(contract.getSource()).isEqualTo(ContractSource.MANUAL);
        assertThat(contract.getRenewalStatus()).isEqualTo(ContractRenewalStatus.NONE);
        assertThat(contract.getCreatedBy()).isEqualTo(pmId);
        assertThat(contract.getVirtualAccountNo()).isNull();
    }

    @Test
    @DisplayName("등록하면 결재와 상신 기록, 신청 조건, 관리비가 함께 저장된다")
    void savesApprovalAndCondition() {
        ContractCreateResponse response = create(START, END);

        Approval approval = entityManager.find(Approval.class, response.approvalId());
        assertThat(approval.getContractId()).isEqualTo(response.contractId());
        assertThat(approval.getAssigneeId()).isEqualTo(executiveId);
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(approvalEventRepository.findAll())
                .extracting(ApprovalEvent::getAction).containsExactly(ApprovalAction.SUBMIT);

        ContractChangeRequest change = changeRequestRepository.findByApprovalId(approval.getId()).orElseThrow();
        assertThat(change.getChangeType()).isEqualTo(ContractChangeType.NEW);
        assertThat(change.getNewStart()).isEqualTo(START);
        assertThat(change.getNewEnd()).isEqualTo(END);
        assertThat(change.getNewRent()).isEqualByComparingTo("1000000");
        assertThat(changeMgmtItemRepository.findByChangeRequestIdOrderByItemIdAsc(change.getId()))
                .extracting(ContractChangeMgmtItem::getItemId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("승인 대기 신규 계약과 하루라도 겹치면 막고, 다음 날부터면 등록한다")
    void checksPendingOverlap() {
        create(START, END);

        assertError(request(END, END.plusYears(1), ITEMS), ErrorCode.CONTRACT_PERIOD_OVERLAP);
        assertThat(create(END.plusDays(1), END.plusYears(1)).contractId()).isNotNull();
    }

    @Test
    @DisplayName("승인된 계약과 기간이 겹치면 막는다")
    void rejectsApprovedOverlap() {
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (99, 1, ?, ?, 900000, now())", START.minusYears(1), START);

        assertError(request(START, END, ITEMS), ErrorCode.CONTRACT_PERIOD_OVERLAP);
    }

    @Test
    @DisplayName("종료일이 시작일과 같거나 빠르면 막는다")
    void rejectsInvalidPeriod() {
        assertError(request(START, START, ITEMS), ErrorCode.INVALID_CONTRACT_PERIOD);
        assertError(request(END, START, ITEMS), ErrorCode.INVALID_CONTRACT_PERIOD);
    }

    @Test
    @DisplayName("렌트프리는 한쪽만 넣거나 계약 기간을 벗어나면 막는다")
    void rejectsInvalidRentFree() {
        assertError(rentFree(START, null), ErrorCode.INVALID_RENT_FREE);
        assertError(rentFree(START.minusDays(1), START), ErrorCode.INVALID_RENT_FREE);
        assertError(rentFree(END, END.plusDays(1)), ErrorCode.INVALID_RENT_FREE);
        assertThat(contractService.createContract(jwt, rentFree(START, START.plusMonths(1))).contractId()).isNotNull();
    }

    @Test
    @DisplayName("관리비 항목이 두 번 있거나, 없는 항목이거나, 사용하지 않는 항목이면 막는다")
    void rejectsInvalidMgmtItems() {
        assertError(request(START, END, List.of(item(1L, 100), item(1L, 200))), ErrorCode.INVALID_MGMT_ITEM);
        assertError(request(START, END, List.of(item(99L, 100))), ErrorCode.INVALID_MGMT_ITEM);
        assertError(request(START, END, List.of(item(3L, 100))), ErrorCode.INVALID_MGMT_ITEM);
    }

    @Test
    @DisplayName("관리비가 없는 계약도 등록할 수 있고 합계는 0원이다")
    void acceptsEmptyMgmtItems() {
        assertThat(contractService.createContract(jwt, request(START, END, List.of())).mgmtFeeTotal())
                .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("사용 중지된 호실이나 건물에는 등록하지 않는다")
    void rejectsInactiveUnit() {
        jdbc.update("update app.unit set is_active = false");
        assertError(request(START, END, ITEMS), ErrorCode.UNIT_INACTIVE);

        entityManager.clear();
        jdbc.update("update app.unit set is_active = true");
        jdbc.update("update app.building set is_active = false");
        assertError(request(START, END, ITEMS), ErrorCode.UNIT_INACTIVE);
    }

    @Test
    @DisplayName("사용 중지된 임차인으로는 등록하지 않는다")
    void rejectsInactiveTenant() {
        jdbc.update("update app.tenant set is_active = false");

        assertError(request(START, END, ITEMS), ErrorCode.TENANT_INACTIVE);
    }

    @Test
    @DisplayName("없는 호실이나 임차인이면 404로 막는다")
    void rejectsUnknownUnitOrTenant() {
        assertError(new ContractCreateRequest(99L, 1L, BigDecimal.ZERO, START, END, BigDecimal.ZERO,
                null, null, ITEMS, executiveId), ErrorCode.UNIT_NOT_FOUND);
        assertError(new ContractCreateRequest(1L, 99L, BigDecimal.ZERO, START, END, BigDecimal.ZERO,
                null, null, ITEMS, executiveId), ErrorCode.TENANT_NOT_FOUND);
    }

    @Test
    @DisplayName("수신자가 경영진이 아니면 막는다")
    void rejectsInvalidAssignee() {
        assertError(new ContractCreateRequest(1L, 1L, BigDecimal.ZERO, START, END, BigDecimal.ZERO,
                null, null, ITEMS, pmId), ErrorCode.INVALID_ASSIGNEE);
    }

    private Long saveUser(String sub, String role) {
        return entityManager.persistAndFlush(UserAccount.create(
                sub, sub, sub, sub + "@premis.test", role, OffsetDateTime.now())).getId();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private ContractCreateResponse create(LocalDate start, LocalDate end) {
        ContractCreateResponse response = contractService.createContract(jwt, request(start, end, ITEMS));
        entityManager.flush();
        entityManager.clear();
        return response;
    }

    private ContractCreateRequest request(LocalDate start, LocalDate end, List<MgmtItemRequest> items) {
        return new ContractCreateRequest(1L, 1L, BigDecimal.valueOf(10_000_000), start, end,
                BigDecimal.valueOf(1_000_000), null, null, items, executiveId);
    }

    private ContractCreateRequest rentFree(LocalDate freeStart, LocalDate freeEnd) {
        return new ContractCreateRequest(1L, 1L, BigDecimal.valueOf(10_000_000), START, END,
                BigDecimal.valueOf(1_000_000), freeStart, freeEnd, ITEMS, executiveId);
    }

    private static MgmtItemRequest item(Long itemId, long amount) {
        return new MgmtItemRequest(itemId, BigDecimal.valueOf(amount));
    }

    private void assertError(ContractCreateRequest request, ErrorCode errorCode) {
        assertThatThrownBy(() -> contractService.createContract(jwt, request))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(errorCode));
    }
}
