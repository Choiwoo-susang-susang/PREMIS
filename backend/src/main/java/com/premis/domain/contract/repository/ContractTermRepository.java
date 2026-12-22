package com.premis.domain.contract.repository;

/*
 * 1217_김주형_호실별 계약 기간 조회 생성
 * 1222_김주형_호실의 전체 계약 기간 조회 추가
 */

import com.premis.domain.contract.entity.ContractTerm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ContractTermRepository extends JpaRepository<ContractTerm, Long> {

    List<ContractTerm> findByUnitIdIn(Collection<Long> unitIds);

    List<ContractTerm> findByContractIdOrderByStartDateAsc(Long contractId);

    boolean existsByUnitIdInAndEndDateGreaterThanEqual(Collection<Long> unitIds, LocalDate date);
}
