package com.premis.domain.contract.dto;

/*
 * 1223_김주형_계약 등록 요청 생성
 */

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ContractCreateRequest(
        @NotNull(message = "호실을 선택해 주세요.")
        Long unitId,

        @NotNull(message = "임차인을 선택해 주세요.")
        Long tenantId,

        @NotNull(message = "보증금을 입력해 주세요.")
        @PositiveOrZero(message = "보증금은 0원 이상이어야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "보증금은 원 단위로 입력해 주세요.")
        BigDecimal deposit,

        @NotNull(message = "시작일을 입력해 주세요.")
        LocalDate startDate,

        @NotNull(message = "종료일을 입력해 주세요.")
        LocalDate endDate,

        @NotNull(message = "임대료를 입력해 주세요.")
        @PositiveOrZero(message = "임대료는 0원 이상이어야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "임대료는 원 단위로 입력해 주세요.")
        BigDecimal rent,

        // 렌트프리가 없으면 둘 다 비운다
        LocalDate rentFreeStart,
        
        LocalDate rentFreeEnd,

        // 관리비가 없으면 빈 목록을 보낸다
        @NotNull(message = "관리비 항목을 입력해 주세요.")
        List<@NotNull(message = "관리비 항목을 입력해 주세요.") @Valid MgmtItemRequest> mgmtItems,

        @NotNull(message = "수신자를 선택해 주세요.")
        Long assigneeId
) {
}
