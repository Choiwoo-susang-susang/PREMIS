package com.premis.domain.contract.service;

/*
 * 1224_백종민_반려된 계약 결재의 고친 내용을 읽어 다시 올리는 서비스 추가
 */

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetResubmitter;
import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.global.common.RequestBodyReader;

import tools.jackson.databind.JsonNode;

@Component
public class ContractApprovalResubmitter implements ApprovalTargetResubmitter {

    private final RequestBodyReader requestBodyReader;
    private final ContractChangeService contractChangeService;

    public ContractApprovalResubmitter(RequestBodyReader requestBodyReader,
                                       ContractChangeService contractChangeService) {
        this.requestBodyReader = requestBodyReader;
        this.contractChangeService = contractChangeService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.CONTRACT_CHANGE;
    }

    // 갱신·변경·정정은 처음 올릴 때와 같은 본문을 받는다
    @Override
    public Approval resubmit(Approval rejected, JsonNode body) {
        return contractChangeService.resubmit(rejected,
                requestBodyReader.read(body, ContractChangeSubmitRequest.class));
    }
}