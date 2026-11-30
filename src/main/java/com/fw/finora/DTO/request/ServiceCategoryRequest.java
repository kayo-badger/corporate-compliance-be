package com.fw.finora.DTO.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceCategoryRequest {

    @NotBlank(message = "name is required.")
    @Size(min = 2, max = 120, message = "name must be between 2 and 120 characters")
    private String name;

    @Size(max = 300, message = "description must not exceed 300 characters")
    private String description;
}
