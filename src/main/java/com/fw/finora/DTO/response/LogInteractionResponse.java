package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.service.InteractionChannel;
import com.fw.finora.entity.service.LogInteraction;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LogInteractionResponse {
    private Long id;
    private Long clientId;
    private String clientName;
    private InteractionChannel channel;
    private String subject;
    private String about;
    private LocalDate followUpDate;
    private String description;

    public static LogInteractionResponse of(LogInteraction logInteraction) {
        return LogInteractionResponse.builder()
                .id(logInteraction.getId())
                .clientId(logInteraction.getClient() != null ? logInteraction.getClient().getId() : null)
                .clientName(logInteraction.getClient() != null ? logInteraction.getClient().getFullName() : null)
                .channel(logInteraction.getChannel())
                .subject(logInteraction.getSubject())
                .about(logInteraction.getAbout())
                .followUpDate(logInteraction.getFollowUpDate())
                .description(logInteraction.getDescription())
                .build();
    }
}
