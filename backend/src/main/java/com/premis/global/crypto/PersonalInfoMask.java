package com.premis.global.crypto;

/*
 * 0102_김주형_연락처·계좌를 뒤 4자리만 남기고 가리는 기능 생성
 */

public final class PersonalInfoMask {

    private static final int VISIBLE_DIGITS = 4;

    private PersonalInfoMask() {
    }

    // 010-0000-1234 → ***-****-1234. 은행 이름과 하이픈은 그대로 두고, 숫자가 4자리 이하면 모두 가린다
    public static String mask(String value) {
        if (value == null) {
            return null;
        }
        long digits = value.chars().filter(Character::isDigit).count();
        long toHide = digits <= VISIBLE_DIGITS ? digits : digits - VISIBLE_DIGITS;
        StringBuilder masked = new StringBuilder();
        for (char c : value.toCharArray()) {
            if (Character.isDigit(c) && toHide > 0) {
                masked.append('*');
                toHide--;
            } else {
                masked.append(c);
            }
        }
        return masked.toString();
    }
}
