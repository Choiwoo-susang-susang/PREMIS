package com.premis.domain.building.service;

/*
 * 1217_김주형_건물 등록·조회·수정·사용 중지, 소유주 목록 생성
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.BuildingDetailResponse;
import com.premis.domain.building.dto.BuildingListResponse;
import com.premis.domain.building.dto.BuildingResponse;
import com.premis.domain.building.dto.BuildingSaveRequest;
import com.premis.domain.building.dto.DistrictSummary;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.building.dto.OwnerResponse;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Owner;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.OwnerRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class BuildingService {

    private static final String NO_DISTRICT = "미지정";

    private final BuildingRepository buildingRepository;
    private final OwnerRepository ownerRepository;
    private final UnitRepository unitRepository;
    private final ContractPeriodService contractPeriodService;

    public BuildingService(BuildingRepository buildingRepository,
                           OwnerRepository ownerRepository,
                           UnitRepository unitRepository,
                           ContractPeriodService contractPeriodService) {
        this.buildingRepository = buildingRepository;
        this.ownerRepository = ownerRepository;
        this.unitRepository = unitRepository;
        this.contractPeriodService = contractPeriodService;
    }

    public BuildingListResponse getBuildings(String keyword, String district, Boolean active, int page, int size) {
        // 구별 요약에 전체 건물이 필요해서 모두 조회한 뒤 요청한 페이지만 잘라 보낸다
        List<Building> buildings = buildingRepository.search(
                keyword == null ? "" : keyword.trim(), blankToNull(district), active);
        List<BuildingResponse> rows = countUnits(buildings);

        List<BuildingResponse> content = rows.stream().skip((long) page * size).limit(size).toList();
        int totalPages = (rows.size() + size - 1) / size;
        return new BuildingListResponse(content, page, size, rows.size(), totalPages, summarize(rows));
    }

    public BuildingDetailResponse getBuilding(Long buildingId) {
        Building building = findBuilding(buildingId);
        List<Unit> units = unitRepository.findByBuildingIdInAndActiveTrue(List.of(buildingId));
        Set<Long> leasedUnitIds = contractPeriodService.findLeasedUnitIds(unitIds(units));

        Integer floorMin = units.stream().map(Unit::getFloor).min(Comparator.naturalOrder()).orElse(null);
        Integer floorMax = units.stream().map(Unit::getFloor).max(Comparator.naturalOrder()).orElse(null);
        BigDecimal totalArea = units.stream().map(Unit::getArea).reduce(BigDecimal.ZERO, BigDecimal::add);

        return new BuildingDetailResponse(building.getId(), building.getOwner().getId(),
                building.getOwner().getName(), building.getName(), building.getAddress(), building.getDistrict(),
                building.isActive(), floorMin, floorMax, totalArea, units.size(), countVacant(units, leasedUnitIds));
    }

    @Transactional
    public IdResponse createBuilding(BuildingSaveRequest request) {
        Owner owner = findOwner(request.ownerId());
        Building building = new Building(owner, request.name().trim(), request.address().trim(),
                blankToNull(request.district()));
        return new IdResponse(buildingRepository.save(building).getId());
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

    // 건물마다 사용 중인 호실 수와 공실 수를 센다
    private List<BuildingResponse> countUnits(List<Building> buildings) {
        List<Long> buildingIds = buildings.stream().map(Building::getId).toList();
        List<Unit> units = unitRepository.findByBuildingIdInAndActiveTrue(buildingIds);
        Set<Long> leasedUnitIds = contractPeriodService.findLeasedUnitIds(unitIds(units));

        Map<Long, List<Unit>> unitsByBuilding = units.stream()
                .collect(Collectors.groupingBy(unit -> unit.getBuilding().getId()));

        return buildings.stream().map(building -> {
            List<Unit> buildingUnits = unitsByBuilding.getOrDefault(building.getId(), List.of());
            return BuildingResponse.of(building, buildingUnits.size(), countVacant(buildingUnits, leasedUnitIds));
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

    private int countVacant(List<Unit> units, Set<Long> leasedUnitIds) {
        return (int) units.stream().filter(unit -> !leasedUnitIds.contains(unit.getId())).count();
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
