package com.fw.finora.config.websocket;

import com.fw.finora.security.JwtService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String AUTH_ATTRIBUTE = "WS_AUTH";
    public static final String TOKEN_ATTRIBUTE = "WS_TOKEN";
    public static final String USER_ATTRIBUTE = "WS_USER_DETAILS";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;


    public JwtHandshakeInterceptor(JwtService jwtService, UserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }


    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {

        String token = extractToken(request);

        if (token == null || token.isBlank()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            String username = jwtService.extractValidUserName(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            // existing check: username matches + not expired
            if (!jwtService.isTokenValid(token, userDetails)) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            Authentication auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            attributes.put(AUTH_ATTRIBUTE, auth);
            attributes.put(TOKEN_ATTRIBUTE, token);
            attributes.put(USER_ATTRIBUTE, userDetails);
            return true;

        } catch (Exception e) {// UnauthorizedException, JwtException, UsernameNotFoundException...
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;

        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, @Nullable Exception exception) {
        // do noting
    }

    private String extractToken(ServerHttpRequest request) {

        // 1) // Optional: lets Postman / mobile / Java clients use the normal header
        String header = request.getHeaders().getFirst("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }

        if (request instanceof ServletServerHttpRequest servletRequest) {
            HttpServletRequest http = servletRequest.getServletRequest();

            // 2) Query param - the only option for browsers: /ws?token=xxx
            String param = http.getParameter("token");
            if (param != null && !param.isBlank()) {
                return param;
            }
            // 3) Cookie - browser sends it automatically
            if (http.getCookies() != null) {
                for (Cookie c : http.getCookies()) {
                    if ("access_token".equals(c.getName())) {
                        return c.getValue();
                    }
                }
            }
        }
        return null;
    }
}
