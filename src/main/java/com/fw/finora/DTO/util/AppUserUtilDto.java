package com.fw.finora.DTO.util;

import com.fw.finora.DTO.request.AppUserRequest;
import com.fw.finora.DTO.update.AppUserUpdateRequest;
import com.fw.finora.entity.AppUser;
import com.fw.finora.helper.MediaHelper.FileUploadHelper;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppUserUtilDto implements CommonUtilDto<AppUser, AppUserRequest, AppUserUpdateRequest> {

    private final FileUploadHelper fileUploadHelper;

    @Override
    public AppUser requestToEntity(AppUserRequest appUserRequest) {
        return AppUser.builder().email(appUserRequest.getEmail()).phoneNumber(appUserRequest.getPhoneNumber()).firstName(appUserRequest.getFirstName()).lastName(appUserRequest.getLastName()).middleName(appUserRequest.getMiddleName()).isActive(false).isSuperuserUser(false).isFirstLogin(true).build();
    }

    @Override
    public void setUpdatedValue(AppUser appUser, AppUserUpdateRequest updateRequest) {
        // TODO : In case of string also check the cse of empty too
        if (!StringUtils.isBlank(updateRequest.getPhoneNumber())) {
            appUser.setPhoneNumber(updateRequest.getPhoneNumber());
        }
        if (!StringUtils.isBlank(updateRequest.getFirstName())) {
            appUser.setFirstName(updateRequest.getFirstName());
        }
        if (!StringUtils.isBlank(updateRequest.getMiddleName())) {
            appUser.setMiddleName(updateRequest.getMiddleName());
        }
        if (!StringUtils.isBlank(updateRequest.getLastName())) {
            appUser.setLastName(updateRequest.getLastName());
        }
        if (updateRequest.getPhoto() != null && !updateRequest.getPhoto().isEmpty()) {
            //TODO : instead of delete replace the precious in delete if file not found then it throws the exception , or handle the exception in delete
//            String newPhoto = fileUploadHelper.uploadPhoto(updateRequest.getPhoto());
//            String oldPhoto = appUser.getPhoto();
//            appUser.setPhoto(newPhoto);
//            fileUploadHelper.deletePhoto(oldPhoto);
        }
    }
}
