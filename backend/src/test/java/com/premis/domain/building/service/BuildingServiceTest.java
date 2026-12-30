package com.premis.domain.building.service;

/*
 * 1217_김주형_건물 공실 수·구별 요약·사용 중지 규칙 테스트 생성
 * 1222_김주형_호실 자동 생성, 스태킹 플랜, 즐겨찾기·만기 예정 수 테스트 추가
 * 1228_김주형_건물 상세의 마스터리스 요약 테스트 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.dto.BuildingCreateRequest;
import com.premis.domain.building.dto.BuildingCreateResponse;
import com.premis.domain.building.dto.BuildingDetailResponse;
import com.premis.domain.building.dto.BuildingListResponse;
import com.premis.domain.building.dto.BuildingResponse;
import com.premis.domain.building.dto.CurrentMasterLease;
import com.premis.domain.building.dto.DistrictSummary;
import com.premis.domain.building.dto.StackingFloor;
import com.premis.domain.building.dto.StackingResponse;
import com.premis.domain.building.dto.StackingUnit;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Owner;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.OwnerRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.dto.UnitLease;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.global.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BuildingServiceTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    private static final UnitLease LEASED =
            new UnitLease(UnitStatus.LEASED, LocalDate.of(2027, 1, 31), true, null, null);
    private static final UnitLease PENDING =
            new UnitLease(UnitStatus.PENDING_APPROVAL, null, false, LocalDate.of(2026, 12, 1), 21L);
    private static final UnitLease VACANT =
            new UnitLease(UnitStatus.VACANT, null, false, LocalDate.of(2026, 12, 1), 21L);

    @Mock
    private BuildingRepository buildingRepository;
    @Mock
    private OwnerRepository ownerRepository;
    @Mock
    private UnitRepository unitRepository;
    @Mock
    private ContractPeriodService contractPeriodService;
    @Mock
    private FavoriteBuildingService favoriteBuildingService;
    @Mock
    private MasterLeaseRepository masterLeaseRepository;
    @Captor
    private ArgumentCaptor<List<Unit>> savedUnits;
    @InjectMocks
    private BuildingService buildingService;

    @Test
    @DisplayName("구별 요약은 현재 페이지가 아니라 검색된 전체 건물로 계산한다")
    void summarizesAllMatchedBuildings() {
        Building first = building(1L, "강남구");
        Building second = building(2L, "강남구");
        Building third = building(3L, null);
        when(buildingRepository.search("", null, null)).thenReturn(List.of(first, second, third));
        List<Unit> units = List.of(unit(10L, first), unit(11L, first), unit(12L, second));
        when(unitRepository.findByBuildingIdInAndActiveTrue(List.of(1L, 2L, 3L))).thenReturn(units);
        when(contractPeriodService.findUnitLeases(units))
                .thenReturn(Map.of(10L, LEASED, 11L, PENDING, 12L, VACANT));

        BuildingListResponse response = buildingService.getBuildings(null, " ", false, null, 1, 2, "sub-5");

        assertThat(response.content()).extracting("id").containsExactly(3L);
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.summary()).containsExactly(
                new DistrictSummary("강남구", 2, 3, 2),
                new DistrictSummary("미지정", 1, 0, 0));
    }

    @Test
    @DisplayName("즐겨찾기만 보면 내 즐겨찾기 건물만 나오고 공실 수와 만기 예정 수를 센다")
    void getsOnlyFavoriteBuildings() {
        Building first = building(1L, "강남구");
        Building second = building(2L, "강남구");
        List<Unit> units = List.of(unit(10L, second), unit(11L, second), unit(12L, second));
        when(buildingRepository.search("", null, null)).thenReturn(List.of(first, second));
        when(favoriteBuildingService.findBuildingIds("sub-5")).thenReturn(Set.of(2L));
        when(unitRepository.findByBuildingIdInAndActiveTrue(List.of(2L))).thenReturn(units);
        when(contractPeriodService.findUnitLeases(units))
                .thenReturn(Map.of(10L, LEASED, 11L, PENDING, 12L, VACANT));
        BuildingResponse expected = new BuildingResponse(2L, "건물2", "서울", "강남구", true, 3, 2, 1);

        assertThat(buildingService.getBuildings(null, null, true, null, 0, 20, "sub-5").content())
                .containsExactly(expected);
        assertThat(buildingService.getFavoriteBuildings("sub-5")).containsExactly(expected);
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

        assertThatThrownBy(() -> buildingService.createBuilding(request(99L, null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("소유주를 찾을 수 없습니다.");
    }

    @Test
    @DisplayName("층마다 층당 호실 수만큼 호실을 만들고 기본 목표 임대료를 넣는다")
    void createsUnitsWithBuilding() {
        List<Unit> units = createAndGetUnits(request(1L, 10, 2, new BigDecimal("66.00"), new BigDecimal("2000000")));

        assertThat(units).hasSize(20);
        assertThat(units).extracting(Unit::getUnitNo).startsWith("101", "102", "201").endsWith("1001", "1002");
        assertThat(units).extracting(Unit::getFloor).startsWith(1, 1, 2).endsWith(10, 10);
        assertThat(units).allSatisfy(unit -> {
            assertThat(unit.getArea()).isEqualByComparingTo("66.00");
            assertThat(unit.getTargetRent()).isEqualByComparingTo("2000000");
        });
    }

    @Test
    @DisplayName("기본 목표 임대료를 비우면 0으로 만든다")
    void createsUnitsWithZeroTargetRent() {
        List<Unit> units = createAndGetUnits(request(1L, 1, 1, new BigDecimal("66.00"), null));

        assertThat(units).singleElement()
                .satisfies(unit -> assertThat(unit.getTargetRent()).isEqualByComparingTo("0"));
    }

    @Test
    @DisplayName("호실 생성 값을 모두 비우면 건물만 등록한다")
    void createsBuildingOnly() {
        assertThat(createAndGetUnits(request(1L, null, null, null, null))).isEmpty();
    }

    @Test
    @DisplayName("호실 생성 값을 일부만 보내면 아무것도 저장하지 않고 막는다")
    void rejectsIncompleteUnitInput() {
        BigDecimal area = new BigDecimal("66.00");
        List<BuildingCreateRequest> requests = List.of(request(1L, 3, null, null, null),
                request(1L, 3, 4, null, null), request(1L, null, 4, area, null), request(1L, 3, null, area, null));

        assertThat(requests).allSatisfy(request ->
                assertThatThrownBy(() -> buildingService.createBuilding(request))
                        .isInstanceOf(BusinessException.class)
                        .hasMessage("층수, 층당 호실 수, 호실 면적은 함께 입력해 주세요."));
        verifyNoInteractions(buildingRepository, unitRepository);
    }

    @Test
    @DisplayName("스태킹 플랜은 높은 층부터 묶고 승인 대기도 공실로 세며 사용 중지한 호실은 뺀다")
    void buildsStackingPlan() {
        Building building = building(1L, "강남구");
        Unit leased = unit(10L, building, 2);
        Unit pending = unit(11L, building, 1);
        Unit vacant = unit(12L, building, 1);
        Unit inactive = unit(13L, building, 1);
        inactive.changeActive(false);
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(1L))
                .thenReturn(List.of(leased, pending, vacant, inactive));
        when(contractPeriodService.findBaseDate(null)).thenReturn(LocalDate.of(2026, 12, 21));
        when(contractPeriodService.findUnitLeases(List.of(leased, pending, vacant), LocalDate.of(2026, 12, 21)))
                .thenReturn(Map.of(10L, LEASED, 11L, PENDING, 12L, VACANT));

        StackingResponse response = buildingService.getStacking(1L, null);

        assertThat(response.unitCount()).isEqualTo(3);
        assertThat(response.vacantCount()).isEqualTo(2);
        assertThat(response.floors()).extracting(StackingFloor::floor).containsExactly(2, 1);
        assertThat(response.floors().getFirst().units()).singleElement()
                .satisfies(unit -> assertThat(unit.expiring()).isTrue());
        assertThat(response.floors().getLast().units()).extracting(StackingUnit::leaseStatus)
                .containsExactly(UnitStatus.PENDING_APPROVAL, UnitStatus.VACANT);
    }

    @Test
    @DisplayName("건물 상세는 오늘 유효한 마스터리스를 담고, 시작 전이거나 끝난 것은 담지 않는다")
    void returnsCurrentMasterLease() {
        MasterLease next = lease(3L, TODAY.plusDays(1), TODAY.plusYears(1), ApprovalStatus.APPROVED);
        MasterLease current = lease(2L, TODAY.minusYears(1), TODAY, ApprovalStatus.APPROVED);
        MasterLease ended = lease(1L, TODAY.minusYears(2), TODAY.minusYears(1).minusDays(1), ApprovalStatus.APPROVED);
        current.changeContractFile("master-lease/2.pdf");

        BuildingDetailResponse response = getBuildingWith(next, current, ended);

        assertThat(response.masterLease()).isEqualTo(new CurrentMasterLease(2L, TODAY.minusYears(1), TODAY,
                new BigDecimal("74000000"), new BigDecimal("740000000"), null, null, true));
        assertThat(response.masterLeasePendingStatus()).isNull();
    }

    @Test
    @DisplayName("마스터리스가 없으면 요약과 상태가 모두 비어 있다")
    void returnsNullWithoutMasterLease() {
        BuildingDetailResponse response = getBuildingWith();

        assertThat(response.masterLease()).isNull();
        assertThat(response.masterLeasePendingStatus()).isNull();
    }

    @Test
    @DisplayName("승인 대기 건은 유효한 마스터리스로 보지 않고 상태로만 알려 준다")
    void returnsPendingStatus() {
        MasterLease rejected = lease(2L, TODAY, TODAY.plusYears(1), ApprovalStatus.REJECTED);
        MasterLease pending = lease(1L, TODAY, TODAY.plusYears(1), ApprovalStatus.PENDING);

        BuildingDetailResponse response = getBuildingWith(rejected, pending);

        assertThat(response.masterLease()).isNull();
        assertThat(response.masterLeasePendingStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    @Test
    @DisplayName("가장 최근 것이 반려됐을 때만 반려로 알려 준다")
    void returnsRejectedOnlyWhenLatest() {
        MasterLease approved = lease(1L, TODAY, TODAY.plusYears(1), ApprovalStatus.APPROVED);
        MasterLease rejected = lease(2L, TODAY, TODAY.plusYears(1), ApprovalStatus.REJECTED);

        assertThat(getBuildingWith(rejected, approved).masterLeasePendingStatus()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(getBuildingWith(approved, rejected).masterLeasePendingStatus()).isNull();
    }

    // 최근에 올린 순서로 넘긴 마스터리스를 가진 건물의 상세를 찾는다
    private BuildingDetailResponse getBuildingWith(MasterLease... masterLeases) {
        Building building = new Building(mock(Owner.class), "가람타워", "서울", "강남구");
        when(buildingRepository.findById(1L)).thenReturn(Optional.of(building));
        when(masterLeaseRepository.findByBuilding(1L, null)).thenReturn(List.of(masterLeases));
        return buildingService.getBuilding(1L);
    }

    private MasterLease lease(Long id, LocalDate start, LocalDate end, ApprovalStatus status) {
        MasterLease lease = new MasterLease(building(1L, "강남구"), start, end,
                new BigDecimal("74000000"), new BigDecimal("740000000"), null, null, 5L);
        ReflectionTestUtils.setField(lease, "id", id);
        lease.changeApprovalStatus(status);
        return lease;
    }

    // 건물을 등록하고 Repository에 넘어간 호실 목록을 꺼낸다
    private List<Unit> createAndGetUnits(BuildingCreateRequest request) {
        when(ownerRepository.findById(1L)).thenReturn(Optional.of(mock(Owner.class)));

        BuildingCreateResponse response = buildingService.createBuilding(request);

        verify(unitRepository).saveAll(savedUnits.capture());
        assertThat(response.unitCount()).isEqualTo(savedUnits.getValue().size());
        return savedUnits.getValue();
    }

    private BuildingCreateRequest request(Long ownerId, Integer floors, Integer unitsPerFloor,
                                          BigDecimal unitArea, BigDecimal defaultTargetRent) {
        return new BuildingCreateRequest("가람타워", "서울", null, ownerId,
                floors, unitsPerFloor, unitArea, defaultTargetRent);
    }

    private Building building(Long id, String district) {
        Building building = new Building(null, "건물" + id, "서울", district);
        ReflectionTestUtils.setField(building, "id", id);
        return building;
    }

    private Unit unit(Long id, Building building) {
        return unit(id, building, 1);
    }

    private Unit unit(Long id, Building building, int floor) {
        Unit unit = new Unit(building, "호실" + id, floor, new BigDecimal("66.00"), BigDecimal.ZERO);
        ReflectionTestUtils.setField(unit, "id", id);
        return unit;
    }
}
