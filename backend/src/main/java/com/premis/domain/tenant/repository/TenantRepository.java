package com.premis.domain.tenant.repository;

/*
 * 1222_김주형_임차인 조회 생성
 */

import com.premis.domain.tenant.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRepository extends JpaRepository<Tenant, Long> {
}
