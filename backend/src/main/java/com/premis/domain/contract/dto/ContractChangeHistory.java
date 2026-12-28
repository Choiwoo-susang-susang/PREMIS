package com.premis.domain.contract.dto;

/*
 * 1228_김주형_계약 상세의 변경 이력 한 줄 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.entity.ContractChangeType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record ContractChangeHistory(
        Long approvalId,
        ContractChangeType changeType,
        ApprovalStatus status,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal rent,
        String requesterName,
        String assigneeName,
        String reason,
        OffsetDateTime submittedAt,
        OffsetDateTime decidedAt
) {
}
