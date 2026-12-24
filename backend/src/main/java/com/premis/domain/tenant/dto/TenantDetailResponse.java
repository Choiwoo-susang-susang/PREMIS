package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 상세 응답 생성
 */

import com.premis.domain.contract.dto.TenantContract;
import com.premis.domain.tenant.entity.Tenant;

import java.util.List;

// 연락처·계좌는 암호화 기능이 생기면 추가한다
public record TenantDetailResponse(
        Long id,
        String tenantCode,
        String companyName,
        String representative,
        String bizNo,
        boolean isActive,
        List<TenantContract> contracts
) {

    public static TenantDetailResponse of(Tenant tenant, List<TenantContract> contracts) {
        return new TenantDetailResponse(tenant.getId(), tenant.getTenantCode(), tenant.getCompanyName(),
                tenant.getRepresentative(), tenant.getBizNo(), tenant.isActive(), contracts);
    }
}
