package com.premis.domain.noi.entity;

// 월마감 상태
public enum MonthCloseStatus {
    OPEN,   // 마감 전 (확정을 취소해도 이 상태로 돌아간다)
    REVIEW, // 검토 중
    LOCKED  // 마감 확정 (KPI 저장·재집계 차단)
}
