package com.fw.finora.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fw.finora.entity.general.CreateInfo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.ArrayList;
import java.util.Collection;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "app_user", indexes = {@Index(name = "id_user_email", columnList = "email")})
public class AppUser extends CreateInfo {
    @Id
    @SequenceGenerator(name = "app_user_sequence", sequenceName = "app_user_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_user_sequence")
    @Column(name = "id")
    private Long id;

    @NotBlank(message = "email required")
    @Column(name = "email", unique = true)
    private String email;

    @Column(name = "photo")
    private String photo;

    @NotBlank(message = "phoneNumber required")
    @Column(name = "phone_number", unique = true)
    private String phoneNumber;

    @Column(name = "first_name")
    @Size(min = 2, message = "firstName should have at least 2 characters")
    @NotBlank(message = "firstName required")
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name")
    @NotBlank(message = "lastName required")
    @Size(min = 2, message = "lastName should have at least 2 characters")
    private String lastName;

//    @NotNull(message = "isActive required")
    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "is_superuser_user", columnDefinition = "boolean default false")
    private Boolean isSuperuserUser = false;

    @JsonIgnoreProperties({"createdAt", "createdBy", "updatedBy", "updatedAt", "permissions"})
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "app_user_roles")
    private Collection<Roles> roles = new ArrayList<>();

    @NotBlank(message = "password required")
    @Column(name = "password")
    private String password;

    @Builder.Default
    @Column(name = "is_first_login", columnDefinition = "boolean default true")
    private Boolean isFirstLogin = true;

    @Column(name = "failed_login_count", nullable = false, columnDefinition = "integer default 0")
    private int failedLoginCount = 0;
}
