package com.premis.domain.approval.controller;


/*
 * 1221_백종민_결재함 목록(API-59)·수신자 후보(API-88) 주소
 * 1222_백종민_결재 상세(API-60)·승인(API-61)·반려(API-62)·기각(API-100) 주소 추가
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

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.premis.domain.approval.dto.ApprovalApproveRequest;
import com.premis.domain.approval.dto.ApprovalDecisionRequest;
import com.premis.domain.approval.dto.ApprovalDetailResponse;

import jakarta.validation.Valid;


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

    @GetMapping("/approvals/{approvalId}")
    public ApiResponse<ApprovalDetailResponse> approval(@PathVariable Long approvalId) {
        return ApiResponse.ok(approvalService.getApproval(approvalId));
    }

    // 의견은 선택이라 본문 없이 불러도 된다
    @PostMapping("/approvals/{approvalId}/approve")
    public ApiResponse<ApprovalDetailResponse> approve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long approvalId,
            @RequestBody(required = false) ApprovalApproveRequest request) {
        String comment = request == null ? null : request.comment();
        return ApiResponse.ok(approvalService.approve(jwt, approvalId, comment));
    }

    @PostMapping("/approvals/{approvalId}/reject")
    public ApiResponse<ApprovalDetailResponse> reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long approvalId,
            @Valid @RequestBody ApprovalDecisionRequest request) {
        return ApiResponse.ok(approvalService.reject(jwt, approvalId, request.reason()));
    }

    @PostMapping("/approvals/{approvalId}/dismiss")
    public ApiResponse<ApprovalDetailResponse> dismiss(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long approvalId,
            @Valid @RequestBody ApprovalDecisionRequest request) {
        return ApiResponse.ok(approvalService.dismiss(jwt, approvalId, request.reason()));
    }
}
