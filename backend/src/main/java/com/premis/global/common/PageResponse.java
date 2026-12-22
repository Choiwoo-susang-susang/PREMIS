package com.premis.global.common;

/*
 * 1221_백종민_목록 API 공통 페이지 응답 (내용·현재 쪽·전체 건수)
 *
 */


import java.util.List;
import org.springframework.data.domain.Page;

// page를 그대로 응답에 넣으면 실행할때 PageImpl을 그대로 내보내지말라고 경고가 나옴.
// 그래서 화면에 필요한 다섯값만 담은 record새ㅇ성 다른 목록 API도 같이 쓰도록 하셈!
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
