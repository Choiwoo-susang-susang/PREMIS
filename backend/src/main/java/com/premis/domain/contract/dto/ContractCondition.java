package com.premis.domain.contract.dto;

/*
 * 1223_백종민_결재 상세에서 기존 조건과 새 조건을 같은 모양으로 보여 주는 응답 DTO 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractTerm;


public record ContractCondition(
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal rent,
        LocalDate rentFreeStart,
        LocalDate rentFreeEnd,
        List<MgmtItemAmount> mgmtItems) {

    // 지금 계약에 적용된 조건
    public static ContractCondition of(ContractTerm term, List<MgmtItemAmount> mgmtItems) {
        return new ContractCondition(term.getStartDate(), term.getEndDate(), term.getRent(), term.getRentFreeStart(), term.getRentFreeEnd(), mgmtItems);

    }

    //PM이 결재로 올린 새조건
    public static ContractCondition of(ContractChangeRequest change, List<MgmtItemAmount> mgmtItems) {
        return new ContractCondition(change.getNewStart(), change.getNewEnd(), change.getNewRent(),
                change.getNewRentFreeStart(), change.getNewRentFreeEnd(), mgmtItems);
    }

}

