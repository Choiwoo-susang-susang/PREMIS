package com.premis.domain.contract.service;

/*
 * 1223_김주형_관리비 항목 목록 조회 생성
 * 1223_김주형_계약 등록(신규 계약 상신) 추가
 * 1229_백종민_반려된 신규 계약을 고쳐서 다시 올리는 기능 추가
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.dto.ContractCreateRequest;
import com.premis.domain.contract.dto.ContractCreateResponse;
import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.dto.MgmtItemRequest;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import com.premis.domain.tenant.entity.Tenant;
import com.premis.domain.tenant.repository.TenantRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.premis.domain.contract.dto.ContractResubmitLog;
import com.premis.domain.contract.dto.ContractResubmitRequest;
import com.premis.global.audit.AuditLogService;


@Service
@Transactional(readOnly = true)
public class ContractService {

    private final ContractRepository contractRepository;
    private final ContractTermRepository contractTermRepository;
    private final ContractChangeRequestRepository changeRequestRepository;
    private final ContractChangeMgmtItemRepository changeMgmtItemRepository;
    private final MgmtFeeItemRepository mgmtFeeItemRepository;
    private final UnitRepository unitRepository;
    private final TenantRepository tenantRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalSubmitService approvalSubmitService;
    private final AuditLogService auditLogService;

    public ContractService(ContractRepository contractRepository,
                           ContractTermRepository contractTermRepository,
                           ContractChangeRequestRepository changeRequestRepository,
                           ContractChangeMgmtItemRepository changeMgmtItemRepository,
                           MgmtFeeItemRepository mgmtFeeItemRepository,
                           UnitRepository unitRepository,
                           TenantRepository tenantRepository,
                           UserAccountRepository userAccountRepository,
                           ApprovalSubmitService approvalSubmitService,
                           AuditLogService auditLogService) {
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.changeMgmtItemRepository = changeMgmtItemRepository;
        this.mgmtFeeItemRepository = mgmtFeeItemRepository;
        this.unitRepository = unitRepository;
        this.tenantRepository = tenantRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalSubmitService = approvalSubmitService;
        this.auditLogService = auditLogService;
    }

    public List<MgmtFeeItemResponse> getMgmtFeeItems(Boolean active) {
        List<MgmtFeeItem> items = active == null
                ? mgmtFeeItemRepository.findAllByOrderByIdAsc()
                : mgmtFeeItemRepository.findByActiveOrderByIdAsc(active);
        return items.stream().map(MgmtFeeItemResponse::from).toList();
    }

    // 계약, 결재, 상신 내용, 관리비를 한 묶음으로 저장한다. 하나라도 실패하면 모두 취소된다
    @Transactional
    public ContractCreateResponse createContract(Jwt jwt, ContractCreateRequest request) {

        checkRequest(request);

        Contract contract = contractRepository.save(new Contract(request.unitId(), request.tenantId(), request.deposit(), findUserId(jwt)));
        Approval approval = approvalSubmitService.submit(
                jwt, ApprovalType.CONTRACT_CHANGE, contract.getId(), request.assigneeId());
        saveChange(approval, request);
//        checkPeriod(request);
//        checkRentFree(request);
//        checkMgmtItems(request.mgmtItems());
//        checkUnit(request);
//        checkTenant(request.tenantId());
//
//        Contract contract = contractRepository.save(new Contract(
//                request.unitId(), request.tenantId(), request.deposit(), findUserId(jwt)));
//        Approval approval = approvalSubmitService.submit(
//                jwt, ApprovalType.CONTRACT_CHANGE,contract.getId(), request.assigneeId());
//        ContractChangeRequest change = changeRequestRepository.save(new ContractChangeRequest(
//                approval.getId(), contract.getId(), ContractChangeType.NEW,
//            request.startDate(), request.endDate(), request.rent(),
//            request.rentFreeStart(), request.rentFreeEnd(), contract.getCreatedBy()));
//        changeMgmtItemRepository.saveAll(request.mgmtItems().stream()
//            .map(item -> new ContractChangeMgmtItem(change.getId(), item.itemId(),item.amount()))
//            .toList());
        return new ContractCreateResponse(contract.getId(), approval.getId(), sumAmount(request.mgmtItems()));
    }

    // 반려된 신규 계약을 고쳐서 다시 올린다. 계약을 새로 만들지 않고 처음 등록한 계약을 그대로 쓴다
    @Transactional
    public Approval resubmit(Approval rejected, ContractResubmitRequest request) {
        Contract contract = findContract(rejected);
        ContractCreateRequest revised = request.toCreateRequest(contract);
        checkRequest(revised);
        Approval approval = approvalSubmitService.resubmit(rejected, revised.assigneeId());
        reviseContract(contract, rejected, revised.deposit());
        saveChange(approval, revised);
        return approval;
    }

    private Contract findContract(Approval rejected) {
        return contractRepository.findById(rejected.getContractId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));
    }

    // 처음 등록할 때와 다시 올릴 때 똑같이 검사한다
    private void checkRequest(ContractCreateRequest request) {
        checkPeriod(request);
        checkRentFree(request);
        checkMgmtItems(request.mgmtItems());
        checkUnit(request);
        checkTenant(request.tenantId());
    }

    // 보증금은 계약에 바로 덮어쓰므로 고치기 전 금액을 먼저 감사 로그에 남긴다
    private void reviseContract(Contract contract, Approval rejected, BigDecimal deposit) {
        auditLogService.save(rejected.getRequesterId(), "CONTRACT_RESUBMIT",
                ContractResubmitLog.TARGET_TYPE, contract.getId(),
                new ContractResubmitLog(rejected.getId(), contract.getDeposit(), deposit));
        contract.revise(deposit);
    }

    // 결재 1건에 올린 조건 1건과 관리비를 붙인다
    private void saveChange(Approval approval, ContractCreateRequest request) {
        ContractChangeRequest change = changeRequestRepository.save(new ContractChangeRequest(
                approval.getId(), approval.getContractId(), ContractChangeType.NEW,
                request.startDate(), request.endDate(), request.rent(),
                request.rentFreeStart(), request.rentFreeEnd(), approval.getRequesterId()));
        changeMgmtItemRepository.saveAll(request.mgmtItems().stream()
                .map(item -> new ContractChangeMgmtItem(change.getId(), item.itemId(), item.amount()))
                .toList());
    }

    private void checkPeriod(ContractCreateRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw new BusinessException(ErrorCode.INVALID_CONTRACT_PERIOD);
        }
    }

    // 같은 항목이 두 번 있거나, 없거나 사용하지 않는 항목이면 막는다
    private void checkMgmtItems(List<MgmtItemRequest> items) {
        Set<Long> itemIds = items.stream().map(MgmtItemRequest::itemId).collect(Collectors.toSet());
        if (itemIds.size() != items.size()
                || mgmtFeeItemRepository.countByIdInAndActiveTrue(itemIds) != itemIds.size()) {
            throw new BusinessException(ErrorCode.INVALID_MGMT_ITEM);
        }
    }

    // 호실을 잠근 뒤 승인된 계약, 신규 계약과 기간이 겹치는지 확인한다
    private void checkUnit(ContractCreateRequest request) {
        Unit unit = unitRepository.findByIdForUpdate(request.unitId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNIT_NOT_FOUND));
        if (!unit.isActive() || !unit.getBuilding().isActive()) {
            throw new BusinessException(ErrorCode.UNIT_INACTIVE);
        }
        if (contractTermRepository.existsOverlap(unit.getId(), request.startDate(),request.endDate())
                || contractRepository.existsPendingOverlap(unit.getId(), request.startDate(), request.endDate())) {
            throw new BusinessException((ErrorCode.CONTRACT_PERIOD_OVERLAP));
        }
    }

    private void checkTenant(Long tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TENANT_NOT_FOUND));
        if (!tenant.isActive()) {
            throw new BusinessException(ErrorCode.TENANT_INACTIVE);
        }
    }

    // 렌트프리는 둘 다 비우거나, 둘 다 넣고 계약 기간 안에 있어야 한다
    private void checkRentFree(ContractCreateRequest request) {
        LocalDate freeStart = request.rentFreeStart();
        LocalDate freeEnd = request.rentFreeEnd();
        if (freeStart == null && freeEnd == null) {
            return;
        }
        if (freeStart == null || freeEnd == null || freeEnd.isBefore(freeStart)
                || freeStart.isBefore(request.startDate()) || freeEnd.isAfter(request.endDate())) {
            throw new BusinessException(ErrorCode.INVALID_RENT_FREE);
        }
    }

    private Long findUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }

    private BigDecimal sumAmount(List<MgmtItemRequest> items) {
        return items.stream().map(MgmtItemRequest::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
