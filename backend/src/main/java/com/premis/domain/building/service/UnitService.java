package com.premis.domain.building.service;

/*
 * 1217_김주형_호실 등록·조회·수정·사용 중지 생성
 * 1222_김주형_목표 임대료 저장 추가
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.IdResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class UnitService {

    private final UnitRepository unitRepository;
    private final BuildingRepository buildingRepository;
    private final ContractPeriodService contractPeriodService;

    public UnitService(UnitRepository unitRepository,
                       BuildingRepository buildingRepository,
                       ContractPeriodService contractPeriodService) {
        this.unitRepository = unitRepository;
        this.buildingRepository = buildingRepository;
        this.contractPeriodService = contractPeriodService;
    }

    // 조건이 null이면 그 조건은 검사하지 않는다
    public List<UnitResponse> getUnits(Long buildingId, Integer floor, UnitStatus status, Boolean active) {
        findBuilding(buildingId);
        List<Unit> units = unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(buildingId);
        Set<Long> leasedUnitIds = contractPeriodService.findLeasedUnitIds(units.stream().map(Unit::getId).toList());

        return units.stream()
                .filter(unit -> floor == null || unit.getFloor() == floor)
                .filter(unit -> active == null || unit.isActive() == active)
                .map(unit -> UnitResponse.of(unit, statusOf(unit, leasedUnitIds)))
                .filter(unit -> status == null || unit.status() == status)
                .toList();
    }

    @Transactional
    public IdResponse createUnit(Long buildingId, UnitSaveRequest request) {
        Building building = findBuilding(buildingId);
        checkFloor(request.floor());
        String unitNo = request.unitNo().trim();
        // 같은 건물에 같은 호실 번호는 등록할 수 없다
        if (unitRepository.existsByBuildingIdAndUnitNo(buildingId, unitNo)) {
            throw new BusinessException(ErrorCode.DUPLICATE_UNIT_NO);
        }
        Unit unit = new Unit(building, unitNo, request.floor(), request.area(),
                zeroIfNull(request.targetRent()));
        return new IdResponse(unitRepository.save(unit).getId());
    }

    @Transactional
    public IdResponse updateUnit(Long unitId, UnitSaveRequest request) {
        Unit unit = findUnit(unitId);
        checkFloor(request.floor());
        String unitNo = request.unitNo().trim();
        if (unitRepository.existsByBuildingIdAndUnitNoAndIdNot(unit.getBuilding().getId(), unitNo, unitId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_UNIT_NO);
        }
        unit.update(unitNo, request.floor(), request.area(), zeroIfNull(request.targetRent()));
        return new IdResponse(unitId);
    }

    @Transactional
    public ActiveResponse changeUnitActive(Long unitId, boolean active) {
        Unit unit = findUnit(unitId);
        // 지난 계약만 있으면 중지할 수 있고, 진행 중이거나 시작 전인 계약이 있으면 막는다
        if (!active && contractPeriodService.hasOpenContract(List.of(unitId))) {
            throw new BusinessException(ErrorCode.UNIT_HAS_CONTRACT);
        }
        unit.changeActive(active);
        return new ActiveResponse(unitId, active);
    }

    // 0층은 없다. 지하 1층은 -1로 입력한다
    private void checkFloor(int floor) {
        if (floor == 0) {
            throw new BusinessException(ErrorCode.INVALID_FLOOR);
        }
    }

    // 목표 임대료를 비우면 0(목표 미입력)으로 저장한다
    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private UnitStatus statusOf(Unit unit, Set<Long> leasedUnitIds) {
        if (!unit.isActive()) {
            return null;
        }
        return leasedUnitIds.contains(unit.getId()) ? UnitStatus.LEASED : UnitStatus.VACANT;
    }

    private Building findBuilding(Long buildingId) {
        return buildingRepository.findById(buildingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUILDING_NOT_FOUND));
    }

    private Unit findUnit(Long unitId) {
        return unitRepository.findById(unitId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNIT_NOT_FOUND));
    }
}
