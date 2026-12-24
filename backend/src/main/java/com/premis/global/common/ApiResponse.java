package com.premis.global.common;

/*
 * 1216_백종민 생성
 * 1217_김주형_입력 오류 항목을 함께 보내는 실패 응답 추가
 */
public record ApiResponse<T>(boolean success, T data, String message){

    public static <T> ApiResponse<T> ok(T data){
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> fail(String message) {
        return new ApiResponse<>(false, null, message);
    }

    // 어떤 항목이 잘못되었는지 알려주는 실패 응답
    public static <T> ApiResponse<T> fail(T data, String message) {
        return new ApiResponse<>(false, data, message);
    }
}