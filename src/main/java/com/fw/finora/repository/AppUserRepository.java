package com.fw.finora.repository;

import com.fw.finora.entity.AppUser;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends AbstractRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AppUser  a set a.failedLoginCount= a.failedLoginCount + 1 where a.id = :id")
    void updateFailedAttempts(@Param("id") Long id);

    @Query("SELECT a.failedLoginCount from AppUser a where a.id= :id")
    int getFailedAttempts(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AppUser a set a.failedLoginCount= 0 where a.id = :id")
    void resetFailedAttempts(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AppUser a set a.isActive= false where a.id = :id")
    void deactivateUser(@Param("id") Long id);
}
