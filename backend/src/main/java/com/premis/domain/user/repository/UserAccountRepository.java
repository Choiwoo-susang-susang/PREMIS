package com.premis.domain.user.repository;


/*
 * 1217_백종민_Keycloak 고유 ID(sub)로 사용자 찾기
 */


import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.premis.domain.user.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByKeycloakSub(String keycloakSub);
}
