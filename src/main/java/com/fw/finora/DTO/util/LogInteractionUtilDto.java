package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.LogInteractionRequest;
import com.fw.finora.DTO.update.LogInteractionUpdateRequest;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.service.LogInteraction;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class LogInteractionUtilDto implements CommonUtilDto<LogInteraction, LogInteractionRequest, LogInteractionUpdateRequest> {

    private final ClientRepository clientRepository;

    @Override
    public LogInteraction requestToEntity(LogInteractionRequest request) {
        return LogInteraction.builder()
                .client(findClient(request.getClientId()))
                .channel(request.getChannel())
                .subject(request.getSubject().trim())
                .about(request.getAbout())
                .description(request.getDescription())
                .followUpDate(request.getFollowUpDate())
                .build();
    }

    @Override
    public void setUpdatedValue(LogInteraction entity, LogInteractionUpdateRequest updateRequest) {
        if (updateRequest.getClientId() != null) {
            entity.setClient(findClient(updateRequest.getClientId()));
        }
        if (updateRequest.getChannel() != null) {
            entity.setChannel(updateRequest.getChannel());
        }
        if (StringUtils.hasText(updateRequest.getSubject())) {
            entity.setSubject(updateRequest.getSubject().trim());
        }
        if (StringUtils.hasText(updateRequest.getAbout())) {
            entity.setAbout(updateRequest.getAbout());
        }
        if (StringUtils.hasText(updateRequest.getDescription())) {
            entity.setDescription(updateRequest.getDescription());
        }
        if (updateRequest.getFollowUpDate() != null) {
            entity.setFollowUpDate(updateRequest.getFollowUpDate());
        }
    }

    private Client findClient(Long clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new CustomApiException("Client with given id " + clientId + " does not exist"));
        if (client.getDeletedAt() != null) {
            throw new CustomApiException("Client with given id " + clientId + " does not exist");
        }
        return client;
    }
}
