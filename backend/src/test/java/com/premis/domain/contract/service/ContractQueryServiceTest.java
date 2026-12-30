package com.premis.domain.contract.service;

/*
 * 1227_김주형_계약 목록의 검색 조건과 상태, 임대료 테스트 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractResponse;
import com.premis.domain.contract.dto.ContractSearchCondition;
import com.premis.domain.contract.entity.ContractRenewalStatus;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.global.common.PageResponse;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, ContractQueryService.class, ContractConditionService.class})
class ContractQueryServiceTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));
    private static final Long ENDED = 1L;
    private static final Long ACTIVE = 2L;
    private static final Long BEFORE_START = 3L;
    private static final Long PENDING = 4L;
    private static final Long REJECTED = 5L;

    @Autowired
    private ContractQueryService contractQueryService;
    @Autowired
    private JdbcTemplate jdbc;

    // 강남빌딩에 종료·진행·승인 대기·반려, 서초빌딩에 시작 전 계약이 있다
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now()), (2, 1, '서초빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 2, '501', 5, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now()), (2, 'T00002', '다라상사', true, now())");
        saveContract(ENDED, 1L, 1L, "APPROVED");
        saveTerm(ENDED, 1L, TODAY.minusYears(3), TODAY.minusYears(2), 900);
        // 1년 전에 시작해 한 달 전에 임대료가 바뀌고, 다음 달부터 갱신되는 계약
        saveContract(ACTIVE, 1L, 2L, "APPROVED");
        saveTerm(ACTIVE, 1L, TODAY.minusYears(1), TODAY.minusMonths(1), 1000);
        saveTerm(ACTIVE, 1L, TODAY.minusMonths(1).plusDays(1), TODAY.plusMonths(1), 1100);
        saveTerm(ACTIVE, 1L, TODAY.plusMonths(1).plusDays(1), TODAY.plusYears(1), 1200);
        saveContract(BEFORE_START, 2L, 1L, "APPROVED");
        saveTerm(BEFORE_START, 2L, TODAY.plusDays(1), TODAY.plusYears(2), 2000);
        saveContract(PENDING, 1L, 1L, "PENDING");
        saveContract(REJECTED, 1L, 1L, "REJECTED");
    }

    @Test
    @DisplayName("조건이 없으면 승인과 승인 대기 계약을 최신 순으로 돌려준다")
    void findsAll() {
        assertThat(ids(condition(null, null, null))).containsExactly(PENDING, BEFORE_START, ACTIVE, ENDED);
    }

    @Test
    @DisplayName("기간은 첫 시작일부터 마지막 종료일까지, 임대료는 오늘 적용되는 조건으로 돌려준다")
    void returnsPeriodAndCurrentRent() {
        ContractResponse contract = find(condition(null, ContractStatus.ACTIVE, null)).getFirst();

        assertThat(contract.contractId()).isEqualTo(ACTIVE);
        assertThat(contract.buildingName()).isEqualTo("강남빌딩");
        assertThat(contract.unitNo()).isEqualTo("302");
        assertThat(contract.tenantName()).isEqualTo("다라상사");
        assertThat(contract.startDate()).isEqualTo(TODAY.minusYears(1));
        assertThat(contract.endDate()).isEqualTo(TODAY.plusYears(1));
        assertThat(contract.rent()).isEqualByComparingTo("1100");
        assertThat(contract.status()).isEqualTo(ContractStatus.ACTIVE);
    }

    @Test
    @DisplayName("시작 전·진행·종료로 거르고, 시작 전 계약은 첫 임대료를 돌려준다")
    void filtersByStatus() {
        assertThat(ids(condition(null, ContractStatus.ACTIVE, null))).containsExactly(ACTIVE);
        assertThat(ids(condition(null, ContractStatus.ENDED, null))).containsExactly(ENDED);
        List<ContractResponse> beforeStart = find(condition(null, ContractStatus.BEFORE_START, null));
        assertThat(beforeStart).extracting(ContractResponse::contractId).containsExactly(BEFORE_START);
        assertThat(beforeStart.getFirst().rent()).isEqualByComparingTo("2000");
    }

    @Test
    @DisplayName("승인 전 계약은 기간, 임대료, 계약 상태가 비어 있다")
    void leavesPendingEmpty() {
        ContractResponse pending = find(condition(null, null, ApprovalStatus.PENDING)).getFirst();

        assertThat(pending.startDate()).isNull();
        assertThat(pending.endDate()).isNull();
        assertThat(pending.rent()).isNull();
        assertThat(pending.status()).isNull();
        assertThat(ids(condition(null, null, ApprovalStatus.REJECTED))).containsExactly(REJECTED);
    }

    @Test
    @DisplayName("건물, 임차인, 만기 대응 상태로 거른다")
    void filtersByOthers() {
        jdbc.update("update app.contract set renewal_status = 'RENEW' where id = ?", ACTIVE);

        assertThat(ids(condition(2L, null, null))).containsExactly(BEFORE_START);
        assertThat(ids(new ContractSearchCondition(null, 2L, null, null, null, null, null))).containsExactly(ACTIVE);
        assertThat(ids(new ContractSearchCondition(null, null, null, ContractRenewalStatus.RENEW, null, null, null)))
                .containsExactly(ACTIVE);
    }

    @Test
    @DisplayName("계약 기간이 검색 기간과 하루라도 겹치면 찾고, 시작일이 종료일보다 늦으면 400으로 막는다")
    void filtersByPeriod() {
        LocalDate endedDate = TODAY.minusYears(2);

        assertThat(ids(period(endedDate, endedDate))).containsExactly(ENDED);
        assertThat(ids(period(endedDate.plusDays(1), endedDate.plusDays(2)))).isEmpty();
        assertThat(ids(period(TODAY.plusDays(1), null))).containsExactly(BEFORE_START, ACTIVE);
        assertThat(ids(period(null, TODAY))).containsExactly(ACTIVE, ENDED);
        assertThatThrownBy(() -> find(period(TODAY, TODAY.minusDays(1))))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    @DisplayName("한 쪽 크기만큼 잘라서 주고 전체 건수를 함께 돌려준다")
    void returnsPage() {
        PageResponse<ContractResponse> second = contractQueryService.getContracts(condition(null, null, null), 1, 3);

        assertThat(second.content()).extracting(ContractResponse::contractId).containsExactly(ENDED);
        assertThat(second.totalElements()).isEqualTo(4);
        assertThat(second.totalPages()).isEqualTo(2);
    }

    private ContractSearchCondition condition(Long buildingId, ContractStatus status, ApprovalStatus approvalStatus) {
        return new ContractSearchCondition(buildingId, null, status, null, approvalStatus, null, null);
    }

    private ContractSearchCondition period(LocalDate from, LocalDate to) {
        return new ContractSearchCondition(null, null, null, null, null, from, to);
    }

    private List<ContractResponse> find(ContractSearchCondition condition) {
        return contractQueryService.getContracts(condition, 0, 20).content();
    }

    private List<Long> ids(ContractSearchCondition condition) {
        return find(condition).stream().map(ContractResponse::contractId).toList();
    }

    private void saveContract(Long id, Long unitId, Long tenantId, String approvalStatus) {
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, deposit, source, "
                + "renewal_status, created_at) values (?, ?, ?, ?, 10000000, 'MANUAL', 'NONE', now())",
                id, unitId, tenantId, approvalStatus);
    }

    private void saveTerm(Long contractId, Long unitId, LocalDate start, LocalDate end, int rent) {
        jdbc.update("insert into app.contract_term(contract_id, unit_id, start_date, end_date, rent, created_at) "
                + "values (?, ?, ?, ?, ?, now())", contractId, unitId, start, end, rent);
    }
}
