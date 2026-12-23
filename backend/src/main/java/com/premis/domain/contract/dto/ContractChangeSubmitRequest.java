package com.premis.domain.contract.dto;


/*
 * 1223_백종민_계약 갱신·변경·정정 결재를 올릴 때 받는 요청 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.premis.domain.contract.entity.ContractChangeType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ContractChangeSubmitRequest(
        @NotNull(message = "상신 종류를 선택해 주세요.")
        ContractChangeType changeType,

        @NotNull(message = "시작일을 입력해 주세요.")
        LocalDate newStart,

        @NotNull(message = "종료일을 입력해 주세요.")
        LocalDate newEnd,

        @NotNull(message = "임대료를 입력해 주세요.")
        @PositiveOrZero(message = "임대료는 0원 이상이어야 합니다.")
        @Digits(integer = 15, fraction = 0, message = "임대료는 원 단위로 입력해 주세요.")
        BigDecimal newRent,

        LocalDate newRentFreeStart,

        LocalDate newRentFreeEnd,

        // 관리비가 없으면 빈 목록을 보낸다.
        @NotNull(message = "관리비 항목을 입력해 주세요.")
        List<@NotNull(message = "관리비 항목을 입력해 주세요.") @Valid MgmtItemRequest> mgmtItems,

        @NotNull(message = "수신자를 선택해 주세요.")
        Long assigneeId

        ) {
}
