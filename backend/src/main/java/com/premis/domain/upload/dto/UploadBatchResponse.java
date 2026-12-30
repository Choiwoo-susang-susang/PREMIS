package com.premis.domain.upload.dto;

/*
 * 1229_이관용_파일 응답 형태 정의
 */


import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;

import java.math.BigDecimal;
import java.time.Instant;

public record UploadBatchResponse (
        Long uploadId,
        UploadType type,
        String fileName,
        int totalRows,
        BigDecimal totalAmount,
        UploadStatus status,
        Instant createdAt) {

    public static UploadBatchResponse from(UploadBatch batch) {
        return new UploadBatchResponse(
                batch.getId(),
                batch.getType(),
                batch.getFileName(),
                batch.getTotalRows(),
                batch.getTotalAmount(),
                batch.getStatus(),
                batch.getCreatedAt());
    }
}
