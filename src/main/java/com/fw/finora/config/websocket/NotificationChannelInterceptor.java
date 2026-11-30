package com.fw.finora.config.websocket;

import com.fw.finora.exception.AccessDeniedException;
import com.fw.finora.security.JwtService;
import org.springframework.core.env.Environment;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class NotificationChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final Set<String> allowedAuthorities;

    public NotificationChannelInterceptor(JwtService jwtService, Environment env) {
        this.jwtService = jwtService;
        String property = env.getProperty("notification.allowed-authorities",
                "is_admin,view_notification");

        this.allowedAuthorities = Arrays.stream(property.split(","))
                .map(String::trim).filter(value -> !value.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }


    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        // One-way channel: listeners only, nobody publishes from the browser
        if (StompCommand.SEND.equals(command)) {
            throw new AccessDeniedException("This channel is read-only");
        }

        if (StompCommand.SUBSCRIBE.equals(command)) {
            requireValidToken(accessor);

            String destination = accessor.getDestination();
            if (isProtected(destination) && !hasAllowedAuthority(accessor.getUser())) {
                throw new AccessDeniedException("You need one of " + allowedAuthorities + " to subscribe to " +
                        destination);
            }
        }

        return message;
    }

    private boolean isProtected(String destination) {
        return destination != null && destination.startsWith(NotificationService.TOPIC);
    }

    private boolean hasAllowedAuthority(Principal principal) {
        if (principal instanceof Authentication auth && auth.isAuthenticated()) {
            return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                    .anyMatch(allowedAuthorities::contains);
        }
        return false;
    }


    /**
     * A socket can stay open for hours, so the token could expire mid-connection.
     * Re-checks it with the same method your REST filter uses; isTokenValid
     * already verifies the expiry date, so JwtService needs no new method.
     */
    private void requireValidToken(StompHeaderAccessor accessor) {
        Map<String, Object> attributes = accessor.getSessionAttributes();
        if (attributes == null) {
            throw new AccessDeniedException("No session");
        }

        Object token = attributes.get(JwtHandshakeInterceptor.TOKEN_ATTRIBUTE);
        Object user = attributes.get(JwtHandshakeInterceptor.USER_ATTRIBUTE);

        if (!(token instanceof String jwt) || !(user instanceof UserDetails userDetails) ||
                !jwtService.isTokenValid(jwt, userDetails)) {
            throw new AccessDeniedException("Token is no longer valid, please reconnect");
        }
    }
}
