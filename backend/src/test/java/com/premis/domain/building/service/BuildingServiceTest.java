package com.premis.domain.building.service;

/*
 * 1217_김주형_건물 공실 수·구별 요약·사용 중지 규칙 테스트 생성
 */

import com.premis.domain.building.dto.BuildingListResponse;
import com.premis.domain.building.dto.BuildingSaveRequest;
import com.premis.domain.building.dto.DistrictSummary;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.OwnerRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.global.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BuildingServiceTest {

    @Mock
    private BuildingRepository buildingRepository;
    @Mock
    private OwnerRepository ownerRepository;
    @Mock
    private UnitRepository unitRepository;
    @Mock
    private ContractPeriodService contractPeriodService;
    @InjectMocks
    private BuildingService buildingService;

    @Test
    @DisplayName("구별 요약은 현재 페이지가 아니라 검색된 전체 건물로 계산한다")
    void summarizesAllMatchedBuildings() {
        Building first = building(1L, "강남구");
        Building second = building(2L, "강남구");
        Building third = building(3L, null);
        when(buildingRepository.search("", null, null)).thenReturn(List.of(first, second, third));
        when(unitRepository.findByBuildingIdInAndActiveTrue(List.of(1L, 2L, 3L)))
                .thenReturn(List.of(unit(10L, first), unit(11L, first), unit(12L, second)));
        when(contractPeriodService.findLeasedUnitIds(List.of(10L, 11L, 12L))).thenReturn(Set.of(10L));

        BuildingListResponse response = buildingService.getBuildings(null, " ", null, 1, 2);

        assertThat(response.content()).extracting("id").containsExactly(3L);
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.summary()).containsExactly(
                new DistrictSummary("강남구", 2, 3, 2),
                new DistrictSummary("미지정", 1, 0, 0));
    }

    @Test
    @DisplayName("계약이 있는 호실이 있으면 건물 사용을 중지할 수 없다")
    void rejectsDeactivationWithOpenContract() {
        Building building = building(1L, "강남구");
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L)).thenReturn(List.of(unit(10L, building)));
        when(contractPeriodService.hasOpenContract(List.of(10L))).thenReturn(true);

        assertThatThrownBy(() -> buildingService.changeBuildingActive(1L, false))
                .isInstanceOf(BusinessException.class);
        assertThat(building.isActive()).isTrue();
    }

    @Test
    @DisplayName("없는 소유주로는 건물을 등록할 수 없다")
    void rejectsUnknownOwner() {
        when(ownerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> buildingService.createBuilding(new BuildingSaveRequest("가람타워", "서울", null, 99L)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("소유주를 찾을 수 없습니다.");
    }

    private Building building(Long id, String district) {
        Building building = new Building(null, "건물" + id, "서울", district);
        ReflectionTestUtils.setField(building, "id", id);
        return building;
    }

    private Unit unit(Long id, Building building) {
        Unit unit = new Unit(building, "호실" + id, 1, new BigDecimal("66.00"), BigDecimal.ZERO);
        ReflectionTestUtils.setField(unit, "id", id);
        return unit;
    }
}
