package com.fw.finora.service.impl;

import com.fw.finora.DTO.request.ChangeFirstPassword;
import com.fw.finora.DTO.request.LoginRequest;
import com.fw.finora.DTO.request.RefreshTokenRequest;
import com.fw.finora.DTO.response.LoginResponse;
import com.fw.finora.DTO.response.RefreshTokenResponse;
import com.fw.finora.amqp.EmailType;
import com.fw.finora.amqp.RabbitMQMessageProducer;
import com.fw.finora.amqp.SendMailDto;
import com.fw.finora.entity.AppUser;
import com.fw.finora.entity.Permission;
import com.fw.finora.entity.RefreshToken;
import com.fw.finora.entity.Roles;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.UnauthorizedException;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.helper.util.PasswordGenerator;
import com.fw.finora.helper.util.PasswordValidator;
import com.fw.finora.repository.AppUserRepository;
import com.fw.finora.security.JwtService;
import com.fw.finora.service.AppUserAuthService;
import com.fw.finora.service.LoginValidatorService;
import com.fw.finora.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AppUserAuthServiceImpl implements AppUserAuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginValidatorService loginValidatorService;
    private final RabbitMQMessageProducer rabbitMQMessageProducer;
    private final RefreshTokenService refreshTokenService;
    @Value("${login.max-count:5}")
    private int loginMaxCount;
    @Value("${rabbitmq.queues.mail}")
    private String mailQueue;
    @Value("${app.jwt.access-token-expiration:5m}")
    private Duration accessTokenExpiration;
    @Value("${app.jwt.refresh-token-expiration:1h}")
    private Duration refreshTokenExpiration;

    @Override
    public ServerResponse<LoginResponse> login(LoginRequest loginRequest) {
        AppUser appUser = appUserRepository.findByEmail(loginRequest.getUsername()).orElseThrow(() -> new UnauthorizedException("Invalid user credentials"));

        if (!appUser.getIsActive() && !appUser.getIsFirstLogin()) {
            throw new UnauthorizedException("User account is locked. Please contact your administrator.");
        }
        if (!passwordEncoder.matches(loginRequest.getPassword(), appUser.getPassword())) {
            if (!appUser.getIsActive()) {
                throw new UnauthorizedException("Invalid user, please contact administrator.");
            }
            int attempts = loginValidatorService.recordFailedLoginAttempt(appUser);
            int remainingAttempts = loginMaxCount - attempts;
            int remainingLoginAttempts = Math.max(0, remainingAttempts);
            throw new UnauthorizedException("Invalid user credentials. " + remainingLoginAttempts + " attempts remaining.");
        }

        if (appUser.getFailedLoginCount() > 0) {
            loginValidatorService.resetLoginAttempt(appUser);
        }
        if (appUser.getIsFirstLogin()) {
            return getLoginResponse(null, null, null, 0, null, appUser.getIsActive());
        }
        Collection<Roles> roles = appUser.getRoles();
        List<Permission> permissions = roles.stream().flatMap(group -> group.getPermissions().stream()).toList();
        List<String> permissionCodes = permissions.stream().map(Permission::getCode).distinct().collect(Collectors.toList());

        Date now = new Date();
        Date accessTokenTime = new Date(now.getTime() + accessTokenExpiration.toMillis());
        Date refreshTokenTime = new Date(now.getTime() + refreshTokenExpiration.toMillis());
        String refreshToken = jwtService.generateRefreshToken(appUser.getEmail(), now, refreshTokenTime);
        refreshTokenService.createRefreshToken(appUser, refreshToken, refreshTokenTime);
        return getLoginResponse(jwtService.generateAccessToken(permissionCodes, appUser.getEmail(), now, accessTokenTime), refreshToken, "Bearer", accessTokenTime.getTime(), appUser, appUser.getIsActive());
    }

    @Override
    public ServerResponse<Object> changePassword(ChangeFirstPassword request) {
        AppUser appUser = appUserRepository.findByEmail(request.getUsername()).orElseThrow(() -> new UnauthorizedException("Invalid user credentials"));
        if (!appUser.getIsFirstLogin()) {
            throw new CustomApiException("Invalid request");
        }

        if (!passwordEncoder.matches(request.getOldPassword(), appUser.getPassword())) {
            throw new CustomApiException("Invalid password");
        }
        String password = passwordEncoder.encode(request.getNewPassword());

        assert password != null;
        if (password.equals(appUser.getPassword())) {
            throw new CustomApiException("Old and New password can't be same");
        }

        PasswordValidator.validatePassword(request.getNewPassword());

        appUser.setIsFirstLogin(false);
        appUser.setIsActive(true);
        appUser.setPassword(password);
        appUserRepository.save(appUser);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Password changed successfully.");
    }

    @Override
    public ServerResponse<Object> resetPassword(Long id) {
        AppUser appUser = appUserRepository.findById(id).orElseThrow(() -> new UnauthorizedException("User Not Found."));

        String password = PasswordGenerator.generateRandomPassword();
        appUser.setPassword(passwordEncoder.encode(password));
        appUser.setIsFirstLogin(true);
        appUser.setIsActive(false);
        appUserRepository.save(appUser);

        rabbitMQMessageProducer.publish(SendMailDto.builder().emailContent(password).email(appUser.getEmail()).emailType(EmailType.RESETPASSWORD).build(), "", mailQueue);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Password reset successfully.");
    }

    @Transactional
    @Override
    public ServerResponse<RefreshTokenResponse> refreshAccessToken(RefreshTokenRequest request) {
        RefreshToken token = refreshTokenService.findRefreshTokenByToken(request);

        Date now = new Date();
        Date accessTokenTime = new Date(now.getTime() + accessTokenExpiration.toMillis());
        Date refreshTokenTime = new Date(now.getTime() + refreshTokenExpiration.toMillis());
        String refreshToken = jwtService.generateRefreshToken(token.getUser().getEmail(), now, refreshTokenTime);
        refreshTokenService.createRefreshToken(token.getUser(), refreshToken, refreshTokenTime);
        Collection<Roles> groups = token.getUser().getRoles();
        List<Permission> permissions = groups.stream().flatMap(group -> group.getPermissions().stream()).toList();
        List<String> permissionCodes = permissions.stream().map(Permission::getCode).distinct().collect(Collectors.toList());
        RefreshTokenResponse response = RefreshTokenResponse.builder().accessToken(jwtService.generateAccessToken(permissionCodes, token.getUser().getEmail(), now, accessTokenTime)).refreshToken(refreshToken).tokenType("Bearer").expiresAt(accessTokenTime.getTime()).build();
        return ServerResponse.successfulResponse(response, ResponseStatus.SUCCESS, "Token refreshed successfully.");
    }

    private ServerResponse<LoginResponse> getLoginResponse(String accessToken, String refreshToken, String tokenType, long expiresAt, AppUser appUser, Boolean isActive) {
        LoginResponse loginResponse = LoginResponse.builder().isActive(isActive).accessToken(accessToken).refreshToken(refreshToken).tokenType(tokenType).expiresAt(expiresAt).user(setUsers(appUser)).build();
        return ServerResponse.successfulResponse(loginResponse, ResponseStatus.SUCCESS, "User Login successfully.");
    }

    private LoginResponse.UserInfo setUsers(AppUser appUser) {
        return appUser != null ? LoginResponse.UserInfo.builder().email(appUser.getEmail()).phoneNumber(appUser.getPhoneNumber()).build() : null;
    }
}
