package com.premis.global.security;


/*
 * 1217_이관용_역할을 정의 하는 enum 클래스 생성
 */


import org.springframework.security.core.authority.SimpleGrantedAuthority;

public enum Role {
    EXECUTIVE,
    ADMIN,
    PM,
    ACCOUNTANT;

    public static boolean isPremisRole(String name) {
        for (Role role : values()) {

            if (role.name().equals(name)) {
                return true;
            }
        }

        return false;
    }

    public SimpleGrantedAuthority authority() {
        return new SimpleGrantedAuthority("ROLE_"+ name());
    }

}
