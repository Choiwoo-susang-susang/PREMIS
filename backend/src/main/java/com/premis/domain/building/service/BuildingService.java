package com.premis.domain.building.service;

/*
 * 1217_김주형_건물 등록·조회·수정·사용 중지, 소유주 목록 생성
 * 1222_김주형_건물 등록 때 호실 자동 생성, 스태킹 플랜, 즐겨찾기·만기 예정 수 추가
 * 1228_김주형_건물 상세에 마스터리스 요약 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.BuildingCreateRequest;
import com.premis.domain.building.dto.BuildingCreateResponse;
import com.premis.domain.building.dto.BuildingDetailResponse;
import com.premis.domain.building.dto.BuildingListResponse;
import com.premis.domain.building.dto.BuildingResponse;
import com.premis.domain.building.dto.BuildingSaveRequest;
import com.premis.domain.building.dto.CurrentMasterLease;
import com.premis.domain.building.dto.DistrictSummary;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.building.dto.OwnerResponse;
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
import com.premis.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class BuildingService {

    private static final String NO_DISTRICT = "미지정";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final BuildingRepository buildingRepository;
    private final OwnerRepository ownerRepository;
    private final UnitRepository unitRepository;
    private final ContractPeriodService contractPeriodService;
    private final FavoriteBuildingService favoriteBuildingService;
    private final MasterLeaseRepository masterLeaseRepository;

    public BuildingService(BuildingRepository buildingRepository,
                           OwnerRepository ownerRepository,
                           UnitRepository unitRepository,
                           ContractPeriodService contractPeriodService,
                           FavoriteBuildingService favoriteBuildingService,
                           MasterLeaseRepository masterLeaseRepository) {
        this.buildingRepository = buildingRepository;
        this.ownerRepository = ownerRepository;
        this.unitRepository = unitRepository;
        this.contractPeriodService = contractPeriodService;
        this.favoriteBuildingService = favoriteBuildingService;
        this.masterLeaseRepository = masterLeaseRepository;
    }

    public BuildingListResponse getBuildings(String keyword, String district, boolean favoriteOnly, Boolean active,
                                             int page, int size, String keycloakSub) {
        // 구별 요약에 전체 건물이 필요해서 모두 조회한 뒤 요청한 페이지만 잘라 보낸다
        List<Building> buildings = buildingRepository.search(
                keyword == null ? "" : keyword.trim(), blankToNull(district), active);
        if (favoriteOnly) {
            buildings = onlyFavorites(buildings, keycloakSub);
        }
        List<BuildingResponse> rows = countUnits(buildings);

        List<BuildingResponse> content = rows.stream().skip((long) page * size).limit(size).toList();
        int totalPages = (rows.size() + size - 1) / size;
        return new BuildingListResponse(content, page, size, rows.size(), totalPages, summarize(rows));
    }

    public List<BuildingResponse> getFavoriteBuildings(String keycloakSub) {
        return countUnits(onlyFavorites(buildingRepository.search("", null, null), keycloakSub));
    }

    public BuildingDetailResponse getBuilding(Long buildingId) {
        Building building = findBuilding(buildingId);
        List<Unit> units = unitRepository.findByBuildingIdInAndActiveTrue(List.of(buildingId));
        Map<Long, UnitLease> leases = contractPeriodService.findUnitLeases(units);

        Integer floorMin = units.stream().map(Unit::getFloor).min(Comparator.naturalOrder()).orElse(null);
        Integer floorMax = units.stream().map(Unit::getFloor).max(Comparator.naturalOrder()).orElse(null);
        BigDecimal totalArea = units.stream().map(Unit::getArea).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<MasterLease> masterLeases = masterLeaseRepository.findByBuilding(buildingId, null);

        return new BuildingDetailResponse(building.getId(), building.getOwner().getId(),
                building.getOwner().getName(), building.getName(), building.getAddress(), building.getDistrict(),
                building.isActive(), floorMin, floorMax, totalArea, units.size(), countVacant(leases.values()),
                findCurrentLease(masterLeases), findPendingStatus(masterLeases));
    }

    public StackingResponse getStacking(Long buildingId, YearMonth baseMonth) {
        Building building = findBuilding(buildingId);
        List<Unit> units = unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(buildingId).stream()
                .filter(Unit::isActive)
                .toList();
        LocalDate baseDate = contractPeriodService.findBaseDate(baseMonth);
        Map<Long, UnitLease> leases = contractPeriodService.findUnitLeases(units, baseDate);

        // 높은 층부터 정렬된 순서를 지키려고 LinkedHashMap에 층별로 모은다
        Map<Integer, List<StackingUnit>> unitsByFloor = new LinkedHashMap<>();
        for (Unit unit : units) {
            unitsByFloor.computeIfAbsent(unit.getFloor(), floor -> new ArrayList<>())
                    .add(StackingUnit.of(unit, leases.get(unit.getId())));
        }
        List<StackingFloor> floors = unitsByFloor.entrySet().stream()
                .map(entry -> new StackingFloor(entry.getKey(), entry.getValue()))
                .toList();

        return new StackingResponse(building.getId(), building.getName(), units.size(),
                countVacant(leases.values()), floors);
    }

    @Transactional
    public BuildingCreateResponse createBuilding(BuildingCreateRequest request) {
        checkUnitInput(request);
        Owner owner = findOwner(request.ownerId());
        Building building = new Building(owner, request.name().trim(), request.address().trim(),
                blankToNull(request.district()));
        buildingRepository.save(building);

        List<Unit> units = createUnits(building, request);
        unitRepository.saveAll(units);
        return new BuildingCreateResponse(building.getId(), units.size());
    }

    @Transactional
    public IdResponse updateBuilding(Long buildingId, BuildingSaveRequest request) {
        Building building = findBuilding(buildingId);
        building.update(findOwner(request.ownerId()), request.name().trim(), request.address().trim(),
                blankToNull(request.district()));
        return new IdResponse(buildingId);
    }

    @Transactional
    public ActiveResponse changeBuildingActive(Long buildingId, boolean active) {
        Building building = findBuilding(buildingId);
        // 진행 중이거나 시작 전인 계약이 있는 호실이 하나라도 있으면 건물을 중지할 수 없다
        if (!active) {
            List<Unit> units = unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(buildingId);
            if (contractPeriodService.hasOpenContract(unitIds(units))) {
                throw new BusinessException(ErrorCode.UNIT_HAS_CONTRACT);
            }
        }
        building.changeActive(active);
        return new ActiveResponse(buildingId, active);
    }

    public List<OwnerResponse> getOwners(Boolean active) {
        return ownerRepository.search(active).stream().map(OwnerResponse::from).toList();
    }

    // 승인됐고 오늘이 계약 기간 안에 있는 마스터리스. 없으면 null
    private CurrentMasterLease findCurrentLease(List<MasterLease> masterLeases) {
        LocalDate today = LocalDate.now(SEOUL);
        return masterLeases.stream()
                .filter(lease -> lease.isEffectiveOn(today))
                .findFirst()
                .map(CurrentMasterLease::from)
                .orElse(null);
    }

    // 승인 대기가 있으면 PENDING, 없으면 가장 최근에 올린 것이 반려됐을 때만 REJECTED
    private ApprovalStatus findPendingStatus(List<MasterLease> masterLeases) {
        List<ApprovalStatus> statuses = masterLeases.stream().map(MasterLease::getApprovalStatus).toList();
        if (statuses.contains(ApprovalStatus.PENDING)) {
            return ApprovalStatus.PENDING;
        }
        boolean latestRejected = !statuses.isEmpty() && statuses.getFirst() == ApprovalStatus.REJECTED;
        return latestRejected ? ApprovalStatus.REJECTED : null;
    }

    // 층수, 층당 호실 수, 호실 면적은 셋 다 있거나 셋 다 비어 있어야 한다
    private void checkUnitInput(BuildingCreateRequest request) {
        boolean allEmpty = request.floors() == null && request.unitsPerFloor() == null && request.unitArea() == null;
        boolean allFilled = request.floors() != null && request.unitsPerFloor() != null && request.unitArea() != null;
        if (!allEmpty && !allFilled) {
            throw new BusinessException(ErrorCode.INCOMPLETE_UNIT_INPUT);
        }
    }

    // 1층부터 층마다 호실을 만든다. 호실 번호는 층 + 두 자리 순번 (302, 1001)
    private List<Unit> createUnits(Building building, BuildingCreateRequest request) {
        List<Unit> units = new ArrayList<>();
        if (request.floors() == null) {
            return units;
        }
        BigDecimal targetRent = request.defaultTargetRent() == null ? BigDecimal.ZERO : request.defaultTargetRent();
        for (int floor = 1; floor <= request.floors(); floor++) {
            for (int number = 1; number <= request.unitsPerFloor(); number++) {
                String unitNo = String.format("%d%02d", floor, number);
                units.add(new Unit(building, unitNo, floor, request.unitArea(), targetRent));
            }
        }
        return units;
    }

    private List<Building> onlyFavorites(List<Building> buildings, String keycloakSub) {
        Set<Long> favoriteIds = favoriteBuildingService.findBuildingIds(keycloakSub);
        return buildings.stream().filter(building -> favoriteIds.contains(building.getId())).toList();
    }

    // 건물마다 사용 중인 호실 수, 공실 수, 만기 예정 수를 센다
    private List<BuildingResponse> countUnits(List<Building> buildings) {
        List<Long> buildingIds = buildings.stream().map(Building::getId).toList();
        List<Unit> units = unitRepository.findByBuildingIdInAndActiveTrue(buildingIds);
        Map<Long, UnitLease> leases = contractPeriodService.findUnitLeases(units);

        Map<Long, List<Unit>> unitsByBuilding = units.stream()
                .collect(Collectors.groupingBy(unit -> unit.getBuilding().getId()));

        return buildings.stream().map(building -> {
            List<Unit> buildingUnits = unitsByBuilding.getOrDefault(building.getId(), List.of());
            List<UnitLease> buildingLeases = buildingUnits.stream().map(unit -> leases.get(unit.getId())).toList();
            int expiringCount = (int) buildingLeases.stream().filter(UnitLease::expiring).count();
            return BuildingResponse.of(building, buildingUnits.size(), countVacant(buildingLeases), expiringCount);
        }).toList();
    }

    private List<DistrictSummary> summarize(List<BuildingResponse> rows) {
        Map<String, List<BuildingResponse>> rowsByDistrict = rows.stream()
                .collect(Collectors.groupingBy(row -> row.district() == null ? NO_DISTRICT : row.district()));
        return rowsByDistrict.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new DistrictSummary(entry.getKey(), entry.getValue().size(),
                        entry.getValue().stream().mapToInt(BuildingResponse::unitCount).sum(),
                        entry.getValue().stream().mapToInt(BuildingResponse::vacantCount).sum()))
                .toList();
    }

    // 승인 대기 호실도 공실로 센다
    private int countVacant(Collection<UnitLease> leases) {
        return (int) leases.stream().filter(lease -> lease.leaseStatus() != UnitStatus.LEASED).count();
    }

    private List<Long> unitIds(List<Unit> units) {
        return units.stream().map(Unit::getId).toList();
    }

    private Building findBuilding(Long buildingId) {
        return buildingRepository.findById(buildingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUILDING_NOT_FOUND));
    }

    private Owner findOwner(Long ownerId) {
        return ownerRepository.findById(ownerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OWNER_NOT_FOUND));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
