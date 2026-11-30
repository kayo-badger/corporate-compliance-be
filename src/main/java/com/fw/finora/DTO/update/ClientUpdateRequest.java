package com.fw.finora.DTO.update;

import com.fw.finora.entity.ClientStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientUpdateRequest {

    @NotNull(message = " is required")
    private Long id;

    private String fullName;

    private String citizenshipNo;

    private String phone;

    @Email(message = "email must be a valid email")
    private String email;

    private Long district;

    private String address;

    private ClientStatus status;

    private Long relationshipOwner;
}
