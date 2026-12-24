package com.premis.global.exception;

/*
 * 1217_김주형_예외를 공통 응답으로 바꾸는 처리 생성
 * 1224_백종민_본문을 직접 검사했을 때 틀린 항목을 알려 주는 처리 추가
 * 1224_김주형_파일 크기 초과 처리 추가
 */

import com.premis.global.common.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.ConstraintViolationException;


@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        return toResponse(e.getErrorCode());
    }

    // 입력값 검사 실패: 어떤 항목이 왜틀렸는지 data에 담는다
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(MethodArgumentNotValidException e) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ErrorCode code = ErrorCode.INVALID_INPUT;
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(fieldErrors, code.getMessage()));
    }

    // RequestBodyReader로 검사했을 때도 위와 같은 모양으로 응답한다
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleViolation(ConstraintViolationException e) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        e.getConstraintViolations()
                .forEach(error -> fieldErrors.putIfAbsent(error.getPropertyPath().toString(), error.getMessage()));
        ErrorCode code = ErrorCode.INVALID_INPUT;
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(fieldErrors, code.getMessage()));
    }

    // 숫자 자리에 글자를 보내거나 페이지 크기가 범위를 벗어나는 등 형식이 틀린 요청
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            HandlerMethodValidationException.class})
    public ResponseEntity<ApiResponse<Void>> handleBadFormat(Exception e) {
        return toResponse(ErrorCode.INVALID_INPUT);
    }

    // 크기 제한은 application.yml의 multipart 설정이 정한다
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleTooLargeFile(MaxUploadSizeExceededException e) {
        return toResponse(ErrorCode.FILE_TOO_LARGE);
    }

    //두 사람이 동시에 같은 값을 저장하면 DB제약이 마지막으로 막는다
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataConflict(DataIntegrityViolationException e) {
        log.warn("DB 제약 위반", e);
        return toResponse(ErrorCode.DATA_CONFLICT);
    }

    // 권한 예외는 여기서 처리하지 않고 SecurityErrorHandler에서 403으로 응답하게 한다
    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException e) {
        throw e;
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleOthers(Exception e) {
        // 없는 주소(404), 지원하지 않는 메서드(405)처럼 Spring이 상태를 정한 예외는 그 상태를 그대로 쓴다
        // 메시지는 Spring의 영어 문장 대신 한국어로 보낸다
        if (e instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String message = switch (status.value()) {
                case 404 -> "요청한 주소를 찾을 수 없습니다.";
                case 405 -> "지원하지 않는 요청 방식입니다.";
                default -> "요청을 처리할 수 없습니다.";
            };
            return ResponseEntity.status(status).body(ApiResponse.fail(message));
        }
        log.error("처리하지 못한 예외", e);
        return toResponse(ErrorCode.INTERNAL_ERROR);
    }

    private ResponseEntity<ApiResponse<Void>> toResponse(ErrorCode code) {
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(code.getMessage()));
    }
}
