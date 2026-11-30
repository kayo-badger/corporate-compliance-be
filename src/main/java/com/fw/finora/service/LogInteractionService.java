package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.LogInteractionFilterRequest;
import com.fw.finora.DTO.request.LogInteractionRequest;
import com.fw.finora.DTO.response.LogInteractionResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.LogInteractionUpdateRequest;
import jakarta.validation.Valid;

public interface LogInteractionService {
    LogInteractionResponse addLogInteraction(@Valid LogInteractionRequest request);

    PageResponse<LogInteractionResponse> getAllLogInteractions(LogInteractionFilterRequest filterRequest);

    LogInteractionResponse getLogInteractionById(Long id);

    LogInteractionResponse updateLogInteraction(@Valid LogInteractionUpdateRequest updateRequest);

    void deleteLogInteraction(Long id);
}
