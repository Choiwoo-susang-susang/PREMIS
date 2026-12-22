package com.premis.domain.building.dto;

/*
 * 1217_김주형_건물 등록·수정 요청 생성
 */

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BuildingSaveRequest (
    @NotBlank(message = "건물명을 입력해 주세요.")
    @Size(max = 100, message = "건물명은 100자까지 입력할 수 있습니다.")
    String name,

    @NotBlank(message = "주소를 입력해 주세요.")
    @Size(max = 255, message = "주소는 255자까지 입력할 수 있습니다.")
    String address,

    @Size(max = 20, message = "구는 20자까지 입력할 수 있습니다.")
    String district,

    @NotNull(message = "소유주를 선택해 주세요.")
    Long ownerId
) {
}
