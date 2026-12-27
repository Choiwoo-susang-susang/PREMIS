package com.premis.domain.contract.service;

/*
 * 1227_김주형_계약 목록 조회 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractResponse;
import com.premis.domain.contract.dto.ContractRow;
import com.premis.domain.contract.dto.ContractSearchCondition;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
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

    public ContractQueryService(ContractRepository contractRepository,
                                ContractTermRepository contractTermRepository) {
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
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
