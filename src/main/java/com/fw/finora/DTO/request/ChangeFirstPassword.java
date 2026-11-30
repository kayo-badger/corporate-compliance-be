package com.fw.finora.DTO.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeFirstPassword {
    @NotBlank(message = "is required")
    private String oldPassword;
    @NotBlank(message = "is required")
    private String newPassword;
    @NotBlank(message = "is required")
    private String username;
}
