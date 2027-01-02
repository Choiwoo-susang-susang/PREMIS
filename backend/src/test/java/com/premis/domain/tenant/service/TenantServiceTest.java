package com.premis.domain.tenant.service;

/*
 * 1222_김주형_임차인 등록·수정·사용 중지 규칙 테스트 생성
 * 0102_김주형_연락처·계좌 저장과 역할별 가림 테스트 추가
 */

import com.premis.domain.contract.service.ContractPeriodService;
import com.premis.domain.tenant.dto.TenantDetailResponse;
import com.premis.domain.tenant.dto.TenantResponse;
import com.premis.domain.tenant.dto.TenantSaveRequest;
import com.premis.domain.tenant.entity.Tenant;
import com.premis.domain.tenant.repository.TenantRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantServiceTest {

    private static final String BIZ_NO = "835-30-65090";
    private static final String PHONE = "010-0000-1234";
    private static final String MASKED_PHONE = "***-****-1234";
    private static final String ACCOUNT = "우리은행 1002-000-123456";
    private static final String MASKED_ACCOUNT = "우리은행 ****-***-**3456";

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private ContractPeriodService contractPeriodService;
    @InjectMocks
    private TenantService tenantService;

    private final Tenant tenant = new Tenant("푸른소프트", "안가온", BIZ_NO);

    @Test
    @DisplayName("이미 등록된 사업자번호로는 등록하지 않는다")
    void rejectsDuplicateBizNo() {
        when(tenantRepository.existsByBizNo(BIZ_NO)).thenReturn(true);

        assertErrorCode(() -> tenantService.createTenant(new TenantSaveRequest("윤슬컨설팅", null, BIZ_NO, null, null)),
                ErrorCode.DUPLICATE_BIZ_NO);
        verify(tenantRepository, never()).save(any());
    }

    @Test
    @DisplayName("사업자번호를 비우면 중복을 확인하지 않고 null로 저장한다")
    void savesNullWhenBizNoIsBlank() {
        when(tenantRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        tenantService.createTenant(new TenantSaveRequest(" 윤슬컨설팅 ", " ", "", null, null));

        ArgumentCaptor<Tenant> saved = ArgumentCaptor.forClass(Tenant.class);
        verify(tenantRepository).save(saved.capture());
        assertThat(saved.getValue().getCompanyName()).isEqualTo("윤슬컨설팅");
        assertThat(saved.getValue().getRepresentative()).isNull();
        assertThat(saved.getValue().getBizNo()).isNull();
        verify(tenantRepository, never()).existsByBizNo(any());
    }

    @Test
    @DisplayName("사업자번호를 그대로 두고 상호를 수정할 수 있다")
    void updatesWithSameBizNo() {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(tenantRepository.existsByBizNoAndIdNot(BIZ_NO, 1L)).thenReturn(false);

        tenantService.updateTenant(1L, new TenantSaveRequest("푸른테크", "안가온", BIZ_NO, null, null));

        assertThat(tenant.getCompanyName()).isEqualTo("푸른테크");
        assertThat(tenant.getBizNo()).isEqualTo(BIZ_NO);
    }

    @Test
    @DisplayName("다른 임차인의 사업자번호로는 수정하지 않는다")
    void rejectsBizNoOfAnotherTenant() {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(tenantRepository.existsByBizNoAndIdNot("571-42-49388", 1L)).thenReturn(true);

        assertErrorCode(() -> tenantService.updateTenant(1L, new TenantSaveRequest("푸른테크", null, "571-42-49388", null, null)),
                ErrorCode.DUPLICATE_BIZ_NO);
        assertThat(tenant.getCompanyName()).isEqualTo("푸른소프트");
    }

    @Test
    @DisplayName("승인 대기 중이거나 끝나지 않은 계약이 있으면 사용을 중지하지 않는다")
    void rejectsDeactivationWithOpenContract() {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(contractPeriodService.hasOpenTenantContract(1L)).thenReturn(true);

        assertErrorCode(() -> tenantService.changeTenantActive(1L, false), ErrorCode.TENANT_HAS_CONTRACT);
        assertThat(tenant.isActive()).isTrue();
    }

    @Test
    @DisplayName("계약이 없으면 사용을 중지하고, 다시 사용할 때는 계약을 확인하지 않는다")
    void changesActive() {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(contractPeriodService.hasOpenTenantContract(1L)).thenReturn(false);

        tenantService.changeTenantActive(1L, false);
        assertThat(tenant.isActive()).isFalse();

        tenantService.changeTenantActive(1L, true);
        assertThat(tenant.isActive()).isTrue();
        verify(contractPeriodService).hasOpenTenantContract(1L);
    }

    @Test
    @DisplayName("없는 임차인이면 계약을 조회하지 않고 404 오류를 낸다")
    void rejectsUnknownTenant() {
        when(tenantRepository.findById(99L)).thenReturn(Optional.empty());

        assertErrorCode(() -> tenantService.getTenant(99L, Role.PM), ErrorCode.TENANT_NOT_FOUND);
        verifyNoInteractions(contractPeriodService);
    }

    @Test
    @DisplayName("등록할 때 연락처·계좌를 함께 저장하고, 빈 값은 null로 저장한다")
    void savesContact() {
        when(tenantRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        tenantService.createTenant(new TenantSaveRequest("윤슬컨설팅", null, null, PHONE, " "));

        ArgumentCaptor<Tenant> saved = ArgumentCaptor.forClass(Tenant.class);
        verify(tenantRepository).save(saved.capture());
        assertThat(saved.getValue().getPhone()).isEqualTo(PHONE);
        assertThat(saved.getValue().getAccount()).isNull();
    }

    @Test
    @DisplayName("수정할 때 보내지 않은 연락처·계좌는 그대로 두고, 빈 글자를 보내면 지운다")
    void keepsContactWhenNotSent() {
        tenant.changeContact(PHONE, ACCOUNT);
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));

        tenantService.updateTenant(1L, new TenantSaveRequest("푸른테크", null, null, "02-000-5678", null));
        assertThat(tenant.getPhone()).isEqualTo("02-000-5678");
        assertThat(tenant.getAccount()).isEqualTo(ACCOUNT);

        tenantService.updateTenant(1L, new TenantSaveRequest("푸른테크", null, null, "", null));
        assertThat(tenant.getPhone()).isNull();
        assertThat(tenant.getAccount()).isEqualTo(ACCOUNT);
    }

    @Test
    @DisplayName("회계는 모두 원문, PM은 연락처만 원문, 경영진은 모두 가려서 보여 준다")
    void masksByRole() {
        tenant.changeContact(PHONE, ACCOUNT);
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));

        TenantDetailResponse accountant = tenantService.getTenant(1L, Role.ACCOUNTANT);
        assertThat(accountant.phone()).isEqualTo(PHONE);
        assertThat(accountant.account()).isEqualTo(ACCOUNT);

        TenantDetailResponse pm = tenantService.getTenant(1L, Role.PM);
        assertThat(pm.phone()).isEqualTo(PHONE);
        assertThat(pm.account()).isEqualTo(MASKED_ACCOUNT);

        for (Role role : new Role[]{Role.EXECUTIVE, null}) {
            TenantDetailResponse masked = tenantService.getTenant(1L, role);
            assertThat(masked.phone()).isEqualTo(MASKED_PHONE);
            assertThat(masked.account()).isEqualTo(MASKED_ACCOUNT);
        }
    }

    @Test
    @DisplayName("목록의 연락처는 가려서 보여 준다")
    void masksPhoneInList() {
        tenant.changeContact(PHONE, ACCOUNT);

        assertThat(TenantResponse.from(tenant).phone()).isEqualTo(MASKED_PHONE);
    }

    private void assertErrorCode(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }
}
