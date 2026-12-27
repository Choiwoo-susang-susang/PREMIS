package com.premis.domain.masterlease.service;

/*
 * 1227_백종민_반려된 마스터리스 결재의 고친 내용을 읽어 다시 올리는 서비스 추가
 */

import org.springframework.stereotype.Component;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalTargetResubmitter;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.global.common.RequestBodyReader;

import tools.jackson.databind.JsonNode;

@Component
public class MasterLeaseApprovalResubmitter implements ApprovalTargetResubmitter {

    private final RequestBodyReader requestBodyReader;
    private final MasterLeaseService masterLeaseService;

    public MasterLeaseApprovalResubmitter(RequestBodyReader requestBodyReader, MasterLeaseService masterLeaseService) {
        this.requestBodyReader = requestBodyReader;
        this.masterLeaseService = masterLeaseService;
    }

    @Override
    public ApprovalType type() {
        return ApprovalType.MASTER_LEASE;
    }

    // 처음 등록할 때와 같은 본문을 받는다
    @Override
    public Approval resubmit(Approval rejected, JsonNode body) {
        return masterLeaseService.resubmit(rejected, requestBodyReader.read(body, MasterLeaseCreateRequest.class));
    }
}