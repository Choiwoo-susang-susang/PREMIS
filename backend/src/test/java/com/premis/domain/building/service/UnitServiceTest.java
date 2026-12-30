package com.premis.domain.building.service;

/*
 * 1217_김주형_호실 등록·수정·사용 중지 규칙 테스트 생성
 * 1222_김주형_목표 임대료 저장, 호실 목록·상세 테스트 추가
 * 1227_김암_호실별 누적 공실 손실 테스트 추가
 * 1230_김암_공실 호실 목록 테스트 추가
 */

import com.premis.domain.building.dto.UnitDetailResponse;
import com.premis.domain.building.dto.UnitResponse;
import com.premis.domain.building.dto.UnitSaveRequest;
import com.premis.domain.building.dto.VacantUnitListResponse;
import com.premis.domain.building.dto.VacantUnitResponse;
import com.premis.domain.building.dto.VacantUnitSort;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.dto.UnitContract;
import com.premis.domain.contract.dto.UnitLease;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UnitServiceTest {

    @Mock
    private UnitRepository unitRepository;
    @Mock
    private BuildingRepository buildingRepository;
    @Mock
    private ContractPeriodService contractPeriodService;
    @Mock
    private NoiService noiService;
    @InjectMocks
    private UnitService unitService;

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final UnitLease LEASED =
            new UnitLease(UnitStatus.LEASED, LocalDate.of(2027, 1, 31), true, null, null);
    private static final UnitLease VACANT =
            new UnitLease(UnitStatus.VACANT, null, false, LocalDate.of(2026, 12, 1), 21L);
    private static final UnitLease PENDING =
            new UnitLease(UnitStatus.PENDING_APPROVAL, null, false, LocalDate.of(2026, 12, 1), 21L);

    private final Building building = new Building(null, "가람타워", "서울", "강남구");

    @Test
    @DisplayName("같은 건물에 같은 호실 번호가 있으면 등록하지 않는다")
    void rejectsDuplicateUnitNo() {
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.existsByBuildingIdAndUnitNo(1L, "101")).thenReturn(true);

        assertErrorCode(() -> unitService.createUnit(1L, request(" 101 ")), ErrorCode.DUPLICATE_UNIT_NO);
        verify(unitRepository, never()).save(any());
    }

    @Test
    @DisplayName("0층은 등록할 수 없다")
    void rejectsGroundFloorZero() {
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));

        assertErrorCode(() -> unitService.createUnit(1L, new UnitSaveRequest("001", 0, BigDecimal.TEN, null)),
                ErrorCode.INVALID_FLOOR);
    }

    @Test
    @DisplayName("목표 임대료를 비우고 등록하면 0으로 저장한다")
    void savesZeroWhenTargetRentIsEmpty() {
        assertThat(createAndGetSaved(null).getTargetRent()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("목표 임대료를 넣고 등록하면 그 금액으로 저장한다")
    void savesTargetRent() {
        assertThat(createAndGetSaved(new BigDecimal("2000000")).getTargetRent()).isEqualByComparingTo("2000000");
    }

    @Test
    @DisplayName("호실을 수정하면 목표 임대료가 새 금액으로 바뀐다")
    void updatesTargetRent() {
        ReflectionTestUtils.setField(building, "id", 1L);
        Unit unit = unit(10L, "101");
        when(unitRepository.findById(10L)).thenReturn(Optional.of(unit));

        unitService.updateUnit(10L, new UnitSaveRequest("101", 1, new BigDecimal("66.00"), new BigDecimal("2500000")));

        assertThat(unit.getTargetRent()).isEqualByComparingTo("2500000");
    }

    @Test
    @DisplayName("진행 중이거나 시작 전인 계약이 있으면 사용을 중지할 수 없다")
    void rejectsDeactivationWithOpenContract() {
        Unit unit = unit(10L, "101");
        when(unitRepository.findById(10L)).thenReturn(Optional.of(unit));
        when(contractPeriodService.hasOpenContract(List.of(10L))).thenReturn(true);

        assertErrorCode(() -> unitService.changeUnitActive(10L, false), ErrorCode.UNIT_HAS_CONTRACT);
        assertThat(unit.isActive()).isTrue();
    }

    @Test
    @DisplayName("계약이 없으면 사용을 중지한다")
    void deactivatesWithoutContract() {
        Unit unit = unit(10L, "101");
        when(unitRepository.findById(10L)).thenReturn(Optional.of(unit));

        assertThat(unitService.changeUnitActive(10L, false).isActive()).isFalse();
        assertThat(unit.isActive()).isFalse();
    }

    @Test
    @DisplayName("공실 조건으로 찾으면 승인 대기 호실은 나오고 임대 중이거나 사용 중지한 호실은 나오지 않는다")
    void filtersVacantUnits() {
        Unit leased = unit(10L, "101");
        Unit vacant = unit(11L, "102");
        Unit pending = unit(12L, "103");
        Unit inactive = unit(13L, "104");
        inactive.changeActive(false);
        List<Unit> units = List.of(leased, vacant, pending, inactive);
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(units);
        when(contractPeriodService.findBaseDate(null)).thenReturn(TODAY);
        when(contractPeriodService.findUnitLeases(units, TODAY))
                .thenReturn(Map.of(10L, LEASED, 11L, VACANT, 12L, PENDING, 13L, VACANT));

        assertThat(unitService.getUnits(1L, null, UnitStatus.VACANT, null, null))
                .extracting(UnitResponse::unitNo).containsExactly("102", "103");
        assertThat(unitService.getUnits(1L, null, UnitStatus.PENDING_APPROVAL, null, null))
                .extracting(UnitResponse::unitNo).containsExactly("103");
    }

    @Test
    @DisplayName("사용 중지한 호실은 임대 상태와 공실 일수를 비운다")
    void leavesInactiveUnitWithoutLeaseStatus() {
        Unit inactive = unit(12L, "103");
        inactive.changeActive(false);
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(List.of(inactive));
        when(contractPeriodService.findBaseDate(null)).thenReturn(TODAY);
        when(contractPeriodService.findUnitLeases(List.of(inactive), TODAY)).thenReturn(Map.of(12L, VACANT));

        assertThat(unitService.getUnits(1L, null, null, null, null)).singleElement().satisfies(unit -> {
            assertThat(unit.leaseStatus()).isNull();
            assertThat(unit.vacantDays()).isNull();
        });
    }

    @Test
    @DisplayName("누적 공실 손실은 호실마다 자기 목표 임대료와 공실 시작일로 계산하고 임대 중이거나 사용 중지한 호실은 비운다")
    void calculatesVacancyLossForEachUnit() {
        LocalDate vacantSince = LocalDate.of(2026, 11, 16);
        UnitLease longVacant = new UnitLease(UnitStatus.VACANT, null, false, vacantSince, 36L);
        Unit leased = unit(10L, "101", "1000000");
        Unit vacant = unit(11L, "102", "2000000");
        Unit older = unit(12L, "103", "3000000");
        Unit inactive = unit(13L, "104", "4000000");
        inactive.changeActive(false);
        List<Unit> units = List.of(leased, vacant, older, inactive);
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(units);
        when(contractPeriodService.findBaseDate(null)).thenReturn(TODAY);
        when(contractPeriodService.findUnitLeases(units, TODAY))
                .thenReturn(Map.of(10L, LEASED, 11L, VACANT, 12L, longVacant, 13L, VACANT));
        when(noiService.calculateCumulativeVacancyLoss(new BigDecimal("1000000"), null, TODAY)).thenReturn(null);
        when(noiService.calculateCumulativeVacancyLoss(new BigDecimal("2000000"), VACANT.vacantSince(), TODAY))
                .thenReturn(new BigDecimal("1354839"));
        when(noiService.calculateCumulativeVacancyLoss(new BigDecimal("3000000"), vacantSince, TODAY))
                .thenReturn(new BigDecimal("3532258"));
        when(noiService.calculateCumulativeVacancyLoss(new BigDecimal("4000000"), null, TODAY)).thenReturn(null);

        assertThat(unitService.getUnits(1L, null, null, null, null))
                .extracting(UnitResponse::cumulativeVacancyLoss)
                .containsExactly(null, new BigDecimal("1354839"), new BigDecimal("3532258"), null);
    }

    @Test
    @DisplayName("호실이 없는 건물은 빈 목록을 돌려준다")
    void returnsEmptyListWhenBuildingHasNoUnits() {
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(List.of());

        assertThat(unitService.getUnits(1L, null, null, null, null)).isEmpty();
    }

    @Test
    @DisplayName("호실 상세는 기준월의 임대 상태와 진행 중인 계약을 함께 돌려주고 미수는 비운다")
    void getsUnitDetail() {
        Unit unit = unit(10L, "101");
        UnitContract contract = new UnitContract(1L, LocalDate.of(2025, 2, 1), LocalDate.of(2027, 1, 31), 5L, "가람상사");
        when(unitRepository.findById(10L)).thenReturn(Optional.of(unit));
        when(contractPeriodService.findBaseDate(YearMonth.of(2026, 11))).thenReturn(LocalDate.of(2026, 11, 30));
        when(contractPeriodService.findUnitLeases(List.of(unit), LocalDate.of(2026, 11, 30))).thenReturn(Map.of(10L, LEASED));
        when(contractPeriodService.findCurrentContract(10L, LocalDate.of(2026, 11, 30))).thenReturn(contract);

        UnitDetailResponse detail = unitService.getUnit(10L, YearMonth.of(2026, 11));

        assertThat(detail.buildingName()).isEqualTo("가람타워");
        assertThat(detail.leaseStatus()).isEqualTo(UnitStatus.LEASED);
        assertThat(detail.expiring()).isTrue();
        assertThat(detail.contract()).isEqualTo(contract);
        assertThat(detail.unpaidAmount()).isNull();
    }

    @Test
    @DisplayName("공실 목록은 임대 중인 호실을 빼고 승인 대기 호실은 표시해서 넣는다")
    void listsVacantAndPendingUnits() {
        givenVacancyCandidates(Map.of(10L, LEASED, 11L, VACANT, 12L, PENDING),
                unit(10L, "101", "3000000"), unit(11L, "102", "2000000"), unit(12L, "103", "1000000"));

        VacantUnitListResponse result = unitService.getVacantUnits(null, null, VacantUnitSort.LOSS, 0, 20);

        assertThat(result.content()).extracting(VacantUnitResponse::unitId).containsExactly(11L, 12L);
        assertThat(result.content()).extracting(VacantUnitResponse::pendingApproval).containsExactly(false, true);
        assertThat(result.content().getFirst().buildingName()).isEqualTo("가람타워");
        assertThat(result.content().getFirst().district()).isEqualTo("강남구");
    }

    @Test
    @DisplayName("공실 목록은 기회 손실이 큰 순이나 공실이 오래된 순으로 정렬한다")
    void sortsVacantUnits() {
        givenVacancyCandidates(Map.of(10L, vacantFor(5), 11L, vacantFor(90), 12L, vacantFor(30)),
                unit(10L, "101", "3000000"), unit(11L, "102", "1000000"), unit(12L, "103", "2000000"));

        assertThat(unitService.getVacantUnits(null, null, VacantUnitSort.LOSS, 0, 20).content())
                .extracting(VacantUnitResponse::unitId).containsExactly(10L, 12L, 11L);
        assertThat(unitService.getVacantUnits(null, null, VacantUnitSort.DAYS, 0, 20).content())
                .extracting(VacantUnitResponse::unitId).containsExactly(11L, 12L, 10L);
    }

    @Test
    @DisplayName("공실 목록을 페이지로 잘라도 합계는 전체 공실 기준이다")
    void sumsAllVacantUnitsRegardlessOfPage() {
        givenVacancyCandidates(Map.of(10L, VACANT, 11L, VACANT, 12L, VACANT),
                unit(10L, "101", "3000000"), unit(11L, "102", "2000000"), unit(12L, "103", "0"));

        VacantUnitListResponse result = unitService.getVacantUnits(null, null, VacantUnitSort.LOSS, 1, 2);

        assertThat(result.content()).extracting(VacantUnitResponse::unitId).containsExactly(12L);
        assertThat(result.totalElements()).isEqualTo(3);
        assertThat(result.totalPages()).isEqualTo(2);
        assertThat(result.totalMonthlyVacancyLoss()).isEqualByComparingTo("5000000");
        assertThat(result.targetMissingCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("공실이 없으면 빈 목록과 0원을 돌려준다")
    void returnsZeroWhenNoVacantUnits() {
        givenVacancyCandidates(Map.of(10L, LEASED), unit(10L, "101", "3000000"));

        VacantUnitListResponse result = unitService.getVacantUnits(null, null, VacantUnitSort.LOSS, 0, 20);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
        assertThat(result.totalPages()).isZero();
        assertThat(result.totalMonthlyVacancyLoss()).isEqualByComparingTo("0");
    }

    // 공실 후보 호실과 호실별 임대 상태를 정한다
    private void givenVacancyCandidates(Map<Long, UnitLease> leases, Unit... units) {
        when(unitRepository.findVacancyCandidates(null, null)).thenReturn(List.of(units));
        when(contractPeriodService.findUnitLeases(List.of(units))).thenReturn(leases);
    }

    private UnitLease vacantFor(long days) {
        return new UnitLease(UnitStatus.VACANT, null, false, TODAY.minusDays(days), days);
    }

    // 호실을 등록하고 Repository에 넘어간 호실을 꺼낸다
    private Unit createAndGetSaved(BigDecimal targetRent) {
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        unitService.createUnit(1L, new UnitSaveRequest("101", 1, new BigDecimal("66.00"), targetRent));

        ArgumentCaptor<Unit> saved = ArgumentCaptor.forClass(Unit.class);
        verify(unitRepository).save(saved.capture());
        return saved.getValue();
    }

    private void assertErrorCode(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private UnitSaveRequest request(String unitNo) {
        return new UnitSaveRequest(unitNo, 1, new BigDecimal("66.00"), null);
    }

    private Unit unit(Long id, String unitNo) {
        return unit(id, unitNo, "0");
    }

    private Unit unit(Long id, String unitNo, String targetRent) {
        Unit unit = new Unit(building, unitNo, 1, new BigDecimal("66.00"), new BigDecimal(targetRent));
        ReflectionTestUtils.setField(unit, "id", id);
        return unit;
    }
}
