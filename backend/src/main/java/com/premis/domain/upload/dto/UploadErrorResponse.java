package com.premis.domain.upload.dto;

import com.premis.domain.upload.entity.UploadError;

public record UploadErrorResponse(
        String sheetName,
        int rowNo,
        String message) {

    public static UploadErrorResponse from(UploadError error) {
        return new UploadErrorResponse(
                error.getSheetName(),
                error.getRowNo(),
                error.getMessage()
        );
    }
}
