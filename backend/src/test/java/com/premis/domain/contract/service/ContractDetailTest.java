package com.premis.domain.contract.service;

/*
 * 1228_김주형_계약 상세의 현재 조건, 진행 중 결재, 변경 이력 테스트 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractChangeHistory;
import com.premis.domain.contract.dto.ContractDetailResponse;
import com.premis.domain.contract.dto.MgmtItemAmount;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, ContractQueryService.class, ContractConditionService.class})
class ContractDetailTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));
    private static final Long ACTIVE = 1L;
    private static final Long NEW = 2L;

    @Autowired
    private ContractQueryService contractQueryService;
    @Autowired
    private JdbcTemplate jdbc;

    // 진행 중인 계약(1)과 아직 승인되지 않은 신규 계약(2)이 있다
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 1, '501', 5, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now())");
        jdbc.update("insert into app.user_account(id, keycloak_sub, username, name, email, role, is_active, created_at) "
                + "values (1, 'sub-1', 'pm', '박피엠', 'pm@premis.test', 'PM', true, now()), "
                + "(2, 'sub-2', 'ceo', '최대표', 'ceo@premis.test', 'EXECUTIVE', true, now())");
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (1, 'COMMON', '공용관리비', true, true, now())");
        saveContract(ACTIVE, 1L, "APPROVED", "100-0001");
        saveTerm(1L, TODAY.minusYears(1), TODAY.minusMonths(1), 1000);
        saveTerm(2L, TODAY.minusMonths(1).plusDays(1), TODAY.plusYears(1), 1100);
        jdbc.update("insert into app.contract_term_mgmt_item(contract_term_id, item_id, amount, created_at) "
                + "values (1, 1, 100, now()), (2, 1, 110, now())");
        saveContract(NEW, 2L, "PENDING", null);
    }

    @Test
    @DisplayName("현재 조건은 오늘 적용되는 임대료와 관리비를 돌려준다")
    void returnsCurrentCondition() {
        ContractDetailResponse contract = contractQueryService.getContract(ACTIVE);

        assertThat(contract.buildingName()).isEqualTo("강남빌딩");
        assertThat(contract.unitNo()).isEqualTo("302");
        assertThat(contract.tenantName()).isEqualTo("가나상사");
        assertThat(contract.status()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(contract.virtualAccountNo()).isEqualTo("100-0001");
        assertThat(contract.currentCondition().startDate()).isEqualTo(TODAY.minusMonths(1).plusDays(1));
        assertThat(contract.currentCondition().rent()).isEqualByComparingTo("1100");
        MgmtItemAmount item = contract.currentCondition().mgmtItems().getFirst();
        assertThat(item.name()).isEqualTo("공용관리비");
        assertThat(item.amount()).isEqualByComparingTo("110");
        assertThat(contract.inApproval()).isFalse();
        assertThat(contract.pendingApproval()).isNull();
        assertThat(contract.histories()).isEmpty();
    }

    @Test
    @DisplayName("변경 이력은 최근에 올린 것부터 사람 이름, 반려 사유와 함께 돌려준다")
    void returnsHistories() {
        saveChange(1L, ACTIVE, "CHANGE", "APPROVED", null, 1100);
        saveChange(2L, ACTIVE, "RENEWAL", "REJECTED", "임대료 확인", 1200);
        saveChange(3L, NEW, "NEW", "PENDING", null, 2000);

        ContractDetailResponse contract = contractQueryService.getContract(ACTIVE);

        assertThat(contract.histories()).extracting(ContractChangeHistory::approvalId).containsExactly(2L, 1L);
        ContractChangeHistory rejected = contract.histories().getFirst();
        assertThat(rejected.changeType()).isEqualTo(ContractChangeType.RENEWAL);
        assertThat(rejected.status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(rejected.rent()).isEqualByComparingTo("1200");
        assertThat(rejected.requesterName()).isEqualTo("박피엠");
        assertThat(rejected.assigneeName()).isEqualTo("최대표");
        assertThat(rejected.reason()).isEqualTo("임대료 확인");
        assertThat(contract.inApproval()).isFalse();
    }

    @Test
    @DisplayName("승인 전 신규 계약은 현재 조건이 비어 있고, 올린 조건을 진행 중 결재에서 보여 준다")
    void returnsPendingNewContract() {
        saveChange(3L, NEW, "NEW", "PENDING", null, 2000);

        ContractDetailResponse contract = contractQueryService.getContract(NEW);

        assertThat(contract.approvalStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(contract.status()).isNull();
        assertThat(contract.currentCondition()).isNull();
        assertThat(contract.virtualAccountNo()).isNull();
        assertThat(contract.inApproval()).isTrue();
        assertThat(contract.pendingApproval().approvalId()).isEqualTo(3L);
        assertThat(contract.pendingApproval().condition().rent()).isEqualByComparingTo("2000");
        assertThat(contract.pendingApproval().condition().mgmtItems())
                .extracting(MgmtItemAmount::name).containsExactly("공용관리비");
    }

    @Test
    @DisplayName("진행 중인 계약에 변경을 올리면 현재 조건은 그대로 두고 올린 조건을 함께 보여 준다")
    void returnsBothConditions() {
        saveChange(4L, ACTIVE, "RENEWAL", "PENDING", null, 1300);

        ContractDetailResponse contract = contractQueryService.getContract(ACTIVE);

        assertThat(contract.currentCondition().rent()).isEqualByComparingTo("1100");
        assertThat(contract.pendingApproval().condition().rent()).isEqualByComparingTo("1300");
    }

    @Test
    @DisplayName("계약서를 첨부했는지 알려 준다")
    void returnsHasContractFile() {
        assertThat(contractQueryService.getContract(ACTIVE).hasContractFile()).isFalse();

        jdbc.update("update app.contract set contract_file_path = 'contracts/a.pdf' where id = ?", NEW);

        assertThat(contractQueryService.getContract(NEW).hasContractFile()).isTrue();
    }

    @Test
    @DisplayName("없는 계약이면 404로 막는다")
    void rejectsUnknown() {
        assertThatThrownBy(() -> contractQueryService.getContract(99L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_NOT_FOUND));
    }

    private void saveContract(Long id, Long unitId, String approvalStatus, String virtualAccountNo) {
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, deposit, source, "
                + "renewal_status, virtual_account_no, created_at) "
                + "values (?, ?, 1, ?, 10000000, 'MANUAL', 'NONE', ?, now())",
                id, unitId, approvalStatus, virtualAccountNo);
    }

    private void saveTerm(Long id, LocalDate start, LocalDate end, int rent) {
        jdbc.update("insert into app.contract_term(id, contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (?, ?, 1, ?, ?, ?, now())", id, ACTIVE, start, end, rent);
    }

    // 결재, 올린 조건, 관리비를 같은 번호로 넣는다
    private void saveChange(Long id, Long contractId, String changeType, String status, String reason, int rent) {
        jdbc.update("insert into app.approval(id, type, contract_id, requester_id, assignee_id, status, "
                + "reject_reason, created_at) values (?, 'CONTRACT_CHANGE', ?, 1, 2, ?, ?, now())",
                id, contractId, status, reason);
        jdbc.update("insert into app.contract_change_request(id, approval_id, contract_id, change_type, "
                + "new_start, new_end, new_rent, created_at) values (?, ?, ?, ?, ?, ?, ?, now())",
                id, id, contractId, changeType, TODAY.plusYears(1).plusDays(1), TODAY.plusYears(2), rent);
        jdbc.update("insert into app.contract_change_mgmt_item(change_request_id, item_id, amount, created_at) "
                + "values (?, 1, 120, now())", id);
    }
}
