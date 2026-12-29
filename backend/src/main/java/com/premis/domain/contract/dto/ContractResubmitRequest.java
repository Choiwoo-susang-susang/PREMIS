package com.premis.domain.contract.dto;

/*
 * 1229_백종민_반려된 신규 계약을 고쳐서 다시 올릴 때 받는 요청 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.premis.domain.contract.entity.Contract;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// 계약 등록 요청에서 호실과 임차인만 뺐다
public record ContractResubmitRequest(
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

    // 호실과 임차인은 처음 등록한 계약에서 가져와 등록 요청과 같은 모양으로 만든다
    public ContractCreateRequest toCreateRequest(Contract contract) {
        return new ContractCreateRequest(contract.getUnitId(), contract.getTenantId(), deposit,
                startDate, endDate, rent, rentFreeStart, rentFreeEnd, mgmtItems, assigneeId);
    }
}