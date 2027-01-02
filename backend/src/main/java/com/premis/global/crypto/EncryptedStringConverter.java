package com.premis.global.crypto;

/*
 * 0101_김주형_연락처·계좌를 DB에 저장할 때 암호화하고 읽을 때 푸는 변환기 생성
 * 0102_김주형_복호화에 실패하면 확인 불가로 표시하고, 그 값은 다시 저장하지 못하게 추가
 */

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// 저장 형식: Base64(IV 12바이트 + 암호문 + 위조 확인용 태그 16바이트)
@Component
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    // 복호화에 실패한 값 대신 화면에 보여 주는 글자
    public static final String UNREADABLE = "확인 불가";

    private static final Logger log = LoggerFactory.getLogger(EncryptedStringConverter.class);
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKey key;

    public EncryptedStringConverter(@Value("${premis.crypto.key}") String encodedKey) {
        this.key = toKey(encodedKey);
    }

    @Override
    public String convertToDatabaseColumn(String plain) {
        if (plain == null) {
            return null;
        }
        // 읽지 못한 값을 다시 저장하면 원래 암호문이 사라진다
        if (UNREADABLE.equals(plain)) {
            throw new IllegalArgumentException("확인 불가로 표시된 값은 저장할 수 없습니다.");
        }
        if (key == null) {
            throw new IllegalStateException("암호화 키(CRYPTO_KEY)가 설정되지 않았습니다.");
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] joined = ByteBuffer.allocate(IV_BYTES + encrypted.length).put(iv).put(encrypted).array();
            return Base64.getEncoder().encodeToString(joined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("개인정보를 암호화하지 못했습니다.", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String stored) {
        if (stored == null) {
            return null;
        }
        if (key == null) {
            log.error("암호화 키(CRYPTO_KEY)가 없어 개인정보를 복호화하지 못했습니다.");
            return UNREADABLE;
        }
        try {
            byte[] joined = Base64.getDecoder().decode(stored);
            // 앞 12바이트가 IV, 나머지는 암호문
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, joined, 0, IV_BYTES));
            byte[] plain = cipher.doFinal(joined, IV_BYTES, joined.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // 저장된 값은 로그에 남기지 않는다
            log.error("개인정보를 복호화하지 못했습니다. 원인: {}", e.getClass().getSimpleName());
            return UNREADABLE;
        }
    }

    private static SecretKey toKey(String encodedKey) {
        if (encodedKey.isBlank()) {
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encodedKey.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("암호화 키(CRYPTO_KEY)는 Base64 형식이어야 합니다.");
        }
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException("암호화 키(CRYPTO_KEY)는 32바이트여야 합니다.");
        }
        return new SecretKeySpec(bytes, "AES");
    }
}
