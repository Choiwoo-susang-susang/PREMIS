package com.premis.domain.building.dto;

/*
 * 1222_김주형_건물 등록 요청 생성 (호실 자동 생성 값 포함)
 */

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// floors, unitsPerFloor, unitArea는 셋 다 보내거나 셋 다 비운다 (BuildingService에서 검사)
public record BuildingCreateRequest(
        @NotBlank(message = "건물명을 입력해 주세요.")
        @Size(max = 100, message = "건물명은 100자까지 입력할 수 있습니다.")
        String name,

        @NotBlank(message = "주소를 입력해 주세요.")
        @Size(max = 255, message = "주소는 255자까지 입력할 수 있습니다.")
        String address,

        @Size(max = 20, message = "구는 20자까지 입력할 수 있습니다.")
        String district,

        @NotNull(message = "소유주를 선택해 주세요.")
        Long ownerId,

        @Min(value = 1, message = "층수는 1층부터 60층까지 입력할 수 있습니다.")
        @Max(value = 60, message = "층수는 1층부터 60층까지 입력할 수 있습니다.")
        Integer floors,

        @Min(value = 1, message = "층당 호실 수는 1호부터 30호까지 입력할 수 있습니다.")
        @Max(value = 30, message = "층당 호실 수는 1호부터 30호까지 입력할 수 있습니다.")
        Integer unitsPerFloor,

        @Positive(message = "호실 면적은 0보다 커야 합니다.")
        @Digits(integer = 8, fraction = 2, message = "호실 면적은 소수 둘째 자리까지 입력할 수 있습니다.")
        BigDecimal unitArea,

        @PositiveOrZero(message = "기본 목표 임대료는 0원 이상이어야 합니다.")
        BigDecimal defaultTargetRent
) {
}
