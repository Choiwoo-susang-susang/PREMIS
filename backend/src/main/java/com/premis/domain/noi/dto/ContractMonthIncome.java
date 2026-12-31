package com.premis.domain.noi.dto;
/*
 * 1231_김암_계약별 월 수입 DTO 구현
 */

import java.math.BigDecimal;

public record ContractMonthIncome(
        Long contractId, // 계약번호
        BigDecimal rent, // 그 달 임대료
        BigDecimal mgmtFee, // 그 달 관리비
        boolean fullMonth, // 그달 1일부터 말일까지 계약이 있었는지
        int rentFreeDays // 그 달 렌트프리 날짜 수
) {

}
