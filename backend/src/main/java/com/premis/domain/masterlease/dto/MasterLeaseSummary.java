package com.premis.domain.masterlease.dto;

/*
 * 1227_백종민_결재함 목록에 보여 줄 마스터리스의 건물 이름을 담는 조회 DTO 추가
 */

public record MasterLeaseSummary(Long approvalId, String buildingName) {
}