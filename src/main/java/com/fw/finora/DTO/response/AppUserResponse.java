package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.AppUser;
import lombok.*;

import java.util.Collection;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AppUserResponse {
    private Long id;
    private String email;
    private String phoneNumber;
    private String firstName;
    private String lastName;
    private String middleName;
    private String fullName;
    private String photo;
    private Boolean isActive;
    private Collection<AppUserRoleResponse> roles;

    public static AppUserResponse of(AppUser appUser) {
        return AppUserResponse.builder().id(appUser.getId()).email(appUser.getEmail()).phoneNumber(appUser.getPhoneNumber()).firstName(appUser.getFirstName()).lastName(appUser.getLastName()).middleName(appUser.getMiddleName() != null ? appUser.getMiddleName() : "").photo(appUser.getPhoto()).isActive(appUser.getIsActive()).roles(appUser.getRoles().stream().map(AppUserRoleResponse::of).collect(Collectors.toSet())).build();
    }

    public static AppUserResponse of(AppUserProjection appUser) {
        AppUserResponse response = new AppUserResponse();
        response.setId(appUser.getId());
        response.setEmail(appUser.getEmail());
        response.setPhoneNumber(appUser.getPhoneNumber());
        response.setFirstName(appUser.getFirstName());
        response.setLastName(appUser.getLastName());
        response.setMiddleName(appUser.getMiddleName());
        response.setIsActive(appUser.getIsActive());
        response.setRoles(appUser.getRoles().stream().map(AppUserRoleResponse::of).collect(Collectors.toSet()));
        return response;
    }
}
