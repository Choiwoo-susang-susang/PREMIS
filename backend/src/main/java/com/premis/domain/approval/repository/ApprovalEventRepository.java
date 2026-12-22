package com.premis.domain.approval.repository;

/*
 * 1221_백종민_결재 이력 저장·조회
 * 1222_백종민_결재 1건의 이력을 처리 순서대로 찾기 추가
 */

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.premis.domain.approval.entity.ApprovalEvent;

public interface ApprovalEventRepository extends JpaRepository<ApprovalEvent, Long> {

    List<ApprovalEvent> findByApprovalIdOrderByIdAsc(Long approvalId);
}