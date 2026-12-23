package com.premis.global.exception;

/*
 * 1217_김주형_공통·건물·호실 오류 코드 추가
 * 1222_김주형_호실 자동 생성 값 누락 오류 코드 추가
 * 1222_백종민_결재 오류 코드 추가
 * 1222_김주형_임차인 오류 코드 추가
 */

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    // 건물 관리 오류 코드
    INVALID_INPUT(HttpStatus.BAD_REQUEST,  "입력값을 확인해 주세요."),
    DATA_CONFLICT(HttpStatus.CONFLICT,  "이미 등록된 값이거나 연결된 데이터가 있어 처리할 수 없습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR,  "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),

    OWNER_NOT_FOUND(HttpStatus.NOT_FOUND,  "소유주를 찾을 수 없습니다."),
    BUILDING_NOT_FOUND(HttpStatus.NOT_FOUND,  "해당 건물을 찾을 수 없습니다."),
    UNIT_NOT_FOUND(HttpStatus.NOT_FOUND,  "해당 호실을 찾을 수 없습니다."),
    INVALID_FLOOR(HttpStatus.BAD_REQUEST,  "0층은 입력할 수 없습니다. 지하는 -1부터 입력해 주세요."),
    INCOMPLETE_UNIT_INPUT(HttpStatus.BAD_REQUEST, "층수, 층당 호실 수, 호실 면적은 함께 입력해 주세요."),
    DUPLICATE_UNIT_NO(HttpStatus.CONFLICT,  "같은 건물에 이미 있는 호실 번호입니다."),
    UNIT_HAS_CONTRACT(HttpStatus.CONFLICT,  "진행 중이거나 시작 전인 계약이 있어 사용을 중지할 수 없습니다."),

    // 임차인 오류 코드
    TENANT_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 임차인을 찾을 수 없습니다."),
    DUPLICATE_BIZ_NO(HttpStatus.CONFLICT, "이미 등록된 사업자번호입니다."),
    TENANT_HAS_CONTRACT(HttpStatus.CONFLICT, "승인 대기 중이거나 끝나지 않은 계약이 있어 사용을 중지할 수 없습니다."),

    //결재 오류 코드
    APPROVAL_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 결재를 찾을 수 없습니다."),
    NOT_APPROVAL_ASSIGNEE(HttpStatus.FORBIDDEN, "결재 수신자만 처리할 수 있습니다."),
    APPROVAL_ALREADY_DECIDED(HttpStatus.CONFLICT, "이미 처리된 결재입니다."),
    REPORT_DISMISS_NOT_ALLOWED(HttpStatus.CONFLICT, "월간 보고서 결재는 기각할 수 없습니다. 반려로 처리해 주세요.");


    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
