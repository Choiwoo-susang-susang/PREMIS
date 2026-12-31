package com.premis.domain.noi.dto;

import java.math.BigDecimal;
import java.sql.Driver;
import java.time.LocalDate;
import java.util.List;

public record NoiDriverResponse(
        Long buildingId,
        LocalDate month,
        BigDecimal noi,
        BigDecimal noiChange,
        Boolean comparable,
        List<Driver> drivers
) {
}
