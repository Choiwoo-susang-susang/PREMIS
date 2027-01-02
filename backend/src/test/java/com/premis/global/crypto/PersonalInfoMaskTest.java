package com.premis.global.crypto;

/*
 * 0102_김주형_연락처·계좌 가림 테스트
 */

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PersonalInfoMaskTest {

    @Test
    @DisplayName("숫자는 뒤 4자리만 남기고 은행 이름과 하이픈은 그대로 둔다")
    void keepsLastFourDigits() {
        assertThat(PersonalInfoMask.mask("010-0000-1234")).isEqualTo("***-****-1234");
        assertThat(PersonalInfoMask.mask("우리은행 1002-000-123456")).isEqualTo("우리은행 ****-***-**3456");
    }

    @Test
    @DisplayName("숫자가 4자리 이하면 모두 가리고, 값이 없거나 확인 불가면 그대로 둔다")
    void shortOrEmpty() {
        assertThat(PersonalInfoMask.mask("1234")).isEqualTo("****");
        assertThat(PersonalInfoMask.mask(null)).isNull();
        assertThat(PersonalInfoMask.mask(EncryptedStringConverter.UNREADABLE))
                .isEqualTo(EncryptedStringConverter.UNREADABLE);
    }
}
