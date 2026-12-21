package com.premis.domain.building.dto;

/*
 * 1217_김주형_소유주 목록 응답 생성
 */

import com.premis.domain.building.entity.Owner;

public record OwnerResponse(Long id, String name, String bizNo) {

    public static OwnerResponse from(Owner owner) {
        return new OwnerResponse(owner.getId(), owner.getName(), owner.getBizNo());
    }
}
