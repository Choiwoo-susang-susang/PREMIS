package com.premis.domain.accounting.dto;

/*
 * 1224_이관용_전표 목록과 차변·대변 합계 응답 생성
 */

import com.premis.domain.accounting.entity.JournalEntry;

import java.math.BigDecimal;
import java.util.List;

public record JournalEntryListResponse (
        List<JournalEntryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal totalDebit,
        BigDecimal totalCredit

) {
}
