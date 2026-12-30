package com.premis.domain.building.service;

/*
 * 1217_김주형_호실 등록·조회·수정·사용 중지 생성
 * 1222_김주형_목표 임대료 저장, 임대 상태·공실 일수, 호실 상세 추가
 * 1227_김암_호실 목록에 누적 공실 손실 추가
 * 1230_김암_공실 호실 목록 조회 추가
 */

import com.premis.domain.building.dto.*;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.dto.UnitLease;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class UnitService {

    // 사용 중지한 호실은 임대 상태를 계산하지 않는다
    private static final UnitLease NO_LEASE = new UnitLease(null, null, false, null, null);

    private final UnitRepository unitRepository;
    private final BuildingRepository buildingRepository;
    private final ContractPeriodService contractPeriodService;
    private final NoiService noiService;

    public UnitService(UnitRepository unitRepository,
                       BuildingRepository buildingRepository,
                       ContractPeriodService contractPeriodService,
                       NoiService noiService) {
        this.unitRepository = unitRepository;
        this.buildingRepository = buildingRepository;
        this.contractPeriodService = contractPeriodService;
        this.noiService = noiService;
    }

    // 조건이 null이면 그 조건은 검사하지 않는다
    public List<UnitResponse> getUnits(Long buildingId, Integer floor, UnitStatus status, Boolean active,
                                       YearMonth baseMonth) {
        findBuilding(buildingId);
        List<Unit> units = unitRepository.findByBuildingIdOrderByFloorDescUnitNoAsc(buildingId);
        LocalDate baseDate = contractPeriodService.findBaseDate(baseMonth);
        Map<Long, UnitLease> leases = contractPeriodService.findUnitLeases(units, baseDate);
        return units.stream()
                .filter(unit -> floor == null || unit.getFloor() == floor)
                .filter(unit -> active == null || unit.isActive() == active)
                .map(unit -> {
                    var lease = leaseOf(unit, leases);
                    // 임대 중이거나 사용 중지한 호실은 공실 시작일이 없어 누적 공실 손실이 null이다
                    var loss = noiService.calculateCumulativeVacancyLoss(
                            unit.getTargetRent(), lease.vacantSince(), baseDate
                    );
                    return UnitResponse.of(unit, lease, loss);
                })
                .filter(unit -> status == null || matchesStatus(unit.leaseStatus(), status))
                .toList();
    }

    public UnitDetailResponse getUnit(Long unitId, YearMonth baseMonth) {
        Unit unit = findUnit(unitId);
        LocalDate baseDate = contractPeriodService.findBaseDate(baseMonth);
        UnitLease lease = leaseOf(unit, contractPeriodService.findUnitLeases(List.of(unit), baseDate));
        return UnitDetailResponse.of(unit, lease, contractPeriodService.findCurrentContract(unitId, baseDate));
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

    // 오늘 기준으로 비어있는 호실을 월 기회 손실과 함께 보여준다. 승인 대기 호실도 공실이다.
    public VacantUnitListResponse getVacantUnits(
            String district,
            Long buildingId,
            VacantUnitSort sort,
            int page,
            int size
    ) {
        var vacancyCandidates = unitRepository.findVacancyCandidates(district, buildingId);
        var unitLeases = contractPeriodService.findUnitLeases(vacancyCandidates);

        Comparator<VacantUnitResponse> comparator = sort == VacantUnitSort.DAYS
                ? Comparator.comparing(VacantUnitResponse::vacantDays).reversed()
                : Comparator.comparing(VacantUnitResponse::monthlyVacancyLoss).reversed();

        var rows = vacancyCandidates.stream()
                .filter(unit -> {
                    var leases = unitLeases.get(unit.getId());
                    return leases.leaseStatus() != UnitStatus.LEASED;
                })
                .map(unit -> VacantUnitResponse.of(unit, unitLeases.get(unit.getId())))
                .sorted(comparator)
                .toList();

        var lossTotal = rows.stream()
                .map(VacantUnitResponse::monthlyVacancyLoss)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var targetMissInput = (int) rows.stream()
                .filter(row ->
                        row.targetRent().signum() == 0)
                .count();
        var content = rows.stream()
                .skip((long) page * size)
                .limit(size)
                .toList();
        var totalPages = (rows.size() + size - 1) / size;
        return new VacantUnitListResponse(content, page, size, rows.size(), totalPages, lossTotal, targetMissInput);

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

    // 공실로 찾으면 승인 대기 호실도 함께 보여준다 (공실 수를 셀 때와 같은 기준)
    private boolean matchesStatus(UnitStatus leaseStatus, UnitStatus status) {
        if (status == UnitStatus.VACANT && leaseStatus == UnitStatus.PENDING_APPROVAL) {
            return true;
        }
        return leaseStatus == status;
    }

    private UnitLease leaseOf(Unit unit, Map<Long, UnitLease> leases) {
        return unit.isActive() ? leases.get(unit.getId()) : NO_LEASE;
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
