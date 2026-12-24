package com.premis.domain.approval.service;


/*
 * 1223_백종민_결재 화면에 보여 줄 대상 정보를 종류마다 찾아 주는 약속 추가
 */

import java.util.Collection;
import java.util.Map;

import com.premis.domain.approval.dto.ApprovalTargetChange;
import com.premis.domain.approval.dto.ApprovalTargetSummary;
import com.premis.domain.approval.entity.ApprovalType;


public interface ApprovalTargetReader {

    // 이 조회기가 맡은 결재 종류.
    ApprovalType type();

    // 목록용
    Map<Long, ApprovalTargetSummary> findSummaries(Collection<Long> approvalIds);

    // 상세용
    ApprovalTargetChange findChange(Long approvalId);

}
