package com.premis.domain.noi.entity;
/*
* 1231_김암_NOI 변동 원인 종류를 구분하는 enum 구현
* */
public enum NoiDriverType {
    VACANCY, // 공실
    RENT_FREE, // 렌트 프리
    RENT_CHANGE, // 임대료 변경
    OTHER_INCOME, // 기타 수입
    EXPENSE  // 운영비
}
