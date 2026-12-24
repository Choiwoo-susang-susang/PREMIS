package com.premis.domain.masterlease.dto;

/*
 * 1224_김주형_마스터리스 등록 요청 생성
 */

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MasterLeaseCreateRequest(
        @NotNull(message = "시작일을 입력해 주세요.")
        LocalDate startDate,

        @NotNull(message = "종료일을 입력해 주세요.")
        LocalDate endDate,

        @NotNull(message = "월 지급액을 입력해 주세요.")
        @Positive(message = "월 지급액은 0원보다 커야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "월 지급액은 원 단위로 입력해 주세요.")
        BigDecimal monthlyPayment,

        @NotNull(message = "보증금을 입력해 주세요.")
        @PositiveOrZero(message = "보증금은 0원 이상이어야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "보증금은 원 단위로 입력해 주세요.")
        BigDecimal deposit,

        // 렌트프리가 없으면 둘 다 비운다
        LocalDate rentFreeStart,

        LocalDate rentFreeEnd,

        @NotNull(message = "수신자를 선택해 주세요.")
        Long assigneeId
) {
}
