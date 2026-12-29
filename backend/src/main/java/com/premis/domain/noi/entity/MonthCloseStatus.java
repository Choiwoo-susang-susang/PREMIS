package com.premis.domain.noi.entity;

// 월마감 상태
public enum MonthCloseStatus {
    OPEN,   // 마감 전
    REVIEW, // 검토 중 (확정을 취소해도 이 상태로 돌아간다)
    LOCKED  // 마감 확정 (KPI 저장·재집계 차단)
}
