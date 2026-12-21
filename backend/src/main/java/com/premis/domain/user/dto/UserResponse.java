package com.premis.domain.user.dto;

/*
 * 1216_백종민_내 정보 조회 응답 모양 (사번·이름·이메일·역할)
 */

public record UserResponse(String username, String name, String email, String role) {
}