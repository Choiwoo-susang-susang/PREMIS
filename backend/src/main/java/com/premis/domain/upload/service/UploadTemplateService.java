package com.premis.domain.upload.service;

/*
 * 1230_이관용_요청 받은 엑셀 파일 양식 반환해주는 기능 구현
 */

import com.premis.domain.upload.entity.UploadType;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class UploadTemplateService {
    public Resource getTemplate(UploadType type) {
        Resource template = new ClassPathResource(
                "excel-templates/" + type.name() + ".xlsx"
        );

        if(!template.isReadable()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        return template;
    }
}
