package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.PersonFilterRequest;
import com.fw.finora.DTO.request.ClientRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ClientProjection;
import com.fw.finora.DTO.response.ClientResponse;
import com.fw.finora.DTO.update.ClientUpdateRequest;
import com.fw.finora.DTO.util.CommonUtilDto;
import com.fw.finora.config.websocket.NotificationService;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.District;
import com.fw.finora.entity.Client;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.PersonSpecification;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.repository.DistrictRepository;
import com.fw.finora.repository.ClientRepository;
import com.fw.finora.service.ClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ClientServiceImpl implements ClientService {

    private final CommonUtilDto<Client, ClientRequest, ClientUpdateRequest> commonUtilDto;
    private final ClientRepository clientRepository;
    private final AppUserRepository appUserRepository;
    private final DistrictRepository districtRepository;
    private final NotificationService notificationService;

    @Override
    public ClientResponse addPerson(ClientRequest clientRequest) {
        Client client = commonUtilDto.requestToEntity(clientRequest);
        client.setDistrict(findDistrict(clientRequest.getDistrict()));
        client.setRelationshipOwner(findRelationshipOwner(clientRequest.getRelationshipOwner()));
        clientRepository.save(client);
        // todo : change the notification
        notificationService.send("new client added with name "+ client.getFullName());

       return ClientResponse.of(client);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> getAllPerson(PersonFilterRequest personRequest) {
        Pageable page = PaginateHelper.pageable(personRequest.getOffset(), personRequest.getLimit(), personRequest.getSortBy());
        Page<ClientProjection> persons = clientRepository.findBy(PersonSpecification.build(personRequest), query -> query.as(ClientProjection.class).page(page));
        return new PageResponse<>(persons.map(ClientResponse::of));
    }

    @Override
    public ClientResponse updatePerson(ClientUpdateRequest clientUpdateRequest) {
        Client client = findPersonById(clientUpdateRequest.getId());
        if (clientUpdateRequest.getRelationshipOwner() != null) {
            client.setRelationshipOwner(findRelationshipOwner(clientUpdateRequest.getRelationshipOwner()));
        }
        if (clientUpdateRequest.getDistrict() != null) {
            client.setDistrict(findDistrict(clientUpdateRequest.getDistrict()));
        }
        commonUtilDto.setUpdatedValue(client, clientUpdateRequest);

        clientRepository.save(client);
        // TODO : change the notification
        notificationService.send("Client "+ client.getFullName() + " updated.");
        return ClientResponse.of(client);
    }

    @Override
    @Transactional(readOnly = true)
    public ClientResponse getPersonById(Long id) {
        return ClientResponse.of(findPersonById(id));
    }

    private Client findPersonById(Long id) {
        return clientRepository.findById(id).orElseThrow(() -> new CustomApiException("Person with given id " + id + " does not exist"));
    }

    private AppUser findRelationshipOwner(Long appUserId) {
        if (appUserId == null) {
            return null;
        }
        return appUserRepository.findById(appUserId).orElseThrow(() -> new CustomApiException("Relationship owner with given id " + appUserId + " does not exist"));
    }

    private District findDistrict(Long districtId) {
        if (districtId == null) {
            return null;
        }
        return districtRepository.findById(districtId).orElseThrow(() -> new CustomApiException("District with given id " + districtId + " does not exist"));
    }
}
