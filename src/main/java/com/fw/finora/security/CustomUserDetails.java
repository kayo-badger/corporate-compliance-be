package com.fw.finora.security;

import com.fw.finora.entity.AppUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class CustomUserDetails implements UserDetails {

    private final AppUser appUser;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(AppUser appUser, Collection<? extends GrantedAuthority> authorities) {
        this.appUser = appUser;
        this.authorities = authorities == null ? List.of() : authorities;
    }

    public Long getId() {
        return appUser.getId();
    }

    public String getEmail() {
        return appUser.getEmail();
    }

    public AppUser getAppUser() {
        return appUser;
    }

    public boolean isSuperuser() {
        return Boolean.TRUE.equals(appUser.getIsSuperuserUser());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return this.authorities;
    }

    @Override
    public String getPassword() {
        return appUser.getPassword();
    }

    @Override
    public String getUsername() {
        return appUser.getEmail();
    }
}
