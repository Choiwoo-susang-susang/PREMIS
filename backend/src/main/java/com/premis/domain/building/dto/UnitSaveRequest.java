package com.premis.domain.building.dto;

/*
 * 1217_김주형_호실 등록·수정 요청 생성
 * 1222_김주형_목표 임대료 추가
 */

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UnitSaveRequest(
        @NotBlank(message = "호실 번호를 입력해 주세요.") 
        @Size(max = 20, message = "호실 번호는 20자까지 입력할 수 있습니다.") String unitNo,

        @NotNull(message = "층을 입력해 주세요.") 
        Integer floor,

        @NotNull(message = "면적을 입력해 주세요.") 
        @Positive(message = "면적은 0보다 커야 합니다.") 
        @Digits(integer = 8, fraction = 2, message = "면적은 소수 둘째 자리까지 입력할 수 있습니다.") 
        BigDecimal area,

        // 비우면 0으로 저장한다 (UnitService)
        @PositiveOrZero(message = "목표 임대료는 0원 이상이어야 합니다.")
        BigDecimal targetRent) {
}
