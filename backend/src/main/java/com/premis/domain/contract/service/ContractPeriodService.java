package com.premis.domain.contract.service;

/*
 * 1217_김주형_호실의 임대 여부 확인 생성
 * 1222_김주형_임대 상태·공실 일수·만기 예정 계산, 진행 중인 계약 조회, 기준월 추가
 * 1222_김주형_임차인의 계약 목록, 끝나지 않은 계약 확인 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.contract.dto.TenantContract;
import com.premis.domain.contract.dto.UnitContract;
import com.premis.domain.contract.dto.UnitLease;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.tenant.entity.Tenant;
import com.premis.domain.tenant.repository.TenantRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// 건물·임차인 쪽에서 계약 Repository를 직접 쓰지 않도록 필요한 조회만 제공한다
@Service
@Transactional(readOnly = true)
public class ContractPeriodService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ContractTermRepository contractTermRepository;
    private final ContractRepository contractRepository;
    private final TenantRepository tenantRepository;

    public ContractPeriodService(ContractTermRepository contractTermRepository,
                                 ContractRepository contractRepository,
                                 TenantRepository tenantRepository) {
        this.contractTermRepository = contractTermRepository;
        this.contractRepository = contractRepository;
        this.tenantRepository = tenantRepository;
    }

    // 종료일이 오늘이거나 오늘보다 뒤인 계약이 있으면 true (진행 중, 시작 전 모두 포함)
    public boolean hasOpenContract(Collection<Long> unitIds) {
        return !unitIds.isEmpty()
                && contractTermRepository.existsByUnitIdInAndEndDateGreaterThanEqual(unitIds, LocalDate.now(SEOUL));
    }

    // 임차인에게 승인 대기 중이거나 끝나지 않은(진행 중, 시작 전) 계약이 있으면 true
    public boolean hasOpenTenantContract(Long tenantId) {
        return contractRepository.existsByTenantIdAndApprovalStatus(tenantId, ApprovalStatus.PENDING)
                || contractTermRepository.existsOpenTenantContract(tenantId, LocalDate.now(SEOUL));
    }

    public List<TenantContract> findTenantContracts(Long tenantId) {
        return contractRepository.findTenantContracts(tenantId);
    }

    // 기준월을 비우거나 이번 달이면 오늘, 지난달이면 그 달 말일을 기준일로 쓴다
    public LocalDate findBaseDate(YearMonth baseMonth) {
        return findBaseDate(baseMonth, LocalDate.now(SEOUL));
    }

    LocalDate findBaseDate(YearMonth baseMonth, LocalDate today) {
        YearMonth thisMonth = YearMonth.from(today);
        if (baseMonth == null || baseMonth.equals(thisMonth)) {
            return today;
        }
        if (baseMonth.isAfter(thisMonth)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return baseMonth.atEndOfMonth();
    }

    // 기준일에 진행 중인 계약과 임차인. 진행 중인 계약이 없으면 null
    public UnitContract findCurrentContract(Long unitId, LocalDate baseDate) {
        Contract contract = contractRepository.findCurrentContract(unitId, baseDate).orElse(null);
        if (contract == null) {
            return null;
        }
        List<ContractTerm> terms = contractTermRepository.findByContractIdOrderByStartDateAsc(contract.getId());
        String tenantName = tenantRepository.findById(contract.getTenantId()).map(Tenant::getCompanyName).orElse(null);
        return new UnitContract(contract.getId(), terms.getFirst().getStartDate(), terms.getLast().getEndDate(),
                contract.getTenantId(), tenantName);
    }

    // 호실 번호별 임대 상태, 공실 일수, 만기 예정 여부 (오늘 기준)
    public Map<Long, UnitLease> findUnitLeases(List<Unit> units) {
        return findUnitLeases(units, LocalDate.now(SEOUL));
    }

    public Map<Long, UnitLease> findUnitLeases(List<Unit> units, LocalDate baseDate) {
        if (units.isEmpty()) {
            return Map.of();
        }
        List<Long> unitIds = units.stream().map(Unit::getId).toList();
        Map<Long, List<ContractTerm>> termsByUnit = contractTermRepository
                .findByUnitIdIn(unitIds)
                .stream()
                .collect(Collectors.groupingBy(ContractTerm::getUnitId));
        Set<Long> pendingUnitIds = contractRepository.findPendingUnitIds(unitIds);

        Map<Long, UnitLease> leases = new HashMap<>();
        for (Unit unit : units) {
            List<ContractTerm> terms = termsByUnit.getOrDefault(unit.getId(), List.of());
            LocalDate contractEndDate = findCurrentEndDate(terms, baseDate);
            if (contractEndDate != null) {
                leases.put(unit.getId(), new UnitLease(UnitStatus.LEASED, contractEndDate,
                        isInNextQuarter(contractEndDate, baseDate), null, null));
            } else {
                leases.put(unit.getId(), vacantLease(unit, terms, pendingUnitIds, baseDate));
            }
        }
        return leases;
    }

    // 기준일에 진행 중인 계약의 마지막 종료일. 진행 중인 계약이 없으면 null
    private LocalDate findCurrentEndDate(List<ContractTerm> terms, LocalDate baseDate) {
        for (ContractTerm term : terms) {
            if (!term.getStartDate().isAfter(baseDate) && !term.getEndDate().isBefore(baseDate)) {
                return terms.stream()
                        .filter(other -> other.getContractId().equals(term.getContractId()))
                        .map(ContractTerm::getEndDate)
                        .max(Comparator.naturalOrder())
                        .orElse(null);
            }
        }
        return null;
    }

    private UnitLease vacantLease(Unit unit, List<ContractTerm> terms, Set<Long> pendingUnitIds, LocalDate baseDate) {
        UnitStatus status = pendingUnitIds.contains(unit.getId()) ? UnitStatus.PENDING_APPROVAL : UnitStatus.VACANT;
        LocalDate lastEndDate = terms.stream()
                .map(ContractTerm::getEndDate)
                .filter(endDate -> endDate.isBefore(baseDate))
                .max(Comparator.naturalOrder())
                .orElse(null);

        // 계약이 끝난 적이 없으면 호실을 등록한 날부터 공실로 본다
        if (lastEndDate == null) {
            LocalDate createdDate = LocalDate.ofInstant(unit.getCreatedAt(), SEOUL);
            // 기준일보다 나중에 등록한 호실은 공실 시작일과 일수를 비운다
            if (createdDate.isAfter(baseDate)) {
                return new UnitLease(status, null, false, null, null);
            }
            return new UnitLease(status, null, false, createdDate, ChronoUnit.DAYS.between(createdDate, baseDate));
        }
        return new UnitLease(status, null, false, lastEndDate.plusDays(1),
                ChronoUnit.DAYS.between(lastEndDate, baseDate));
    }

    // 12월이면 다음 분기는 1월 1일부터 3월 31일까지다
    private boolean isInNextQuarter(LocalDate date, LocalDate baseDate) {
        LocalDate quarterStart = LocalDate.of(baseDate.getYear(), baseDate.getMonth().firstMonthOfQuarter(), 1);
        LocalDate nextQuarterStart = quarterStart.plusMonths(3);
        LocalDate nextQuarterEnd = quarterStart.plusMonths(6).minusDays(1);
        return !date.isBefore(nextQuarterStart) && !date.isAfter(nextQuarterEnd);
    }
}
