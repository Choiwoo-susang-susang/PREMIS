package com.premis.domain.contract.dto;

/*
 * 1223_김주형_관리비 항목 응답 생성
 */

import com.premis.domain.contract.entity.MgmtFeeItem;

public record MgmtFeeItemResponse(Long id, String code, String name, boolean isTaxable) {

    public static MgmtFeeItemResponse from(MgmtFeeItem item) {
        return new  MgmtFeeItemResponse(item.getId(), item.getCode(), item.getName(), item.isTaxable());
    }
}
