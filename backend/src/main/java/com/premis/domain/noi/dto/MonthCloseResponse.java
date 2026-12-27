package com.premis.domain.noi.dto;

import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record MonthCloseResponse(
        LocalDate month,         // 기준월
        MonthCloseStatus status, // 마감상태
        Long closedBy,          // 확정자 ID
        OffsetDateTime closedAt // 확정 일시
) {
    // 월마감 엔티티를 응답 DTO로 변환한다.
    public static MonthCloseResponse from(MonthClose monthClose) {
        return new MonthCloseResponse(
                monthClose.getMonth(),
                monthClose.getStatus(),
                monthClose.getClosedBy(),
                monthClose.getClosedAt()
        );
    }
}
