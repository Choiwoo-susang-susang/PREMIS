package com.premis.domain.contract.dto;

/*
 * 1223_백종민_결재 올릴 때 받는 관리비 한 줄 요청 DTO 추가
 */

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record MgmtItemRequest(
        @NotNull(message = "관리비 항목을 선택해 주세요.")
        Long itemId,

        @NotNull(message = "관리비 금액을 입력해 주세요.")
        @PositiveOrZero(message = "관리비 금액은 0원 이상이어야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "관리비 금액은 원 단위로 입력해 주세요.")
        BigDecimal amount
) {
}
