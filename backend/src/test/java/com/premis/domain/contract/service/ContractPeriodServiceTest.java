package com.premis.domain.contract.service;

/*
 * 1222_김주형_호실 임대 상태·공실 일수·만기 예정 계산 테스트 추가
 */

import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.contract.dto.UnitLease;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContractPeriodServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    @Mock
    private ContractTermRepository contractTermRepository;
    @Mock
    private ContractRepository contractRepository;
    @InjectMocks
    private ContractPeriodService contractPeriodService;

    @Test
    @DisplayName("오늘이 계약 기간 안이면 임대 중이고 공실 값은 비운다")
    void returnsLeased() {
        UnitLease lease = leaseOf(false, term(1L, "2026-01-01", "2026-12-21"));

        assertThat(lease).isEqualTo(
                new UnitLease(UnitStatus.LEASED, LocalDate.of(2026, 12, 21), false, null, null));
    }

    @Test
    @DisplayName("11월 30일에 끝난 호실은 12월 1일부터 공실이고 12월 21일에 21일째다")
    void countsVacantDaysFromLastEndDate() {
        UnitLease lease = leaseOf(false,
                term(1L, "2024-01-01", "2024-12-31"), term(2L, "2025-01-01", "2026-11-30"));

        assertThat(lease).isEqualTo(
                new UnitLease(UnitStatus.VACANT, null, false, LocalDate.of(2026, 12, 1), 21L));
    }

    @Test
    @DisplayName("계약이 없던 호실은 등록일부터 공실이다")
    void countsVacantDaysFromCreatedDate() {
        UnitLease lease = leaseOf(false);

        assertThat(lease).isEqualTo(
                new UnitLease(UnitStatus.VACANT, null, false, LocalDate.of(2026, 12, 11), 10L));
    }

    @Test
    @DisplayName("승인 대기 계약만 있으면 승인 대기이고 공실 일수도 센다")
    void returnsPendingApproval() {
        UnitLease lease = leaseOf(true, term(1L, "2025-01-01", "2026-11-30"));

        assertThat(lease.leaseStatus()).isEqualTo(UnitStatus.PENDING_APPROVAL);
        assertThat(lease.vacantDays()).isEqualTo(21L);
    }

    @Test
    @DisplayName("임대 중이면 승인 대기 계약이 있어도 임대 중이다")
    void prefersLeasedOverPending() {
        UnitLease lease = leaseOf(true, term(1L, "2026-01-01", "2027-12-31"));

        assertThat(lease.leaseStatus()).isEqualTo(UnitStatus.LEASED);
    }

    @Test
    @DisplayName("종료일이 다음 분기 첫날부터 마지막 날 사이면 만기 예정이다")
    void marksExpiringInNextQuarter() {
        assertThat(leaseOf(false, term(1L, "2026-01-01", "2026-12-31")).expiring()).isFalse();
        assertThat(leaseOf(false, term(1L, "2026-01-01", "2027-01-01")).expiring()).isTrue();
        assertThat(leaseOf(false, term(1L, "2026-01-01", "2027-03-31")).expiring()).isTrue();
        assertThat(leaseOf(false, term(1L, "2026-01-01", "2027-04-01")).expiring()).isFalse();
    }

    @Test
    @DisplayName("같은 계약에 이어지는 기간이 있으면 마지막 종료일로 만기를 본다")
    void usesLastEndDateOfSameContract() {
        UnitLease lease = leaseOf(false,
                term(1L, "2025-02-01", "2027-01-31"), term(1L, "2027-02-01", "2029-01-31"));

        assertThat(lease.contractEndDate()).isEqualTo(LocalDate.of(2029, 1, 31));
        assertThat(lease.expiring()).isFalse();
    }

    // 2026년 12월 11일에 등록한 호실 하나를 오늘 날짜로 계산한다
    private UnitLease leaseOf(boolean pending, ContractTerm... terms) {
        Unit unit = new Unit(null, "101", 1, new BigDecimal("66.00"), BigDecimal.ZERO);
        ReflectionTestUtils.setField(unit, "id", 10L);
        ReflectionTestUtils.setField(unit, "createdAt", Instant.parse("2026-12-11T00:00:00Z"));
        when(contractTermRepository.findByUnitIdIn(List.of(10L))).thenReturn(List.of(terms));
        when(contractRepository.findPendingUnitIds(List.of(10L))).thenReturn(pending ? Set.of(10L) : Set.of());

        return contractPeriodService.findUnitLeases(List.of(unit), TODAY).get(10L);
    }

    private ContractTerm term(Long contractId, String startDate, String endDate) {
        ContractTerm term = BeanUtils.instantiateClass(ContractTerm.class);
        ReflectionTestUtils.setField(term, "contractId", contractId);
        ReflectionTestUtils.setField(term, "unitId", 10L);
        ReflectionTestUtils.setField(term, "startDate", LocalDate.parse(startDate));
        ReflectionTestUtils.setField(term, "endDate", LocalDate.parse(endDate));
        return term;
    }
}
