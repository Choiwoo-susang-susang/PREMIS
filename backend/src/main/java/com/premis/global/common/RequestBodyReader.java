package com.premis.global.common;
/*
 * 1224_백종민_요청 본문을 원하는 DTO로 바꾸고 입력값을 검사하는 공통 기능 추가
 */

import java.util.Set;

import org.springframework.stereotype.Component;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class RequestBodyReader {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public RequestBodyReader(ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    // 컨트롤러의 @Valid @RequestBody와 같은일을 한다
    public<T> T read(JsonNode body, Class<T> type) {
        T request = convert(body, type);
        checkValues(request);
        return request;

    }

    // 날짜 자리에 글자가 오거나 본문이 비어있으면 400
    private <T> T convert(JsonNode body, Class<T> type) {
        if(!body.isObject()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        try {
            return objectMapper.treeToValue(body, type);
        } catch (JacksonException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    // DTO에 붙인 @NotNull 같은 규칙을 검사한다
    private <T> void checkValues(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

}
