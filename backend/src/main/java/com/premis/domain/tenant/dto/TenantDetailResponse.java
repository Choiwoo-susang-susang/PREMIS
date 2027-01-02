package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 상세 응답 생성
 * 0102_김주형_연락처·계좌를 역할별로 가려서 추가
 */

import com.premis.domain.contract.dto.TenantContract;
import com.premis.domain.tenant.entity.Tenant;
import com.premis.global.crypto.PersonalInfoMask;
import com.premis.global.security.Role;

import java.util.List;

// 회계 담당은 연락처·계좌 모두 원문, PM은 연락처만 원문, 나머지 역할은 모두 가린다
public record TenantDetailResponse(
        Long id,
        String tenantCode,
        String companyName,
        String representative,
        String bizNo,
        String phone,
        String account,
        boolean isActive,
        List<TenantContract> contracts
) {

    public static TenantDetailResponse of(Tenant tenant, List<TenantContract> contracts, Role role) {
        boolean showAccount = role == Role.ACCOUNTANT;
        boolean showPhone = showAccount || role == Role.PM;
        return new TenantDetailResponse(tenant.getId(), tenant.getTenantCode(), tenant.getCompanyName(),
                tenant.getRepresentative(), tenant.getBizNo(),
                showPhone ? tenant.getPhone() : PersonalInfoMask.mask(tenant.getPhone()),
                showAccount ? tenant.getAccount() : PersonalInfoMask.mask(tenant.getAccount()),
                tenant.isActive(), contracts);
    }
}
