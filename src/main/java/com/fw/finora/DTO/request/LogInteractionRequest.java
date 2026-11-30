package com.fw.finora.DTO.request;

import com.fw.finora.entity.service.InteractionChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogInteractionRequest {

    @NotNull(message = " is required.")
    private Long clientId;

    @NotNull(message = " is required.")
    private InteractionChannel channel;

    @NotBlank(message = " is required.")
    @Size(max = 150, message = "subject must not exceed 150 characters")
    private String subject;

    private String about;

    private String description;

    private LocalDate followUpDate;
}
