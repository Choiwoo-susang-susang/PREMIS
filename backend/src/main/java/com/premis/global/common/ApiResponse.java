package com.premis.global.common;

/*
 * 1216_백종민 생성
 */
public record ApiResponse<T>(boolean success, T data, String message){

    public static <T> ApiResponse<T> ok(T data){
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> fail(String message) {
        return new ApiResponse<>(false, null, message);
    }
}