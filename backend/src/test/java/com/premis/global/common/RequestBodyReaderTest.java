package com.premis.global.common;

/*
 * 1224_백종민_요청 본문을 DTO로 바꾸고 틀린 값을 막는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class RequestBodyReaderTest {

    private record Sample(@NotNull(message = "시작일을 입력해 주세요.") LocalDate start) {
    }

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final RequestBodyReader reader = new RequestBodyReader(
            objectMapper, Validation.buildDefaultValidatorFactory().getValidator());

    // 본문이 맞으면 DTO로 바꿔 준다
    @Test
    void read_returnsDto_whenValid() {
        assertThat(read("{\"start\":\"2027-01-01\"}").start()).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    // 필수값이 없으면 어떤 항목이 빠졌는지 알 수 있다
    @Test
    void read_throwsViolation_whenRequiredMissing() {
        assertThatThrownBy(() -> read("{}"))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("start: 시작일을 입력해 주세요.");
    }

    // 날짜 자리에 글자가 오거나 본문이 비었거나 목록이면 400
    @Test
    void read_throwsInvalidInput_whenFormatWrong() {
        assertInvalidInput("{\"start\":\"내일\"}");
        assertInvalidInput("null");
        assertInvalidInput("[]");
    }

    private Sample read(String json) {
        return reader.read(objectMapper.readTree(json), Sample.class);
    }

    private void assertInvalidInput(String json) {
        assertThatThrownBy(() -> read(json))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
