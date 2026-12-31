package com.premis.domain.payment.dto;

/*
 * 1230_백종민_입금에 연결할 청구를 찾을 때 쓰는 검색 조건을 받는 요청 DTO 추가
 */

// 비운 조건은 검사하지 않는다
public record PaymentCandidateCondition(
        String virtualAccountNo,
        Long buildingId,
        String unitNo,
        String companyName
) {

    public boolean isEmpty() {
        return buildingId == null && isBlank(virtualAccountNo) && isBlank(unitNo) && isBlank(companyName);
    }

    private boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}