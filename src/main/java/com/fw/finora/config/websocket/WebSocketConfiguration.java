package com.fw.finora.config.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;
import java.util.Objects;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfiguration implements WebSocketMessageBrokerConfigurer {

    private final NotificationChannelInterceptor notificationChannelInterceptor;
    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;
    private final String[] allowedOrigins;

    public WebSocketConfiguration(NotificationChannelInterceptor notificationChannelInterceptor,
                                  JwtHandshakeInterceptor jwtHandshakeInterceptor, Environment env) {
        this.notificationChannelInterceptor = notificationChannelInterceptor;
        this.jwtHandshakeInterceptor = jwtHandshakeInterceptor;

        String allowedOriginsProperty = Objects.requireNonNull(
                env.getProperty("app.cors.origin"));

        this.allowedOrigins = Arrays.stream(allowedOriginsProperty.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
    }



    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Clients connect here: ws://localhost:8080/ws?token=<jwt>
        registry.addEndpoint("/socket")
                .addInterceptors(jwtHandshakeInterceptor)        // validate token BEFORE socket opens
                .setHandshakeHandler(new JwtHandshakeHandler())  // attach the user to the session
                .setAllowedOrigins(allowedOrigins)               // only your frontends may connect
                .withSockJS();                                   // fallback transport

        // If your property contains wildcard patterns such as https://*.myapp.com,
        // swap the line above for:
        // .setAllowedOriginPatterns(allowedOrigins)
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
// Runs on every CONNECT / SUBSCRIBE / SEND coming from clients
        registration.interceptors(notificationChannelInterceptor);    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // /topic = broadcast to a group, /queue = private per-user messages
        registry.enableSimpleBroker("/topic", "/queue");
        // Enables convertAndSendToUser(...) -> client subscribes to /user/queue/...
        registry.setUserDestinationPrefix("/user");
        // No setApplicationDestinationPrefixes("/app"): clients never send anything,
        // so there is no @MessageMapping destination to route to.
    }
}
