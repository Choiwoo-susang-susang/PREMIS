package com.premis.domain.approval.service;

/*
 * 1224_백종민_반려된 결재를 종류에 맞게 다시 올리는 서비스 추가
 */

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.approval.dto.ApprovalResubmitResponse;
import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalType;

import tools.jackson.databind.JsonNode;

@Service
public class ApprovalResubmitService {

    private final ApprovalSubmitService approvalSubmitService;
    private final Map<ApprovalType, ApprovalTargetResubmitter> resubmitters;

    public ApprovalResubmitService(ApprovalSubmitService approvalSubmitService,
                                   List<ApprovalTargetResubmitter> resubmitters) {
        this.approvalSubmitService = approvalSubmitService;
        this.resubmitters = resubmitters.stream()
                .collect(Collectors.toMap(ApprovalTargetResubmitter::type, Function.identity()));
    }

    // 확인부터 저장까지 한 묶음이다. 중간에 실패하면 아무것도 남지 않는다
    @Transactional
    public ApprovalResubmitResponse resubmit(Jwt jwt, Long approvalId, JsonNode body) {
        Approval rejected = approvalSubmitService.findResubmittable(jwt, approvalId);
        Approval resubmitted = findResubmitter(rejected.getType()).resubmit(rejected, body);
        return new ApprovalResubmitResponse(resubmitted.getId());
    }

    private ApprovalTargetResubmitter findResubmitter(ApprovalType type) {
        ApprovalTargetResubmitter resubmitter = resubmitters.get(type);
        if (resubmitter == null) {
            throw new IllegalStateException(type + " 재상신은 아직 만들지 않았습니다.");
        }
        return resubmitter;
    }
}
