package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.ClientRequest;
import com.fw.finora.DTO.update.ClientUpdateRequest;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.ClientStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class PersonUtilDto implements CommonUtilDto<Client, ClientRequest, ClientUpdateRequest> {

    @Override
    public Client requestToEntity(ClientRequest clientRequest) {
        return Client.builder()
                .fullName(clientRequest.getFullName())
                .citizenshipNo(clientRequest.getCitizenshipNo())
                .phone(clientRequest.getPhone())
                .email(clientRequest.getEmail())
                .address(clientRequest.getAddress())
                .status(clientRequest.getStatus() != null ? clientRequest.getStatus() : ClientStatus.ACTIVE)
                .build();
    }

    @Override
    public void setUpdatedValue(Client client, ClientUpdateRequest updateRequest) {
        if (StringUtils.hasText(updateRequest.getFullName())) {
            client.setFullName(updateRequest.getFullName());
        }
        if (StringUtils.hasText(updateRequest.getCitizenshipNo())) {
            client.setCitizenshipNo(updateRequest.getCitizenshipNo());
        }
        if (StringUtils.hasText(updateRequest.getPhone())) {
            client.setPhone(updateRequest.getPhone());
        }
        if (updateRequest.getEmail() != null) {
            client.setEmail(updateRequest.getEmail());
        }
        if (updateRequest.getAddress() != null) {
            client.setAddress(updateRequest.getAddress());
        }
        if (updateRequest.getStatus() != null) {
            client.setStatus(updateRequest.getStatus());
        }
    }
}
