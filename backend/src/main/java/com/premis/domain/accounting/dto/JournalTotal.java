package com.premis.domain.accounting.dto;

import java.math.BigDecimal;

public record JournalTotal(
        BigDecimal debit,
        BigDecimal credit
) {
}
