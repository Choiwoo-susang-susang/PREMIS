package com.premis.domain.upload.entity;

/*
 * 1218_이관용_업로드 되는 파일의 종류를 정의 하는 enum 클래스 생성
 *
 */


public enum UploadType {
    DEPOSIT,    // 입금
    EXPENSE,    // 운영비
    LEGACY_CONTRACT,    //계약 대장
    LEGACY_PAYMENT;     //수납 대장

    public boolean isMigration() {
        return switch (this) {
            case DEPOSIT, EXPENSE -> false;
            case LEGACY_CONTRACT, LEGACY_PAYMENT -> true;
        };
    }
}
