package com.premis.domain.accounting.dto;

/*
 * 1224_이관용_전표 목록 한 줄 만들 때 사용되는 값들 정의
 */


import com.premis.domain.accounting.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public record JournalEntryResponse(
        Long id,
        String entryNo,
        LocalDate entryDate,
        String accounts,
        String buildingName,
        BigDecimal amount,
        JournalEntryType entryType,
        JournalEntryStatus status,
        Long sourceId,
        String sourceLabel

) {

    public static JournalEntryResponse of(JournalEntry entry, String buildingName) {
        List<JournalLine> lines = entry.getLines();
        String accounts = accountNames(lines, JournalLine::getDebit)
                + " / " + accountNames(lines, JournalLine::getCredit);

        return new JournalEntryResponse(
                entry.getId(),
                entry.getEntryNo(),
                entry.getEntryDate(),
                accounts,
                buildingName,
                entry.getAmount(),
                entry.getEntryType(),
                entry.getStatus(),
                entry.getSourceId(),
                sourceLabel(entry));
    }

    private static String accountNames(List<JournalLine> lines, Function<JournalLine, BigDecimal> side) {
        List<String> names = new ArrayList<>();
        for (JournalLine line : lines) {
            if (side.apply(line).signum() > 0) {
                names.add(line.getAccount().getName());
            }
        }
        return String.join("·", names);
    }

    private static boolean isLeasePayment(List<JournalLine> lines) {
        for (JournalLine line : lines) {
            if (line.getAccount().getCode().equals(JournalAccount.LEASE_EXPENSE.getCode())) {
                return true;
            }
        }
        return false;
    }

    private static String sourceLabel(JournalEntry entry) {
        return switch (entry.getEntryType()) {
            case CHARGE -> "청구";
            case RECEIPT -> "입금";
            case EXPENSE -> isLeasePayment(entry.getLines()) ? "임대인 지급액(자동)" : "운영비";
        };
    }
}
