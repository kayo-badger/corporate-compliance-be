package com.fw.finora.DTO.update;

import com.fw.finora.entity.service.InteractionChannel;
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
public class LogInteractionUpdateRequest {

    @NotNull(message = "id is required.")
    private Long id;

    private Long clientId;

    private InteractionChannel channel;

    @Size(max = 150, message = "subject must not exceed 150 characters")
    private String subject;

    private String about;

    @Size(max = 2000, message = "description must not exceed 2000 characters")
    private String description;

    private LocalDate followUpDate;
}
