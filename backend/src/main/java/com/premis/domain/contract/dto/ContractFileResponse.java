package com.premis.domain.contract.dto;

/*
 * 1224_김주형_계약서 첨부 결과 응답 생성
 */

public record ContractFileResponse(Long contractId, String fileName, long size) {
}
