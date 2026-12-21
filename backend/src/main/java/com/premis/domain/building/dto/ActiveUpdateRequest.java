package com.premis.domain.building.dto;

/*
 * 1217_김주형_사용 여부 변경 요청 생성
 */

import jakarta.validation.constraints.NotNull;

public record ActiveUpdateRequest(
        @NotNull(message = "사용 여부를 선택해 주세요.")
        Boolean isActive
) {
}
