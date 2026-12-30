package com.premis.domain.upload.controller;
/*
 * 1229_이관용_api/uploads/ 요청에 따른 조회 기능 구현
 */

import com.premis.domain.upload.dto.UploadBatchResponse;
import com.premis.domain.upload.dto.UploadErrorResponse;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.upload.service.UploadService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {
    private final UploadService uploadService;

    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @GetMapping
    public ApiResponse<PageResponse<UploadBatchResponse>> getUploads(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false)UploadType type,
            @RequestParam(required = false)UploadStatus status,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponse.ok(uploadService.getUploads(jwt, type, status, page));
    }

    @GetMapping("/{uploadId}/errors")
    public ApiResponse<List<UploadErrorResponse>> getErrors(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long uploadId) {
        return ApiResponse.ok(uploadService.getErrors(jwt, uploadId));
    }

}
