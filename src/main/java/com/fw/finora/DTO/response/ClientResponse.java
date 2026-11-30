package com.fw.finora.DTO.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.ClientStatus;
import lombok.*;
import org.springframework.util.StringUtils;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ClientResponse {
    private Long id;
    private String fullName;
    private String citizenshipNo;
    private String phone;
    private String email;
    private DistrictResponse district;
    private String address;
    private ClientStatus status;
    private String relationShipOwnerName;
    private AppUserResponse relationshipOwner;

    public static ClientResponse of(Client client) {
        return ClientResponse.builder().id(client.getId()).fullName(client.getFullName()).citizenshipNo(client.getCitizenshipNo()).phone(client.getPhone()).email(client.getEmail()).district(client.getDistrict() != null ? DistrictResponse.of(client.getDistrict()) : null).address(client.getAddress()).status(client.getStatus()).relationshipOwner(client.getRelationshipOwner() != null ? AppUserResponse.of(client.getRelationshipOwner()) : null).build();
    }

    public static ClientResponse of(ClientProjection person) {
        return ClientResponse.builder().id(person.getId()).fullName(person.getFullName()).citizenshipNo(person.getCitizenshipNo()).phone(person.getPhone()).email(person.getEmail()).district(person.getDistrict() != null ? DistrictResponse.builder().id(person.getDistrict().getId()).name(person.getDistrict().getName()).build() : null).address(person.getAddress()).status(person.getStatus()).relationShipOwnerName(person.getRelationshipOwner() != null ? getOwnerName(person.getRelationshipOwner()) : null).build();
    }

    private static String getOwnerName(AppUser user) {
        String username = "";
        if (StringUtils.hasText(user.getFirstName())) {
            username = user.getFirstName();
        }
        if (StringUtils.hasText(user.getMiddleName())) {
            username = " " + user.getMiddleName();
        }
        if (StringUtils.hasText(user.getLastName())) {
            username = " " + user.getLastName();
        }
        return username;
    }
}
