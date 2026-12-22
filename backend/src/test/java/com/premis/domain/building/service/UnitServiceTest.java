package com.premis.domain.building.service;

/*
 * 1217_김주형_호실 등록·수정·사용 중지 규칙 테스트 생성
 * 1222_김주형_목표 임대료 저장 테스트 추가
 */

import com.premis.domain.building.dto.UnitResponse;
import com.premis.domain.building.dto.UnitSaveRequest;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.service.ContractPeriodService;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
    @InjectMocks
    private UnitService unitService;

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
    @DisplayName("공실 조건으로 찾으면 임대 중이거나 사용 중지한 호실은 나오지 않는다")
    void filtersVacantUnits() {
        Unit leased = unit(10L, "101");
        Unit vacant = unit(11L, "102");
        Unit inactive = unit(12L, "103");
        inactive.changeActive(false);
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(List.of(leased, vacant, inactive));
        when(contractPeriodService.findLeasedUnitIds(List.of(10L, 11L, 12L))).thenReturn(Set.of(10L));

        assertThat(unitService.getUnits(1L, null, UnitStatus.VACANT, null))
                .extracting(UnitResponse::unitNo).containsExactly("102");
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
        Unit unit = new Unit(building, unitNo, 1, new BigDecimal("66.00"), BigDecimal.ZERO);
        ReflectionTestUtils.setField(unit, "id", id);
        return unit;
    }
}
