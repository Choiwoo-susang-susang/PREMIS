package com.premis.domain.contract.dto;

/*
 * 1223_김주형_계약 등록 응답 생성
 */

import java.math.BigDecimal;

public record ContractCreateResponse(Long contractId, Long approvalId, BigDecimal mgmtFeeTotal) {
}
