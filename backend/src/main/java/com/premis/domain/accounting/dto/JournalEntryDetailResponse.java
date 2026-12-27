package com.premis.domain.accounting.dto;

/*
 * 1224_이관용_전표 상세와 분개줄 응답 생성
 */

import com.premis.domain.accounting.entity.JournalLine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public record JournalEntryDetailResponse(
        JournalEntryResponse entry,
        List<Line> lines
) {

    public record Line(String accountCode, String accountName, BigDecimal debit, BigDecimal credit) {
    }

    public static JournalEntryDetailResponse of(JournalEntryResponse entry, List<JournalLine> lines) {
        List<Line> result = new ArrayList<>();
        for (JournalLine line : lines) {
            result.add(new Line(
                    line.getAccount().getCode(),
                    line.getAccount().getName(),
                    line.getDebit(),
                    line.getCredit()));
        }
        return new JournalEntryDetailResponse(entry, result);
    }
}
