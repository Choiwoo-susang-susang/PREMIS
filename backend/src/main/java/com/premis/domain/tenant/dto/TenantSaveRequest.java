package com.premis.domain.tenant.dto;

/*
 * 1222_김주형_임차인 등록·수정 요청 생성
 * 0102_김주형_연락처·계좌 추가
 */

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 수정할 때 연락처·계좌를 보내지 않으면(null) 기존 값을 유지하고, 빈 글자를 보내면 지운다
public record TenantSaveRequest(
        @NotBlank(message = "상호를 입력해 주세요.")
        @Size(max = 100, message = "상호는 100자까지 입력할 수 있습니다.")
        String companyName,

        @Size(max = 50, message = "대표자는 50자까지 입력할 수 있습니다.")
        String representative,

        // 비워도 된다
        @Pattern(regexp = "^$|^[0-9]{3}-[0-9]{2}-[0-9]{5}$", message = "사업자번호는 000-00-00000 형식으로 입력해 주세요.")
        String bizNo,

        @Pattern(regexp = "^$|^[0-9]{2,4}(-[0-9]{3,4})?-[0-9]{4}$", message = "연락처는 010-0000-0000 형식으로 입력해 주세요.")
        String phone,

        // 가려진 값(****)이나 확인 불가가 그대로 돌아와 원래 계좌를 덮어쓰지 않게 막는다
        @Size(max = 50, message = "계좌는 50자까지 입력할 수 있습니다.")
        @Pattern(regexp = "^(?!\\s*확인 불가\\s*$)[^*]*$", message = "가려진 계좌는 저장할 수 없습니다. 계좌를 다시 입력해 주세요.")
        String account
) {
}
