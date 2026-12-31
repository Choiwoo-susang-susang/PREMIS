package com.premis.global.exception;

/*
 * 1217_김주형_공통·건물·호실 오류 코드 추가
 * 1222_김주형_호실 자동 생성 값 누락 오류 코드 추가
 * 1222_백종민_결재 오류 코드 추가
 * 1222_백종민_결재 올릴 때 쓰는 오류 코드 10개 추가
 * 1222_김주형_임차인 오류 코드 추가
 * 1223_백종민_결재 승인시 쓰이는 계약 오류코드 추가
 * 1223_이관용_전표 오류 코드 추가
 * 1223_백종민_반려된 결재를 다시 올릴 때 쓰는 오류 코드 4개 추가
 * 1224_김암_NOI 조회 및 월마감 관련 오류 코드 추가
 * 1225_백종민_알림함 관련 오류코드 추가
 * 1229_김암_월마감 오류 코드 추가
 * 1230_김주형_배치 실행 오류 코드 추가
 * 1230_김주형_청구 조회 오류 코드 추가
 * 1230_김암_실행중 배치 오류 코드 추가
 * 1230_백종민_없는 입금을 찾을 때 쓰는 오류 코드 추가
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

    //엑셀 업로드 오류 코드
    UPLOAD_NOT_FOUND(HttpStatus.NOT_FOUND,"해당 업로드 이력을 찾을 수 없습니다."),

    //청구 전표 오류 코드
    INVALID_JOURNAL_AMOUNT(HttpStatus.BAD_REQUEST, "전표 금액은 0보다 커야 합니다."),
    JOURNAL_NOT_BALANCED(HttpStatus.INTERNAL_SERVER_ERROR, "전표의 차변과 대변 합계가 맞지 않아 처리를 취소했습니다."),
    ACCOUNT_CODE_NOT_FOUND(HttpStatus.INTERNAL_SERVER_ERROR, "전표에 쓸 계정과목이 등록되어 있지 않습니다."),
    JOURNAL_ENTRY_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 전표를 찾을 수 없습니다."),

    // 임차인 오류 코드
    TENANT_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 임차인을 찾을 수 없습니다."),
    DUPLICATE_BIZ_NO(HttpStatus.CONFLICT, "이미 등록된 사업자번호입니다."),
    TENANT_HAS_CONTRACT(HttpStatus.CONFLICT, "승인 대기 중이거나 끝나지 않은 계약이 있어 사용을 중지할 수 없습니다."),

    //결재 오류 코드
    APPROVAL_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 결재를 찾을 수 없습니다."),
    NOT_APPROVAL_ASSIGNEE(HttpStatus.FORBIDDEN, "결재 수신자만 처리할 수 있습니다."),
    APPROVAL_ALREADY_DECIDED(HttpStatus.CONFLICT, "이미 처리된 결재입니다."),
    REPORT_DISMISS_NOT_ALLOWED(HttpStatus.CONFLICT, "월간 보고서 결재는 기각할 수 없습니다. 반려로 처리해 주세요."),

    // 상신 오류 코드
    INVALID_ASSIGNEE(HttpStatus.BAD_REQUEST, "수신자는 사용 중인 경영진만 지정할 수 있습니다."),
    APPROVAL_IN_PROGRESS(HttpStatus.CONFLICT, "이미 결재 중입니다. 처리된 뒤 다시 상신해 주세요."),
    CONTRACT_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 계약을 찾을 수 없습니다."),
    CONTRACT_NOT_ACTIVE(HttpStatus.CONFLICT, "승인되어 진행 중인 계약만 상신할 수 있습니다."),
    INVALID_CONTRACT_PERIOD(HttpStatus.BAD_REQUEST, "종료일은 시작일보다 뒤여야 합니다."),
    INVALID_RENEWAL_START(HttpStatus.BAD_REQUEST, "갱신 시작일은 지금 계약 종료일의 다음 날이어야 합니다."),
    INVALID_CHANGE_START(HttpStatus.BAD_REQUEST, "조건 변경은 계약 기간 안의 매월 1일부터 적용할 수 있습니다."),
    CORRECTION_PERIOD_MISMATCH(HttpStatus.BAD_REQUEST, "정정은 시작일과 종료일이 기존 조건과 같아야 합니다."),
    INVALID_RENT_FREE(HttpStatus.BAD_REQUEST, "렌트프리는 시작일과 종료일을 함께, 새 조건의 기간 안에서 입력해 주세요."),
    INVALID_MGMT_ITEM(HttpStatus.BAD_REQUEST, "관리비 항목이 없는 항목이거나 두 번 들어 있습니다."),

    // 계약 등록 오류 코드
    UNIT_INACTIVE(HttpStatus.CONFLICT, "사용 중지된 건물이나 호실에는 계약을 등록할 수 없습니다."),
    TENANT_INACTIVE(HttpStatus.CONFLICT, "사용 중지된 임차인으로는 계약을 등록할 수 없습니다."),

    // 계약서 파일 오류 코드
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, "PDF, JPG, PNG 파일만 첨부할 수 있습니다."),
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST, "파일은 20MB까지 첨부할 수 있습니다."),
    CONTRACT_FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "첨부된 계약서가 없습니다."),

    // 마스터리스 오류 코드
    MASTER_LEASE_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 마스터리스를 찾을 수 없습니다."),
    BUILDING_INACTIVE(HttpStatus.CONFLICT, "사용 중지된 건물에는 마스터리스를 등록할 수 없습니다."),
    MASTER_LEASE_PENDING(HttpStatus.CONFLICT, "이 건물에 승인 대기 중인 마스터리스가 있습니다."),
    MASTER_LEASE_OVERLAP(HttpStatus.CONFLICT, "이 건물에 기간이 겹치는 마스터리스가 있습니다."),
    MASTER_LEASE_DISMISSED(HttpStatus.CONFLICT, "기각된 마스터리스에는 계약서를 첨부할 수 없습니다."),

    // 계약 승인 반영 오류 코드
    CONTRACT_PERIOD_OVERLAP(HttpStatus.CONFLICT, "같은 호실에 기간이 겹치는 계약이 있습니다."),
    CONTRACT_TERM_CHANGED(HttpStatus.CONFLICT, "결재를 올린 뒤 기존 계약 조건이 바뀌어 승인할 수 없습니다. 반려한 뒤 다시 올려야 합니다."),

    // 재상신 오류 코드
    NOT_APPROVAL_REQUESTER(HttpStatus.FORBIDDEN, "결재를 올린 사람만 다시 올릴 수 있습니다."),
    APPROVAL_NOT_REJECTED(HttpStatus.CONFLICT, "반려된 결재만 다시 올릴 수 있습니다."),
    APPROVAL_DISMISSED(HttpStatus.CONFLICT, "기각된 결재는 다시 올릴 수 없습니다. 새로 등록해 주세요."),
    APPROVAL_ALREADY_RESUBMITTED(HttpStatus.CONFLICT, "이미 다시 올린 결재입니다."),

    // 알림 오류 코드
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다."),
    NOT_NOTIFICATION_RECIPIENT(HttpStatus.FORBIDDEN, "본인이 받은 알림만 읽음으로 바꿀 수 있습니다."),

    // 입금 오류 코드
    DEPOSIT_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 입금을 찾을 수 없습니다."),

    // 청구 오류 코드
    INVOICE_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 청구를 찾을 수 없습니다."),

    // 배치 실행 오류 코드
    BATCH_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "아직 직접 실행할 수 없는 배치입니다."),
    BATCH_RUN_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 배치 실행 이력을 찾을 수 없습니다."),

    // NOI 및 월마감 오류 코드
    INVALID_MONTH_RANGE(HttpStatus.BAD_REQUEST, "시작 월은 종료 월보다 늦을 수 없습니다."),
    KPI_NOT_CALCULATED(HttpStatus.CONFLICT, "KPI가 계산되지 않은 건물이 있어 월마감을 확정할 수 없습니다."),
    MONTH_CLOSE_BATCH_NOT_SUCCEEDED(HttpStatus.CONFLICT, "월마감 집계가 정상적으로 끝나지 않아 확정할 수 없습니다. 다시 집계해 주세요."),
    MONTH_CLOSE_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 월의 마감 정보를 찾을 수 없습니다."),
    MONTH_ALREADY_LOCKED(HttpStatus.CONFLICT, "해당 월은 이미 마감이 확정되었습니다."),
    MONTH_NOT_LOCKED(HttpStatus.CONFLICT, "마감이 확정된 월만 마감을 취소할 수 있습니다."),
    BATCH_ALREADY_RUNNING(HttpStatus.CONFLICT, "이미 실행중인 배치가 있습니다. 끝난 뒤 다시 시도해 주세요."),
    MONTH_CLOSE_LOCKED(HttpStatus.CONFLICT, "마감이 확정된 월의 KPI는 변경할 수 없습니다.");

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
