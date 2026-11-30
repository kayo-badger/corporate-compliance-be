package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.AppUserFilterRequest;
import com.fw.finora.DTO.request.AppUserRequest;
import com.fw.finora.DTO.response.AppUserProjection;
import com.fw.finora.DTO.response.AppUserResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.AppUserUpdateRequest;
import com.fw.finora.DTO.util.CommonUtilDto;
import com.fw.finora.amqp.EmailType;
import com.fw.finora.amqp.RabbitMQMessageProducer;
import com.fw.finora.amqp.SendMailDto;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Roles;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.MediaHelper.FileUploadHelper;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.AppUserSpecification;
import com.fw.finora.helper.util.PasswordGenerator;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.repository.RoleRepository;
import com.fw.finora.security.CustomUserDetails;
import com.fw.finora.service.AppUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
@Transactional
public class AppUserServiceImpl implements AppUserService, UserDetailsService {

    private final CommonUtilDto<AppUser, AppUserRequest, AppUserUpdateRequest> commonUtilDto;
    private final AppUserRepository appUserRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final RabbitMQMessageProducer rabbitMQMessageProducer;
    private final FileUploadHelper fileUploadHelper;

    @Value("${rabbitmq.queues.mail}")
    private String mailQueue;


    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        var appUser = appUserRepository.findByEmail(username).orElseThrow(() -> new UsernameNotFoundException("Invalid user credentials"));
        Collection<SimpleGrantedAuthority> authorities = new ArrayList<>();
        if (Boolean.TRUE.equals(appUser.getIsSuperuserUser())) {
            authorities.add(new SimpleGrantedAuthority("is_admin"));
        } else {
            // TODO : change the fetch type lazy
            appUser.getRoles().forEach(role -> role.getPermissions().forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.getCode()))));
        }
        return new CustomUserDetails(appUser, authorities);
    }


    @Override
    public AppUserResponse addAppUser(AppUserRequest request) {

        // TODO: change this unique organization wise
        if (appUserRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new CustomApiException("User with given email already exists");
        }
        AppUser appUser = commonUtilDto.requestToEntity(request);

        Collection<Roles> roles = request.getRole().stream().map(this::getRolesById).collect(Collectors.toList());
        String password = PasswordGenerator.generateRandomPassword();
        appUser.setPassword(passwordEncoder.encode(password));
        appUser.setRoles(roles);
        if (request.getPhoto() != null && !request.getPhoto().isEmpty()) {
//            appUser.setPhoto(fileUploadHelper.uploadPhoto(request.getPhoto()));
        }

        appUserRepository.save(appUser);

        rabbitMQMessageProducer.publish(SendMailDto.builder().emailContent(password).email(appUser.getEmail()).emailType(EmailType.FIRSTPASSWORD).build(), "", mailQueue);
        return AppUserResponse.of(appUser);
    }


    @Override
    public AppUserResponse updateAppUser(AppUserUpdateRequest request) {
        AppUser appUser = findAppUserById(request.getId());
        if (appUser.getIsSuperuserUser()) throw new CustomApiException("Can't update system user");
        if (request.getRole() != null && !request.getRole().isEmpty()) {
            Collection<Roles> roles = request.getRole().stream().map(this::getRolesById).collect(Collectors.toList());
            appUser.setRoles(roles);
        }
        commonUtilDto.setUpdatedValue(appUser, request);
        appUserRepository.save(appUser);
        return AppUserResponse.of(appUser);
    }


    @Override
    @Transactional(readOnly = true)
    public PageResponse<AppUserResponse> getAllUser(AppUserFilterRequest request) {
        Pageable page = PaginateHelper.pageable(request.getOffset(), request.getLimit(), request.getSortBy());

        Page<AppUserProjection> appUsers = appUserRepository.findBy(AppUserSpecification.build(request), query -> query.as(AppUserProjection.class).page(page));
        return new PageResponse<>(appUsers.map(AppUserResponse::of));
    }


    @Override
    public AppUserResponse getAppUserById(Long userId) {
        AppUser appUser = findAppUserById(userId);
        return AppUserResponse.of(appUser);
    }

    @Override
    public AppUser findAppUserById(Long id) {
        return appUserRepository.findById(id).orElseThrow(() -> new CustomApiException("User with given id " + id + " not found"));
    }

    private Roles getRolesById(Long aLong) {
        return roleRepository.findById(aLong).orElseThrow(() -> new CustomApiException("Invalid user role"));
    }
}
