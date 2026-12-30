package com.premis.domain.upload.controller;

/*
 * 1230_이관용_요청 받은 엑셀 파일 양식 반환해주는 기능 구현
 */

import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.upload.service.UploadTemplateService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
public class UploadTemplateController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final UploadTemplateService templateService;

    public UploadTemplateController(UploadTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping("/api/upload-templates/{type}")
    public ResponseEntity<Resource> downloadTemplate(@PathVariable UploadType type) {
        Resource template =templateService.getTemplate(type);

        String fileName = switch (type) {
            case DEPOSIT ->  "입금.xlsx";
            case EXPENSE ->  "운영비.xlsx";
            case LEGACY_CONTRACT ->  "계약대장.xlsx";
            case LEGACY_PAYMENT ->  "수납대장.xlsx";
        };

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8).build();

        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(template);
    }

}
