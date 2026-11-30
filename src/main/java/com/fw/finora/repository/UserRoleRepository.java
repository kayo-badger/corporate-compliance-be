package com.fw.finora.repository;

import com.fw.finora.entity.Roles;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UserRoleRepository extends AbstractRepository<Roles, Long> {

    Optional<Roles> findByName(String name);

    @Query(value = "select * from app_user_roles where role_id=?1", nativeQuery = true)
    Object[] getAppUserByRole(Long id);
}
