package com.premis.domain.contract.service;

/*
 * 1224_백종민_신규 계약을 승인하면 계약이 시작되고 가상계좌번호가 생기는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.contract.dto.MgmtItemAmount;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermMgmtItemRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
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
@Import({JpaAuditingConfig.class, AuditLogService.class, ContractConditionService.class,
        VirtualAccountService.class, ContractApprovalHandler.class})
// 표는 엔티티를 보고 만들어지지만 시퀀스는 아니라서 테스트 DB에 직접 만든다
@Sql(statements = "create sequence if not exists app.virtual_account_seq",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class ContractNewApprovalTest {

    private static final Long PM = 2L;
    private static final Long EXECUTIVE = 7L;
    private static final Long UNIT_302 = 1L;
    private static final Long UNIT_303 = 2L;
    private static final LocalDate START = LocalDate.of(2027, 1, 15);
    private static final LocalDate END = LocalDate.of(2028, 1, 14);
    private static final LocalDate FREE_END = LocalDate.of(2027, 2, 14);

    @Autowired
    private ContractApprovalHandler handler;

    @Autowired
    private ContractTermRepository termRepository;

    @Autowired
    private ContractTermMgmtItemRepository termItemRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    // 강남빌딩 302호와 303호가 비어 있고, 임차인 가나상사가 있다
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 1, '303', 3, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now())");
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now())");
    }

    // 승인하면 계약이 승인 상태가 되고 9001로 시작하는 12자리 번호가 생긴다
    @Test
    void onApproved_givesVirtualAccount_whenNew() {
        Approval approval = submitNew(UNIT_302);
        assertThat(findContract(approval).getVirtualAccountNo()).isNull();

        approve(approval);

        assertThat(findContract(approval).getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(findContract(approval).getVirtualAccountNo()).matches("9001\\d{8}");
    }

    // 올린 기간·임대료·렌트프리·관리비 그대로 첫 계약 조건이 생긴다
    @Test
    void onApproved_createsFirstTerm_whenNew() {
        Approval approval = submitNew(UNIT_302);

        approve(approval);

        List<ContractTerm> terms = findTerms(approval);
        assertThat(terms).hasSize(1);
        assertSubmittedTerm(terms.getFirst());
    }

    // 계약마다 번호가 다르다
    @Test
    void onApproved_givesDifferentNumbers_whenTwoContracts() {
        Approval first = submitNew(UNIT_302);
        Approval second = submitNew(UNIT_303);

        approve(first);
        approve(second);

        assertThat(findContract(second).getVirtualAccountNo())
                .isNotEqualTo(findContract(first).getVirtualAccountNo());
    }

    // 갱신을 승인해도 처음 받은 번호를 계속 쓴다
    @Test
    void onApproved_keepsNumber_whenRenewed() {
        Approval approval = submitNew(UNIT_302);
        approve(approval);
        String firstNumber = findContract(approval).getVirtualAccountNo();

        approve(submit(approval.getContractId(), ContractChangeType.RENEWAL, END.plusDays(1), END.plusYears(1)));

        assertThat(findTerms(approval)).hasSize(2);
        assertThat(findContract(approval).getVirtualAccountNo()).isEqualTo(firstNumber);
    }

    // 그사이 같은 호실에 기간이 겹치는 계약이 생겼으면 409이고, 계약은 승인 대기로 남는다
    @Test
    void onApproved_throwsOverlap_whenUnitTaken() {
        Approval approval = submitNew(UNIT_302);
        approve(submitNew(UNIT_302));

        assertThatThrownBy(() -> approve(approval))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CONTRACT_PERIOD_OVERLAP);
        assertThat(findContract(approval).getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(findContract(approval).getVirtualAccountNo()).isNull();
    }

    // PM이 신규 계약을 등록한 상태: 승인 대기 계약과 대기 결재
    private Approval submitNew(Long unitId) {
        Contract contract = entityManager.persist(new Contract(unitId, 1L, BigDecimal.valueOf(10_000_000), PM));
        return submit(contract.getId(), ContractChangeType.NEW, START, END);
    }

    private Approval submit(Long contractId, ContractChangeType type, LocalDate start, LocalDate end) {
        Approval approval = entityManager.persist(
                Approval.submit(ApprovalType.CONTRACT_CHANGE, contractId, PM, EXECUTIVE));
        LocalDate freeStart = type == ContractChangeType.NEW ? START : null;
        LocalDate freeEnd = type == ContractChangeType.NEW ? FREE_END : null;
        ContractChangeRequest change = entityManager.persist(new ContractChangeRequest(approval.getId(), contractId,
                type, start, end, BigDecimal.valueOf(1_000_000), freeStart, freeEnd, PM));
        entityManager.persist(new ContractChangeMgmtItem(change.getId(), 1L, BigDecimal.valueOf(100_000)));
        entityManager.flush();
        return approval;
    }

    private void approve(Approval approval) {
        approval.approve(EXECUTIVE);
        handler.onApproved(approval);
        reload();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Contract findContract(Approval approval) {
        return entityManager.find(Contract.class, approval.getContractId());
    }

    private List<ContractTerm> findTerms(Approval approval) {
        return termRepository.findByContractIdOrderByStartDateAsc(approval.getContractId());
    }

    private void assertSubmittedTerm(ContractTerm term) {
        assertThat(term.getUnitId()).isEqualTo(UNIT_302);
        assertThat(term.getStartDate()).isEqualTo(START);
        assertThat(term.getEndDate()).isEqualTo(END);
        assertThat(term.getRent()).isEqualByComparingTo("1000000");
        assertThat(term.getRentFreeStart()).isEqualTo(START);
        assertThat(term.getRentFreeEnd()).isEqualTo(FREE_END);
        assertThat(term.getChangeRequestId()).isNotNull();
        assertThat(term.getCreatedBy()).isEqualTo(PM);
        assertThat(termItemRepository.findAmounts(term.getId()))
                .containsExactly(new MgmtItemAmount(1L, "청소비", BigDecimal.valueOf(100_000)));
    }
}
