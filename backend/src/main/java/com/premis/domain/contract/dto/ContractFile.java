package com.premis.domain.contract.dto;

/*
 * 1224_김주형_다운로드할 계약서 파일 정보 생성
 */

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

public record ContractFile(String fileName, MediaType mediaType, Resource resource) {
}
