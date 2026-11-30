package com.fw.finora.DTO.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Collection;

@Data
@Builder
public class AppUserRequest {
    @NotNull(message = "is required.")
    @Email
    private String email;

    @NotNull(message = "is required")
    private String phoneNumber;

    @NotNull(message = "is required")
    @Size(min = 3, message = "must be at least 2 characters")
    private String firstName;

    private String middleName;

    @NotNull(message = "is required")
    @Size(min = 2, message = "must be at least 2 characters")
    private String lastName;

//    @NotNull(message = "is required")
    private MultipartFile photo;

    private Collection<Long> role = new ArrayList<>();
}
