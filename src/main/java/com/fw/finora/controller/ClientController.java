package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.PersonFilterRequest;
import com.fw.finora.DTO.request.ClientRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ClientResponse;
import com.fw.finora.DTO.update.ClientUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.ClientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.CLIENT_APP)
public class ClientController {

    private final ClientService clientService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_client', 'is_admin')")
    public ServerResponse<ClientResponse> addPerson(@Valid @RequestBody ClientRequest clientRequest) {
        return ServerResponse.successfulResponse(clientService.addPerson(clientRequest), ResponseStatus.CREATED, "Client added successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_client', 'update_client', 'view_client', 'is_admin')")
    public ServerResponse<PageResponse<ClientResponse>> getPersons(@ModelAttribute PersonFilterRequest personRequest) {
        return ServerResponse.successfulResponse(clientService.getAllPerson(personRequest), ResponseStatus.SUCCESS, "Client fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_client', 'is_admin')")
    public ServerResponse<ClientResponse> updatePerson(@Valid @RequestBody ClientUpdateRequest clientUpdateRequest) {
        return ServerResponse.successfulResponse(clientService.updatePerson(clientUpdateRequest), ResponseStatus.SUCCESS, "Client updated successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_client', 'update_client', 'view_client', 'is_admin')")
    public ServerResponse<ClientResponse> getPersonById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(clientService.getPersonById(id), ResponseStatus.SUCCESS, "Client fetched successfully");
    }
}
