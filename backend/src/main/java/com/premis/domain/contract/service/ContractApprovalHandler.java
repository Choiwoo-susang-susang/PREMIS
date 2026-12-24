package com.premis.domain.contract.service;


/*
 * 1223_백종민_계약 결재의 승인·반려·기각 결과를 계약에 반영하는 서비스 추가
 * 1224_백종민_신규 계약을 승인하면 계약을 시작하고 가상계좌번호를 주는 기능 추가
 */

import java.util.List;

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetHandler;
import com.premis.domain.contract.dto.ContractChangeLog;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.entity.ContractTermMgmtItem;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermMgmtItemRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.global.audit.AuditLogService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@Component
public class ContractApprovalHandler implements ApprovalTargetHandler {

    private final ContractRepository contractRepository;
    private final ContractTermRepository contractTermRepository;
    private final ContractTermMgmtItemRepository termMgmtItemRepository;
    private final ContractChangeRequestRepository changeRequestRepository;
    private final ContractChangeMgmtItemRepository changeMgmtItemRepository;
    private final ContractConditionService contractConditionService;
    private final VirtualAccountService virtualAccountService;
    private final AuditLogService auditLogService;

    public ContractApprovalHandler(ContractRepository contractRepository,
                                   ContractTermRepository contractTermRepository,
                                   ContractTermMgmtItemRepository termMgmtItemRepository,
                                   ContractChangeRequestRepository changeRequestRepository,
                                   ContractChangeMgmtItemRepository changeMgmtItemRepository,
                                   ContractConditionService contractConditionService,
                                   VirtualAccountService virtualAccountService,
                                   AuditLogService auditLogService) {
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
        this.termMgmtItemRepository = termMgmtItemRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.changeMgmtItemRepository = changeMgmtItemRepository;
        this.contractConditionService = contractConditionService;
        this.virtualAccountService = virtualAccountService;
        this.auditLogService = auditLogService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.CONTRACT_CHANGE;
    }

    @Override
    public void onApproved(Approval approval) {
        ContractChangeRequest change = findChange(approval);

        if(change.getChangeType() == ContractChangeType.NEW) {
            startContract(approval, change);
        } else {
            changeContract(approval, change);
        }
    }

    @Override
    public void onRejected(Approval approval) {
        closeNewContract(approval);
    }

    @Override
    public void onDismissed(Approval approval) {
        closeNewContract(approval);
    }

    private ContractChangeRequest findChange(Approval approval) {
        return changeRequestRepository.findByApprovalId(approval.getId())
                .orElseThrow(() -> new IllegalStateException("결재 " + approval.getId() + "번에 올린 계약 내용이 없습니다."));
    }

    // 신규: 첫 계약 조건을 만들고, 계약을 승인으로 바꾼 뒤 가상계좌번호를 준다.
    private void startContract(Approval approval, ContractChangeRequest change){
        Contract contract = findContract(approval);
        addTerm(change, contract.getUnitId());
        contract.changeApprovalStatus(approval.getStatus());
        virtualAccountService.assign(contract);
    }


    // 갱신·변경·정정: 이미 있는 계약 조건을 바꾼다. 가상계좌번호는 그대로다
    private void changeContract(Approval approval, ContractChangeRequest change) {
        ContractTerm baseTerm = findBaseTerm(change);
        saveLog(approval, change, baseTerm);
        applyToContract(change, baseTerm);
    }
    
    private ContractTerm findBaseTerm(ContractChangeRequest change) {
        return contractConditionService.findBaseTerm(change)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_TERM_CHANGED));
    }

    // 계약을 바꾸기 전에 남긴다. 바꾼 뒤에는 이전 임대료와 종료일을 알 수 없다
    private void saveLog(Approval approval, ContractChangeRequest change, ContractTerm baseTerm) {
        ContractChangeLog detail = new ContractChangeLog(baseTerm.getId(),
                contractConditionService.toCondition(baseTerm), contractConditionService.toCondition(change));
        auditLogService.save(approval.getApproverId(), "CONTRACT_" + change.getChangeType(),
                ContractChangeLog.TARGET_TYPE, change.getId(), detail);
    }

    private void applyToContract(ContractChangeRequest change, ContractTerm baseTerm) {
        switch (change.getChangeType()) {
            case RENEWAL -> addTerm(change, baseTerm.getUnitId());
            case CHANGE -> splitTerm(change, baseTerm);
            case CORRECTION -> correctTerm(change, baseTerm);
        }
    }

    // 갱신: 새 조건을 뒤에 붙인다
    private void addTerm(ContractChangeRequest change, Long unitId) {
        checkOverlap(change, unitId);
        ContractTerm saved = contractTermRepository.save(ContractTerm.from(change, unitId));
        saveMgmtItems(saved.getId(), change);
    }

    // 변경: 기존 조건을 새 시작일 전날까지로 줄이고 새 조건을 붙인다
    private void splitTerm(ContractChangeRequest change, ContractTerm baseTerm) {
        baseTerm.endBefore(change.getNewStart());
        // 줄인 종료일을 DB에 먼저 보낸다. 새 조건이 먼저 들어가면 DB의 기간 겹침 금지에 걸린다
        contractTermRepository.flush();
        addTerm(change, baseTerm.getUnitId());
    }

    // 정정: 기존 조건을 그 자리에서 고친다
    private void correctTerm(ContractChangeRequest change, ContractTerm baseTerm) {
        baseTerm.correct(change);
        termMgmtItemRepository.deleteByTermId(baseTerm.getId());
        saveMgmtItems(baseTerm.getId(), change);
    }

    private void checkOverlap(ContractChangeRequest change, Long unitId) {
        if (contractTermRepository.existsOverlap(unitId, change.getNewStart(), change.getNewEnd())) {
            throw new BusinessException(ErrorCode.CONTRACT_PERIOD_OVERLAP);
        }
    }

    private void saveMgmtItems(Long termId, ContractChangeRequest change) {
        List<ContractTermMgmtItem> items = changeMgmtItemRepository
                .findByChangeRequestIdOrderByItemIdAsc(change.getId()).stream()
                .map(item -> new ContractTermMgmtItem(termId, item.getItemId(), item.getAmount()))
                .toList();
        termMgmtItemRepository.saveAll(items);
    }

    // 신규만 계약 상태도 같이 바꾼다. 갱신·변경·정정은 결재만 끝나고 계약은 그대로다
    private void closeNewContract(Approval approval) {
        if (findChange(approval).getChangeType() == ContractChangeType.NEW) {
            findContract(approval).changeApprovalStatus(approval.getStatus());
        }
    }

    private Contract findContract(Approval approval) {
        return contractRepository.findById(approval.getContractId())
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));
    }

}

