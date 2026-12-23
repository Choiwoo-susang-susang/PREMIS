package com.premis.domain.contract.service;

/*
 * 1223_백종민_결재가 바꾸려는 기존 조건을 찾고 관리비까지 묶어 주는 서비스 추가
 */

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.contract.dto.ContractCondition;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractTermMgmtItemRepository;
import com.premis.domain.contract.repository.ContractTermRepository;

@Service
@Transactional(readOnly = true)
public class ContractConditionService {

    private final ContractTermRepository contractTermRepository;
    private final ContractTermMgmtItemRepository termMgmtItemRepository;
    private final ContractChangeMgmtItemRepository changeMgmtItemRepository;

    public ContractConditionService(ContractTermRepository contractTermRepository,
                                    ContractTermMgmtItemRepository termMgmtItemRepository,
                                    ContractChangeMgmtItemRepository changeMgmtItemRepository) {
        this.contractTermRepository = contractTermRepository;
        this.termMgmtItemRepository = termMgmtItemRepository;
        this.changeMgmtItemRepository = changeMgmtItemRepository;
    }

    // 결재가 바꾸려는 기존 조건. 신규이거나 그사이 조건이 바뀌었으면 없다
    public Optional<ContractTerm> findBaseTerm(ContractChangeRequest change) {
        return contractTermRepository.findByContractIdOrderByStartDateAsc(change.getContractId()).stream()
                .filter(change::isBasedOn)
                .findFirst();
    }

    public ContractCondition toCondition(ContractTerm term) {
        return ContractCondition.of(term, termMgmtItemRepository.findAmounts(term.getId()));
    }

    public ContractCondition toCondition(ContractChangeRequest change) {
        return ContractCondition.of(change, changeMgmtItemRepository.findAmounts(change.getId()));
    }


}

