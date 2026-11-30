package com.fw.finora.DTO.update;

import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Collection;

@Data
@Builder
public class AppUserUpdateRequest {

    private Long id;

    private String phoneNumber;

    @Size(min = 3, message = "must be at least 3 characters")
    private String firstName;

    private String middleName;

    @Size(min = 2, message = "must be at least 2 characters")
    private String lastName;

    private MultipartFile photo;

    private Collection<Long> role = new ArrayList<>();
}
