package com.fw.finora.DTO.request;

import com.fw.finora.entity.ClientStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientRequest {

    @NotBlank(message = " is required")
    private String fullName;

    private String citizenshipNo;

    @NotBlank(message = " is required")
    private String phone;

    @Email(message = "email must be a valid email")
    private String email;

    private Long district;

    private String address;

    private ClientStatus status;

    private Long relationshipOwner;

}
