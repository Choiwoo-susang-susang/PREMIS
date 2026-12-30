package com.premis.domain.payment.entity;

/*
 * 1230_백종민_입금이 엑셀로 들어왔는지 예전 자료에서 옮겨 왔는지 구분하는 종류 추가
 */

public enum DepositSource {
    UPLOAD, // 엑셀 업로드
    LEGACY  // 예전 자료 이관
}