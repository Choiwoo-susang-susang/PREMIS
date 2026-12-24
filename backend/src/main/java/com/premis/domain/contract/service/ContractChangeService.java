package com.premis.domain.contract.service;

/*
 * 1222_백종민_계약 갱신·변경·정정 내용을 검사하고 결재를 올리는 서비스 추가
 * 1224_백종민_반려된 계약 결재를 고쳐서 다시 올리는 기능 추가
 */

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.domain.contract.dto.ContractChangeSubmitResponse;
import com.premis.domain.contract.dto.MgmtItemRequest;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;


@Service
public class ContractChangeService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ContractRepository contractRepository;
    private final ContractTermRepository contractTermRepository;
    private final MgmtFeeItemRepository mgmtFeeItemRepository;
    private final ContractChangeRequestRepository changeRequestRepository;
    private final ContractChangeMgmtItemRepository changeMgmtItemRepository;
    private final ApprovalSubmitService approvalSubmitService;

    public ContractChangeService(ContractRepository contractRepository,
                                 ContractTermRepository contractTermRepository,
                                 MgmtFeeItemRepository mgmtFeeItemRepository,
                                 ContractChangeRequestRepository changeRequestRepository,
                                 ContractChangeMgmtItemRepository changeMgmtItemRepository,
                                 ApprovalSubmitService approvalSubmitService) {
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
        this.mgmtFeeItemRepository = mgmtFeeItemRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.changeMgmtItemRepository = changeMgmtItemRepository;
        this.approvalSubmitService = approvalSubmitService;
    }


    // 결재, 상신, 이력, 상신 내용, 관리비를 한 묶음으로 저장한다. 계약은 아직 안바꿈 ㅇㅇ
    @Transactional
    public ContractChangeSubmitResponse submit(Jwt jwt, Long contractId, ContractChangeSubmitRequest request){
        checkRequest(contractId, request);
        Approval approval = approvalSubmitService.submit(
                jwt, ApprovalType.CONTRACT_CHANGE, contractId, request.assigneeId());
        saveChange(approval, request);
        return new ContractChangeSubmitResponse(approval.getId());
    }


    // 어느 계약인지는 반려된 결재를 따르고, 내용은 처음 올릴 때와 똑같이 검사한다
    @Transactional
    public Approval resubmit(Approval rejected, ContractChangeSubmitRequest request) {
        checkRequest(rejected.getContractId(), request);
        Approval approval = approvalSubmitService.resubmit(rejected, request.assigneeId());
        saveChange(approval, request);
        return approval;
    }

    private void checkRequest(Long contractId, ContractChangeSubmitRequest request) {
        LocalDate today = LocalDate.now(SEOUL);
        List<ContractTerm> terms = findOpenTerms(contractId, today);
        checkPeriod(request, terms, today);
        checkRentFree(request);
        checkMgmtItems(request.mgmtItems());
    }

    // 결재 1건에 올린 내용 1건과 관리비를 붙인다
    private void saveChange(Approval approval, ContractChangeSubmitRequest request) {
        ContractChangeRequest saved = changeRequestRepository.save(new ContractChangeRequest(
                approval.getId(), approval.getContractId(), request.changeType(),
                request.newStart(), request.newEnd(), request.newRent(),
                request.newRentFreeStart(), request.newRentFreeEnd(), approval.getRequesterId()));
        changeMgmtItemRepository.saveAll(request.mgmtItems().stream()
                .map(item -> new ContractChangeMgmtItem(saved.getId(), item.itemId(), item.amount()))
                .toList());
    }

    // 승인됐고 아직  끝나지 않은 계약의 조건 목록. 시작일순으로
    private List<ContractTerm> findOpenTerms(Long contractId, LocalDate today){
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(()-> new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));
        List<ContractTerm> terms = contractTermRepository.findByContractIdOrderByStartDateAsc(contractId);
        if(contract.getApprovalStatus() != ApprovalStatus.APPROVED || terms.isEmpty() || terms.getLast().getEndDate().isBefore(today)) {
            throw new BusinessException(ErrorCode.CONTRACT_NOT_ACTIVE);
        }

        return terms;
    }

    private void checkPeriod(ContractChangeSubmitRequest request, List<ContractTerm> terms, LocalDate today) {
        LocalDate start = request.newStart();
        LocalDate end = request.newEnd();
        if(!end.isAfter(start)) {
            throw new BusinessException(ErrorCode.INVALID_CONTRACT_PERIOD);
        }
        switch (request.changeType()){
            // 마지막 조건이 끝나느 다음날부터 이어진다
            case RENEWAL -> {
                if(!start.equals(terms.getLast().getEndDate().plusDays(1))){
                    throw new BusinessException(ErrorCode.INVALID_RENEWAL_START);
                }
            }
            // 이미 시작한 계약만, 기존 조건의 기간 중간에 있는 매월 1일부터
            case CHANGE -> {
                if(terms.getFirst().getStartDate().isAfter(today)) {
                    throw new BusinessException(ErrorCode.CONTRACT_NOT_ACTIVE);
                }
                boolean insideTerm = terms.stream().anyMatch(term ->
                        start.isAfter(term.getStartDate()) && !start.isAfter(term.getEndDate()));
                if (start.getDayOfMonth() != 1 || !insideTerm) {
                    throw new BusinessException(ErrorCode.INVALID_CHANGE_START);
                }
            }
            // 기간이 똑같은 기존 조건이 있어야 그 조건을 고칠 수 있다
            case CORRECTION -> {
                boolean samePeriod = terms.stream().anyMatch(term ->
                        start.equals(term.getStartDate()) && end.equals(term.getEndDate()));
                if (!samePeriod) {
                    throw new BusinessException(ErrorCode.CORRECTION_PERIOD_MISMATCH);
                }
            }
            // 신규는 계약 등록에서만 올린다
            case NEW -> throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    // 둘다 비우거나, 둘다 넣고 새 조건의 기간 안에 있어야한다.
    private void checkRentFree(ContractChangeSubmitRequest request) {
        LocalDate freeStart = request.newRentFreeStart();
        LocalDate freeEnd = request.newRentFreeEnd();
        if(freeStart == null && freeEnd == null) {
            return;
        }
        if (freeStart == null || freeEnd == null || freeEnd.isBefore(freeStart)
                || freeStart.isBefore(request.newStart()) || freeEnd.isAfter(request.newEnd())) {
            throw new BusinessException(ErrorCode.INVALID_RENT_FREE);
        }
    }

    // 같은 항목이 두 번 있거나 없는 항목이면 막는다
    private void checkMgmtItems(List<MgmtItemRequest> items) {
        Set<Long> itemIds = items.stream().map(MgmtItemRequest::itemId).collect(Collectors.toSet());
        if (itemIds.size() != items.size() || mgmtFeeItemRepository.countByIdIn(itemIds) != itemIds.size()) {
            throw new BusinessException(ErrorCode.INVALID_MGMT_ITEM);
        }
    }
}
