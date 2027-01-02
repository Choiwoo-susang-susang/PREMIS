package com.premis.global.crypto;

/*
 * 0102_김주형_개인정보 암호화·복호화 테스트
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class EncryptedStringConverterTest {

    private static final String PHONE = "010-0000-1234";

    private final EncryptedStringConverter converter = new EncryptedStringConverter(key(1));

    @Test
    @DisplayName("암호화한 값을 다시 풀면 원래 값이 된다")
    void encryptAndDecrypt() {
        String stored = converter.convertToDatabaseColumn("우리은행 1002-000-123456");

        assertThat(stored).doesNotContain("1002", "우리은행");
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("우리은행 1002-000-123456");
    }

    @Test
    @DisplayName("같은 값도 저장할 때마다 암호문이 다르다")
    void differentEveryTime() {
        assertThat(converter.convertToDatabaseColumn(PHONE))
                .isNotEqualTo(converter.convertToDatabaseColumn(PHONE));
    }

    @Test
    @DisplayName("값이 없으면 그대로 null이다")
    void nullStaysNull() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    @DisplayName("키가 다르거나 값이 바뀌었으면 확인 불가로 표시한다")
    void unreadable() {
        String stored = converter.convertToDatabaseColumn(PHONE);
        byte[] changed = Base64.getDecoder().decode(stored);
        changed[changed.length - 1] ^= 1;

        assertThat(new EncryptedStringConverter(key(2)).convertToEntityAttribute(stored))
                .isEqualTo(EncryptedStringConverter.UNREADABLE);
        assertThat(converter.convertToEntityAttribute(Base64.getEncoder().encodeToString(changed)))
                .isEqualTo(EncryptedStringConverter.UNREADABLE);
        // 암호화하지 않은 글자, 너무 짧은 값
        assertThat(converter.convertToEntityAttribute(PHONE)).isEqualTo(EncryptedStringConverter.UNREADABLE);
        assertThat(converter.convertToEntityAttribute("AAAA")).isEqualTo(EncryptedStringConverter.UNREADABLE);
        assertThat(converter.convertToEntityAttribute("")).isEqualTo(EncryptedStringConverter.UNREADABLE);
    }

    @Test
    @DisplayName("확인 불가로 표시된 값은 다시 저장하지 않는다")
    void unreadableIsNotSaved() {
        assertThatThrownBy(() -> converter.convertToDatabaseColumn(EncryptedStringConverter.UNREADABLE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("키가 없으면 저장하지 않고, 읽을 때는 확인 불가로 표시한다")
    void withoutKey() {
        EncryptedStringConverter noKey = new EncryptedStringConverter("");

        assertThatThrownBy(() -> noKey.convertToDatabaseColumn(PHONE)).isInstanceOf(IllegalStateException.class);
        assertThat(noKey.convertToEntityAttribute(converter.convertToDatabaseColumn(PHONE)))
                .isEqualTo(EncryptedStringConverter.UNREADABLE);
    }

    @Test
    @DisplayName("키의 형식이나 길이가 틀리면 서버가 켜지지 않는다")
    void wrongKey() {
        assertThatThrownBy(() -> new EncryptedStringConverter("짧은 키")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EncryptedStringConverter("AAAA")).isInstanceOf(IllegalStateException.class);
    }

    private static String key(int fill) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) fill);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
