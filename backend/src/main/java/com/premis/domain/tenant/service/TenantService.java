package com.premis.domain.tenant.service;

/*
 * 1222_김주형_임차인 등록·조회·수정·사용 중지 생성
 * 0102_김주형_연락처·계좌 저장, 역할별로 가려서 조회 추가
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.domain.tenant.dto.TenantCreateResponse;
import com.premis.domain.tenant.dto.TenantDetailResponse;
import com.premis.domain.tenant.dto.TenantResponse;
import com.premis.domain.tenant.dto.TenantSaveRequest;
import com.premis.domain.tenant.entity.Tenant;
import com.premis.domain.tenant.repository.TenantRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TenantService {

    private final TenantRepository tenantRepository;
    private final ContractPeriodService contractPeriodService;

    public TenantService(TenantRepository tenantRepository, ContractPeriodService contractPeriodService) {
        this.tenantRepository = tenantRepository;
        this.contractPeriodService = contractPeriodService;
    }

    public PageResponse<TenantResponse> getTenants(String keyword, Boolean active, int page, int size) {
        return PageResponse.of(tenantRepository
                .search(keyword == null ? "" : keyword.trim(), active, PageRequest.of(page, size))
                .map(TenantResponse::from));
    }

    public TenantDetailResponse getTenant(Long tenantId, Role role) {
        Tenant tenant = findTenant(tenantId);
        return TenantDetailResponse.of(tenant, contractPeriodService.findTenantContracts(tenantId), role);
    }

    @Transactional
    public TenantCreateResponse createTenant(TenantSaveRequest request) {
        String bizNo = blankToNull(request.bizNo());
        // 사업자번호가 없는 임차인은 여러 명일 수 있어 입력했을 때만 중복을 확인한다
        if (bizNo != null && tenantRepository.existsByBizNo(bizNo)) {
            throw new BusinessException(ErrorCode.DUPLICATE_BIZ_NO);
        }
        Tenant tenant = new Tenant(request.companyName().trim(), blankToNull(request.representative()), bizNo);
        tenant.changeContact(blankToNull(request.phone()), blankToNull(request.account()));
        tenantRepository.save(tenant);
        return new TenantCreateResponse(tenant.getId(), tenant.getTenantCode());
    }

    @Transactional
    public IdResponse updateTenant(Long tenantId, TenantSaveRequest request) {
        Tenant tenant = findTenant(tenantId);
        String bizNo = blankToNull(request.bizNo());
        if (bizNo != null && tenantRepository.existsByBizNoAndIdNot(bizNo, tenantId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_BIZ_NO);
        }
        tenant.update(request.companyName().trim(), blankToNull(request.representative()), bizNo);
        // PM에게는 계좌가 가려져 보이므로, 보내지 않은 값은 지우지 않고 기존 값을 유지한다
        tenant.changeContact(
                request.phone() == null ? tenant.getPhone() : blankToNull(request.phone()),
                request.account() == null ? tenant.getAccount() : blankToNull(request.account()));
        return new IdResponse(tenantId);
    }

    @Transactional
    public ActiveResponse changeTenantActive(Long tenantId, boolean active) {
        Tenant tenant = findTenant(tenantId);
        // 지난 계약만 있으면 중지할 수 있고, 승인 대기 중이거나 끝나지 않은 계약이 있으면 막는다
        if (!active && contractPeriodService.hasOpenTenantContract(tenantId)) {
            throw new BusinessException(ErrorCode.TENANT_HAS_CONTRACT);
        }
        tenant.changeActive(active);
        return new ActiveResponse(tenantId, active);
    }

    // 빈 글자를 그대로 저장하면 사업자번호 없는 임차인끼리 중복이 되므로 null로 바꾼다
    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Tenant findTenant(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TENANT_NOT_FOUND));
    }
}
