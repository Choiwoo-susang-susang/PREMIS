package com.premis.domain.contract.service;

/*
 * 1224_백종민_반려된 계약 결재의 고친 내용을 읽어 다시 올리는 서비스 추가
 * 1229_백종민_반려된 결재가 신규 계약이면 계약 등록 쪽으로 넘기는 기능 추가
 */

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetResubmitter;
import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.domain.contract.dto.ContractResubmitRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.global.common.RequestBodyReader;

import tools.jackson.databind.JsonNode;

@Component
public class ContractApprovalResubmitter implements ApprovalTargetResubmitter {

    private final RequestBodyReader requestBodyReader;
    private final ContractChangeRequestRepository changeRequestRepository;
    private final ContractService contractService;
    private final ContractChangeService contractChangeService;

    public ContractApprovalResubmitter(RequestBodyReader requestBodyReader,
                                       ContractChangeRequestRepository changeRequestRepository,
                                       ContractService contractService,
                                       ContractChangeService contractChangeService) {
        this.requestBodyReader = requestBodyReader;
        this.changeRequestRepository = changeRequestRepository;
        this.contractService = contractService;
        this.contractChangeService = contractChangeService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.CONTRACT_CHANGE;
    }

    // 본문 모양이 신규와 갱신·변경·정정이 달라서, 반려된 결재가 무엇이었는지 먼저 본다
    @Override
    public Approval resubmit(Approval rejected, JsonNode body) {
        return isNewContract(rejected) ? resubmitNew(rejected, body) : resubmitChange(rejected, body);
    }

    private boolean isNewContract(Approval rejected) {
        return changeRequestRepository.findByApprovalId(rejected.getId())
                .orElseThrow(() -> new IllegalStateException("결재 " + rejected.getId() + "번에 올린 계약 내용이 없습니다."))
                .getChangeType() == ContractChangeType.NEW;
    }

    // 신규는 등록할 때의 본문에서 호실과 임차인을 뺀 것을 받는다
    private Approval resubmitNew(Approval rejected, JsonNode body) {
        return contractService.resubmit(rejected,
                requestBodyReader.read(body, ContractResubmitRequest.class));
    }

    // 갱신·변경·정정은 처음 올릴 때와 같은 본문을 받는다
    private Approval resubmitChange(Approval rejected, JsonNode body) {
        return contractChangeService.resubmit(rejected,
                requestBodyReader.read(body, ContractChangeSubmitRequest.class));
    }
}