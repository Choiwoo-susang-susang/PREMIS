package com.premis.domain.contract.service;

/*
 * 1227_김주형_계약 목록 조회 생성
 * 1228_김주형_계약 상세 조회 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.dto.ContractChangeHistory;
import com.premis.domain.contract.dto.ContractDetailResponse;
import com.premis.domain.contract.dto.ContractDetailResponse.PendingApproval;
import com.premis.domain.contract.dto.ContractResponse;
import com.premis.domain.contract.dto.ContractRow;
import com.premis.domain.contract.dto.ContractSearchCondition;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.tenant.repository.TenantRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ContractQueryService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ContractRepository contractRepository;
    private final ContractTermRepository contractTermRepository;
    private final ContractChangeRequestRepository changeRequestRepository;
    private final UnitRepository unitRepository;
    private final TenantRepository tenantRepository;
    private final ContractConditionService contractConditionService;

    public ContractQueryService(ContractRepository contractRepository,
                                ContractTermRepository contractTermRepository,
                                ContractChangeRequestRepository changeRequestRepository,
                                UnitRepository unitRepository,
                                TenantRepository tenantRepository,
                                ContractConditionService contractConditionService) {
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.unitRepository = unitRepository;
        this.tenantRepository = tenantRepository;
        this.contractConditionService = contractConditionService;
    }

    public PageResponse<ContractResponse> getContracts(ContractSearchCondition condition, int page, int size) {
        checkPeriod(condition);
        LocalDate today = LocalDate.now(SEOUL);
        Page<ContractRow> rows = contractRepository.search(
                condition.buildingId(), condition.tenantId(), statusName(condition), condition.renewalStatus(),
                approvalStatuses(condition), condition.from(), condition.to(), today, PageRequest.of(page, size));
        Map<Long, List<ContractTerm>> terms = findTerms(rows.getContent());
        return PageResponse.of(rows.map(row ->
                toResponse(row, terms.getOrDefault(row.contractId(), List.of()), today)));
    }

    // 지금 조건, 진행 중인 결재, 변경 이력을 함께 돌려준다
    public ContractDetailResponse getContract(Long contractId) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));
        LocalDate today = LocalDate.now(SEOUL);
        List<ContractTerm> terms = contractTermRepository.findByContractIdOrderByStartDateAsc(contractId);
        List<ContractChangeHistory> histories = changeRequestRepository.findHistories(contractId);
        return ContractDetailResponse.of(contract,
                unitRepository.findById(contract.getUnitId()).orElseThrow(),
                tenantRepository.findById(contract.getTenantId()).orElseThrow(),
                findStatus(terms, today),
                terms.isEmpty() ? null : contractConditionService.toCondition(findCurrentTerm(terms, today)),
                findPending(histories), histories);
    }

    private ContractStatus findStatus(List<ContractTerm> terms, LocalDate today) {
        return terms.isEmpty() ? null
                : ContractStatus.of(terms.getFirst().getStartDate(), terms.getLast().getEndDate(), today);
    }

    // 승인을 기다리는 결재는 계약마다 1건뿐이다. 없으면 null
    private PendingApproval findPending(List<ContractChangeHistory> histories) {
        return histories.stream()
                .filter(history -> history.status() == ApprovalStatus.PENDING)
                .findFirst()
                .flatMap(history -> changeRequestRepository.findByApprovalId(history.approvalId()))
                .map(change -> new PendingApproval(
                        change.getApprovalId(), contractConditionService.toCondition(change)))
                        .orElse(null);
    }

    private void checkPeriod(ContractSearchCondition condition) {
        if (condition.from() != null && condition.to() != null && condition.from().isAfter(condition.to())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private String statusName(ContractSearchCondition condition) {
        return condition.status() == null ? null : condition.status().name();
    }

    // 승인 상태를 고르지 않으면 승인과 승인 대기만 보여 준다
    private List<ApprovalStatus> approvalStatuses(ContractSearchCondition condition) {
        return condition.approvalStatus() == null
                ? List.of(ApprovalStatus.APPROVED, ApprovalStatus.PENDING)
                : List.of(condition.approvalStatus());
    }

    // 계약마다 따로 찾지 않고 한 쪽에 나올 계약의 조건을 한 번에 찾는다
    private Map<Long, List<ContractTerm>> findTerms(List<ContractRow> rows) {
        List<Long> contractIds = rows.stream().map(ContractRow::contractId).toList();
        return contractTermRepository.findByContractIdInOrderByStartDateAsc(contractIds).stream()
                .collect(Collectors.groupingBy(ContractTerm::getContractId));
    }

    private ContractResponse toResponse(ContractRow row, List<ContractTerm> terms, LocalDate today) {
        if (terms.isEmpty()) {
            return ContractResponse.of(row, null, null, null, null);
        }
        LocalDate startDate = terms.getFirst().getStartDate();
        LocalDate endDate = terms.getLast().getEndDate();
        return ContractResponse.of(row, startDate, endDate, findCurrentTerm(terms, today).getRent(),
                ContractStatus.of(startDate, endDate, today));
    }

    // 이미 시작한 조건 중 가장 늦은 것. 아직 시작 전이면 첫 조건을 쓴다
    private ContractTerm findCurrentTerm(List<ContractTerm> terms, LocalDate today) {
        return terms.stream()
                .filter(term -> !term.getStartDate().isAfter(today))
                .reduce((before, after) -> after)
                .orElse(terms.getFirst());
    }
}
