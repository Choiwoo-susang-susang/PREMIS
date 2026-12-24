package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 목록 한 줄 응답 생성
 */

import com.premis.domain.tenant.entity.Tenant;

// 가린 연락처는 암호화 기능이 생기면 추가한다
public record TenantResponse(Long id, String tenantCode, String companyName, boolean isActive) {

    public static TenantResponse from(Tenant tenant) {
        return new TenantResponse(tenant.getId(), tenant.getTenantCode(), tenant.getCompanyName(), tenant.isActive());
    }
}
