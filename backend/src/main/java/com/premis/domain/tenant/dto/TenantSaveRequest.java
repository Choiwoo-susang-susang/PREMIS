package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 등록·수정 요청 생성
 */

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 연락처·계좌는 암호화 기능이 생기면 추가한다
public record TenantSaveRequest(
        @NotBlank(message = "상호를 입력해 주세요.")
        @Size(max = 100, message = "상호는 100자까지 입력할 수 있습니다.")
        String companyName,

        @Size(max = 50, message = "대표자는 50자까지 입력할 수 있습니다.")
        String representative,

        // 비워도 된다
        @Pattern(regexp = "^$|^[0-9]{3}-[0-9]{2}-[0-9]{5}$", message = "사업자번호는 000-00-00000 형식으로 입력해 주세요.")
        String bizNo
) {
}
