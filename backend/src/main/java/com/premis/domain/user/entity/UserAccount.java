package com.premis.domain.user.entity;

/*
 * 1217_백종민_Keycloak 계정과 연결된 MIS 사용자 (app.user_account)
 */



import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "user_account", schema = "app")
public class UserAccount {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "keycloak_sub", nullable = false)
    private String keycloakSub;

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "role")
    private String role;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    // 처음 로그인한 사람의 행 만듦
    public static UserAccount create(String keycloakSub, String username, String name, String email, String role, OffsetDateTime loginAt){
        UserAccount user = new UserAccount();
        user.keycloakSub = keycloakSub;
        user.active = true;
        user.createdAt = OffsetDateTime.now();
        user.updateFromToken(username, name, email, role, loginAt);
        return user;
    }

    public void updateFromToken(String username, String name, String email, String role, OffsetDateTime loginAt){

        this.username = username;
        this.name = name;
        this.email = email;
        this.role = role;
        this.lastLoginAt = loginAt;
        this.updatedAt = OffsetDateTime.now();
    }

}
