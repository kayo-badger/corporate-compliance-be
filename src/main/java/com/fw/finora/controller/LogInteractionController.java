package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.LogInteractionFilterRequest;
import com.fw.finora.DTO.request.LogInteractionRequest;
import com.fw.finora.DTO.response.LogInteractionResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.LogInteractionUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.LogInteractionService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.LOG_INTERACTION_APP)
public class LogInteractionController {

    private final LogInteractionService logInteractionService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_log_interaction', 'is_admin')")
    public ServerResponse<LogInteractionResponse> addLogInteraction(@Valid @RequestBody LogInteractionRequest request) {
        return ServerResponse.successfulResponse(logInteractionService.addLogInteraction(request), ResponseStatus.CREATED, "Log interaction created successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_log_interaction','delete_log_interaction','update_log_interaction', 'view_log_interaction', 'is_admin')")
    public ServerResponse<PageResponse<LogInteractionResponse>> getLogInteractions(@ModelAttribute LogInteractionFilterRequest filterRequest) {
        return ServerResponse.successfulResponse(logInteractionService.getAllLogInteractions(filterRequest), ResponseStatus.SUCCESS, "Log interactions fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_log_interaction','delete_log_interaction','update_log_interaction', 'view_log_interaction', 'is_admin')")
    public ServerResponse<LogInteractionResponse> getLogInteractionById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(logInteractionService.getLogInteractionById(id), ResponseStatus.SUCCESS, "Log interaction fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_log_interaction', 'is_admin')")
    public ServerResponse<LogInteractionResponse> updateLogInteraction(@Valid @RequestBody LogInteractionUpdateRequest updateRequest) {
        return ServerResponse.successfulResponse(logInteractionService.updateLogInteraction(updateRequest), ResponseStatus.SUCCESS, "Log interaction updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('delete_log_interaction', 'is_admin')")
    public ServerResponse<Void> deleteLogInteraction(@PathVariable("id") Long id) {
        logInteractionService.deleteLogInteraction(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Log interaction deleted successfully");
    }
}
