package com.fw.finora.config.websocket;

import org.jspecify.annotations.Nullable;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

/**
 * Tells Spring WHO the connected user is, using the Authentication
 * the interceptor stored. This makes:
 *   - accessor.getUser() work in AdminChannelInterceptor (role check on SUBSCRIBE)
 *   - convertAndSendToUser(username, ...) deliver to the right person
 */
public class JwtHandshakeHandler extends DefaultHandshakeHandler {

    @Override
    protected @Nullable Principal determineUser(ServerHttpRequest request, WebSocketHandler wsHandler, Map<String, Object> attributes) {
        Object auth = attributes.get(JwtHandshakeInterceptor.AUTH_ATTRIBUTE);
        if (auth instanceof Principal principal) {
            return principal;
        }
        return super.determineUser(request, wsHandler, attributes);
    }
}
