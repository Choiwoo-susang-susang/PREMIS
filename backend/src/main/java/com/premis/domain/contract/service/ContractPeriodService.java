package com.premis.domain.contract.service;

/*
 * 1217_김주형_호실의 임대 여부 확인 생성
 */

import com.premis.domain.contract.repository.ContractTermRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Set;

// 건물 쪽에서 계약 Repository를 직접 쓰지 않도록 필요한 조회만 제공한다
@Service
@Transactional(readOnly = true)
public class ContractPeriodService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ContractTermRepository contractTermRepository;

    public ContractPeriodService(ContractTermRepository contractTermRepository) {
        this.contractTermRepository = contractTermRepository;
    }

    // 오늘 임대 중인 호실 번호
    public Set<Long> findLeasedUnitIds(Collection<Long> unitIds) {
        if (unitIds.isEmpty()) {
            return Set.of();
        }
        return contractTermRepository.findLeasedUnitIds(unitIds, LocalDate.now(SEOUL));
    }

    // 종료일이 오늘이거나 오늘보다 뒤인 계약이 있으면 true (진행 중, 시작 전 모두 포함)
    public boolean hasOpenContract(Collection<Long> unitIds) {
        return !unitIds.isEmpty()
                && contractTermRepository.existsByUnitIdInAndEndDateGreaterThanEqual(unitIds, LocalDate.now(SEOUL));
    }
}
