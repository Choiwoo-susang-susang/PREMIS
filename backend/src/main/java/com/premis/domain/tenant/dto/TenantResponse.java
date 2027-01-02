package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 목록 한 줄 응답 생성
 * 0102_김주형_가린 연락처 추가
 */

import com.premis.domain.tenant.entity.Tenant;
import com.premis.global.crypto.PersonalInfoMask;

// 목록의 연락처는 역할과 상관없이 가린다
public record TenantResponse(Long id, String tenantCode, String companyName, String phone, boolean isActive) {

    public static TenantResponse from(Tenant tenant) {
        return new TenantResponse(tenant.getId(), tenant.getTenantCode(), tenant.getCompanyName(),
                PersonalInfoMask.mask(tenant.getPhone()), tenant.isActive());
    }
}
