package com.premis.domain.contract.repository;

/*
 * 1222_백종민_결재로 올린 새 계약 조건을 저장하고 찾는 저장소 추가
 */

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.premis.domain.contract.entity.ContractChangeRequest;

public interface ContractChangeRequestRepository extends JpaRepository<ContractChangeRequest, Long> {

    // 결재 1건에 상신 내용 1건
    Optional<ContractChangeRequest> findByApprovalId(Long approvalId);
}