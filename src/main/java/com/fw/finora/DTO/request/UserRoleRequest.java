package com.fw.finora.DTO.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collection;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleRequest {

    @NotBlank(message = " is required")
    private String name;

    private Boolean isActive;

    private String remarks;

    @NotEmpty(message = "is required")
    private Collection<Long> permissions;
}
