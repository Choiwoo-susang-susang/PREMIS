package com.premis.domain.approval.repository;

/*
 * 1221_백종민_결재 이력 저장·조회
 */



import org.springframework.data.jpa.repository.JpaRepository;
import com.premis.domain.approval.entity.ApprovalEvent;

public interface ApprovalEventRepository extends JpaRepository<ApprovalEvent, Long> {
}
