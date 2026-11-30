package com.fw.finora.DTO.update;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Collection;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UpdateUserRoleRequest {

    @NotNull(message = " is required")
    private Long id;

    private String name;

    private Boolean isActive;

    @NotBlank(message = "is required")
    private String remarks;

    @NotEmpty(message = "is required")
    private List<Long> permissions;
}
