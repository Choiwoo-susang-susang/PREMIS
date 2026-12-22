package com.premis.domain.approval.controller;


/*
 * 1221_백종민_결재함 목록(API-59)·수신자 후보(API-88) 주소
 */


import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.dto.ApproverResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;

@RestController
@RequestMapping("/api")
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService){
        this.approvalService = approvalService;
    }

    @GetMapping("/approvals")
    public ApiResponse<PageResponse<ApprovalResponse>> approvals(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ApprovalStatus status,
            @RequestParam(required = false) ApprovalType type,
            @RequestParam(required = false) String box,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponse.ok(approvalService.getApprovals(jwt, status, type, box, page));
    }

    @GetMapping("/approvers")
    public ApiResponse<List<ApproverResponse>> approvers() {
        return ApiResponse.ok(approvalService.getApprovers());
    }
}
