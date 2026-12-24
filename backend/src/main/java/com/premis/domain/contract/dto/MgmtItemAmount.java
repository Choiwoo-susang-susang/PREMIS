package com.premis.domain.contract.dto;

/*
 * 1223_백종민_관리비 항목 하나의 이름과 금액을 담는 응답 DTO 추가
 */

import java.math.BigDecimal;

public record MgmtItemAmount(Long itemId, String name, BigDecimal amount) {
}
