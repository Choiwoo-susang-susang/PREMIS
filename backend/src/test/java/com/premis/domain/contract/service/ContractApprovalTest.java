package com.premis.domain.contract.service;

/*
 * 1223_백종민_계약 결재를 처리하면 계약 조건과 결재 화면 정보가 맞게 바뀌는지 테스트 추가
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

import com.premis.domain.approval.dto.ApprovalTargetSummary;
import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.contract.dto.ContractCondition;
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
        ContractApprovalHandler.class, ContractApprovalReader.class})
class ContractApprovalTest {

    private static final Long CONTRACT = 10L;
    private static final Long OTHER_CONTRACT = 20L;
    private static final Long PM = 2L;
    private static final Long EXECUTIVE = 7L;
    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final LocalDate END = LocalDate.of(2026, 12, 31);
    private static final LocalDate AUGUST = LocalDate.of(2026, 8, 1);
    private static final LocalDate NEXT_START = LocalDate.of(2027, 1, 1);
    private static final LocalDate NEXT_END = LocalDate.of(2027, 12, 31);

    @Autowired
    private ContractApprovalHandler handler;

    @Autowired
    private ContractApprovalReader reader;

    @Autowired
    private ContractTermRepository termRepository;

    @Autowired
    private ContractTermMgmtItemRepository termItemRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    // 강남빌딩 302호를 가나상사가 2026년 1년 동안 100만 원(청소비 10만 원)에 쓰고 있다
    @BeforeEach
    void setUp() {
        insertUnit();
        insertContract(CONTRACT, 1L, "가나상사");
        insertTerm(CONTRACT, START, END, 1_000_000);
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'CLEANING', '청소비', true, true, now()), (2, 'SECURITY', '경비비', true, true, now())");
        jdbc.update("insert into app.contract_term_mgmt_item(contract_term_id, item_id, amount, created_at) "
                + "select id, 1, 100000, now() from app.contract_term");
    }

    // 갱신을 승인하면 기존 조건은 그대로 두고 새 조건을 뒤에 붙인다
    @Test
    void onApproved_addsNextTerm_whenRenewal() {
        approve(submit(ContractChangeType.RENEWAL, NEXT_START, NEXT_END, 1_200_000));

        List<ContractTerm> terms = findTerms();
        assertThat(terms).hasSize(2);
        assertTerm(terms.get(0), START, END, 1_000_000);
        assertTerm(terms.get(1), NEXT_START, NEXT_END, 1_200_000);
        assertItems(terms.get(0), new MgmtItemAmount(1L, "청소비", BigDecimal.valueOf(100_000)));
        assertItems(terms.get(1), newItems());
    }

    // 변경을 승인하면 기존 조건은 새 시작일 전날에 끝나고 새 조건이 이어진다
    @Test
    void onApproved_splitsTerm_whenChange() {
        approve(submit(ContractChangeType.CHANGE, AUGUST, END, 1_200_000));

        List<ContractTerm> terms = findTerms();
        assertThat(terms).hasSize(2);
        assertTerm(terms.get(0), START, LocalDate.of(2026, 7, 31), 1_000_000);
        assertTerm(terms.get(1), AUGUST, END, 1_200_000);
        assertItems(terms.get(1), newItems());
    }

    // 정정을 승인하면 조건 수는 그대로이고 임대료와 관리비만 바뀐다
    @Test
    void onApproved_fixesSameTerm_whenCorrection() {
        Long termId = findTerms().getFirst().getId();

        approve(submit(ContractChangeType.CORRECTION, START, END, 1_200_000));

        List<ContractTerm> terms = findTerms();
        assertThat(terms).hasSize(1);
        assertThat(terms.getFirst().getId()).isEqualTo(termId);
        assertTerm(terms.getFirst(), START, END, 1_200_000);
        assertItems(terms.getFirst(), newItems());
    }

    // 새 조건에 만든 결재 내용 번호와 올린 PM이 남는다
    @Test
    void onApproved_keepsWhoAndWhy_whenTermAdded() {
        Approval approval = submit(ContractChangeType.RENEWAL, NEXT_START, NEXT_END, 1_200_000);

        approve(approval);

        ContractTerm added = findTerms().getLast();
        assertThat(added.getChangeRequestId()).isNotNull();
        assertThat(added.getCreatedBy()).isEqualTo(PM);
        assertThat(jdbc.queryForObject("select user_id from app.audit_log where action = 'CONTRACT_RENEWAL'",
                Long.class)).isEqualTo(EXECUTIVE);
    }

    // 갱신 기간에 같은 호실의 다른 계약이 이미 있으면 409이고 조건이 늘지 않는다
    @Test
    void onApproved_throwsOverlap_whenOtherContractInPeriod() {
        insertContract(OTHER_CONTRACT, 2L, "다라상사");
        insertTerm(OTHER_CONTRACT, NEXT_END, NEXT_END.plusYears(1), 900_000);
        Approval approval = submit(ContractChangeType.RENEWAL, NEXT_START, NEXT_END, 1_200_000);

        assertError(approval, ErrorCode.CONTRACT_PERIOD_OVERLAP);
        assertThat(findTerms()).hasSize(1);
    }

    // 결재를 올린 뒤 기존 조건의 기간이 달라졌으면 409
    @Test
    void onApproved_throwsTermChanged_whenBaseTermMissing() {
        Approval approval = submit(ContractChangeType.CORRECTION, START, END, 1_200_000);
        jdbc.update("update app.contract_term set end_date = ?", END.minusDays(1));

        assertError(approval, ErrorCode.CONTRACT_TERM_CHANGED);
    }

    // 신규 승인은 가상계좌번호 배정과 함께 만들 때까지 막아 둔다
    @Test
    void onApproved_throws_whenNew() {
        Approval approval = submit(ContractChangeType.NEW, NEXT_START, NEXT_END, 1_200_000);

        assertThatThrownBy(() -> approve(approval)).isInstanceOf(IllegalStateException.class);
    }

    // 신규를 반려·기각하면 계약도 반려·기각이 된다
    @Test
    void onRejected_changesContractStatus_whenNew() {
        reject(submit(ContractChangeType.NEW, NEXT_START, NEXT_END, 1_200_000));
        assertThat(findContractStatus()).isEqualTo(ApprovalStatus.REJECTED);

        dismiss(submit(ContractChangeType.NEW, NEXT_START, NEXT_END, 1_200_000));
        assertThat(findContractStatus()).isEqualTo(ApprovalStatus.DISMISSED);
    }

    // 갱신·변경·정정은 반려·기각해도 계약과 조건이 그대로다
    @Test
    void onRejected_keepsContract_whenNotNew() {
        reject(submit(ContractChangeType.RENEWAL, NEXT_START, NEXT_END, 1_200_000));
        dismiss(submit(ContractChangeType.CORRECTION, START, END, 1_200_000));

        assertThat(findContractStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(findTerms()).hasSize(1);
        assertTerm(findTerms().getFirst(), START, END, 1_000_000);
    }

    // 목록에는 올린 종류와 "건물 호실 · 임차인"이 나온다
    @Test
    void findSummaries_returnsTypeAndName_whenSubmitted() {
        Long approvalId = submit(ContractChangeType.RENEWAL, NEXT_START, NEXT_END, 1_200_000).getId();

        assertThat(reader.findSummaries(List.of(approvalId, 999L))).containsOnlyKeys(approvalId)
                .containsEntry(approvalId, new ApprovalTargetSummary("RENEWAL", "강남빌딩 302호 · 가나상사"));
    }

    // 승인해서 임대료가 바뀐 뒤에도 상세의 기존 조건은 바뀌기 전 값이다
    @Test
    void findChange_keepsOldRent_whenApproved() {
        Approval approval = submit(ContractChangeType.CORRECTION, START, END, 1_200_000);
        assertBeforeAndAfter(approval);

        approve(approval);

        assertBeforeAndAfter(approval);
    }

    // 신규는 새 조건만 있고, 올린 내용이 없는 결재는 둘 다 비어 있다
    @Test
    void findChange_returnsNullBefore_whenNoBaseTerm() {
        Approval approval = submit(ContractChangeType.NEW, NEXT_START, NEXT_END, 1_200_000);

        assertThat(reader.findChange(approval.getId()).before()).isNull();
        assertThat(reader.findChange(approval.getId()).after()).isNotNull();
        assertThat(reader.findChange(999L).after()).isNull();
    }

    private void insertUnit() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now())");
    }

    private void insertContract(Long contractId, Long tenantId, String tenantName) {
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (?, ?, ?, true, now())", tenantId, "T0000" + tenantId, tenantName);
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, "
                        + "deposit, source, renewal_status, created_at) "
                        + "values (?, 1, ?, 'APPROVED', 0, 'MANUAL', 'NONE', now())",
                contractId, tenantId);
    }

    private void insertTerm(Long contractId, LocalDate start, LocalDate end, long rent) {
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (?, 1, ?, ?, ?, now())", contractId, start, end, rent);
    }

    // PM이 올린 상태: 대기 결재, 새 조건, 새 관리비 두 항목
    private Approval submit(ContractChangeType type, LocalDate start, LocalDate end, long rent) {
        Approval approval = entityManager.persist(
                Approval.submit(ApprovalType.CONTRACT_CHANGE, CONTRACT, PM, EXECUTIVE));
        ContractChangeRequest change = entityManager.persist(new ContractChangeRequest(
                approval.getId(), CONTRACT, type, start, end, BigDecimal.valueOf(rent), null, null, PM));
        for (MgmtItemAmount item : newItems()) {
            entityManager.persist(new ContractChangeMgmtItem(change.getId(), item.itemId(), item.amount()));
        }
        entityManager.flush();
        return approval;
    }

    private void approve(Approval approval) {
        approval.approve(EXECUTIVE);
        handler.onApproved(approval);
        reload();
    }

    private void reject(Approval approval) {
        approval.reject(EXECUTIVE, "임대료 확인");
        handler.onRejected(approval);
        reload();
    }

    private void dismiss(Approval approval) {
        approval.dismiss(EXECUTIVE, "계약 안 함");
        handler.onDismissed(approval);
        reload();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private List<ContractTerm> findTerms() {
        return termRepository.findByContractIdOrderByStartDateAsc(CONTRACT);
    }

    private ApprovalStatus findContractStatus() {
        return entityManager.find(Contract.class, CONTRACT).getApprovalStatus();
    }

    private MgmtItemAmount[] newItems() {
        return new MgmtItemAmount[] {
                new MgmtItemAmount(1L, "청소비", BigDecimal.valueOf(120_000)),
                new MgmtItemAmount(2L, "경비비", BigDecimal.valueOf(50_000))
        };
    }

    private void assertTerm(ContractTerm term, LocalDate start, LocalDate end, long rent) {
        assertThat(term.getStartDate()).isEqualTo(start);
        assertThat(term.getEndDate()).isEqualTo(end);
        assertThat(term.getRent()).isEqualByComparingTo(BigDecimal.valueOf(rent));
    }

    private void assertItems(ContractTerm term, MgmtItemAmount... expected) {
        assertThat(termItemRepository.findAmounts(term.getId())).containsExactly(expected);
    }

    private void assertError(Approval approval, ErrorCode expected) {
        assertThatThrownBy(() -> approve(approval))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    // 기존 조건은 100만 원에 청소비만, 새 조건은 120만 원에 두 항목
    private void assertBeforeAndAfter(Approval approval) {
        ContractCondition before = (ContractCondition) reader.findChange(approval.getId()).before();
        ContractCondition after = (ContractCondition) reader.findChange(approval.getId()).after();
        assertThat(before.rent()).isEqualByComparingTo("1000000");
        assertThat(before.mgmtItems()).extracting(MgmtItemAmount::name).containsExactly("청소비");
        assertThat(after.rent()).isEqualByComparingTo("1200000");
        assertThat(after.mgmtItems()).extracting(MgmtItemAmount::name).containsExactly("청소비", "경비비");
    }
}
