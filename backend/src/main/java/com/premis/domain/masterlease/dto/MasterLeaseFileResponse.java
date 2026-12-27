package com.premis.domain.masterlease.dto;

/*
 * 1227_김주형_마스터리스 계약서 첨부 결과 응답 생성
 */

public record MasterLeaseFileResponse(Long masterLeaseId, String fileName, long size) {
}
