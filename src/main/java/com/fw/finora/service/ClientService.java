package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.PersonFilterRequest;
import com.fw.finora.DTO.request.ClientRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ClientResponse;
import com.fw.finora.DTO.update.ClientUpdateRequest;
import jakarta.validation.Valid;

public interface ClientService {
    ClientResponse addPerson(@Valid ClientRequest clientRequest);

    PageResponse<ClientResponse> getAllPerson(PersonFilterRequest personRequest);

    ClientResponse updatePerson(@Valid ClientUpdateRequest clientUpdateRequest);

    ClientResponse getPersonById(Long id);
}
