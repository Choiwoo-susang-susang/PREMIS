package com.premis.domain.user.repository;


/*
 * 1217_백종민_Keycloak 고유 ID(sub)로 사용자 찾기
 * 1221_백종민_결재 수신자 후보(경영진) 찾기 추가
 */

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.premis.domain.user.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByKeycloakSub(String keycloakSub);

    // 역할이 같고 사용중인 사람, 이름순(결재 수신자 후보)
    List<UserAccount> findByRoleAndActiveTrueOrderByNameAsc(String role);
}
