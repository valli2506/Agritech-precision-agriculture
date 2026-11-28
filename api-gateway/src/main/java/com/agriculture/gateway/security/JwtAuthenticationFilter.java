
package com.agriculture.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String secret;

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Override
    public int getOrder() {
        return -1;
    }

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {

        String path = exchange.getRequest()
                .getURI()
                .getPath();

        // Allow login and registration without JWT
        if (path.equals("/api/auth/login")
                || path.equals("/api/auth/register")) {
            return chain.filter(exchange);
        }

        // Get Authorization header
        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing or invalid token");
        }

        try {
            String token = authHeader.substring(7);

            // Validate JWT token
            Claims claims = Jwts.parser()
                    .verifyWith(getKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            // Extract username
            String username = claims.getSubject();

            if (username == null || username.isBlank()) {
                return unauthorized(exchange, "Invalid username");
            }

            // Extract user ID
            Object userIdClaim = claims.get("userId");

            if (!(userIdClaim instanceof Number)) {
                return unauthorized(exchange, "Invalid user ID");
            }

            final Long userId =
                    ((Number) userIdClaim).longValue();

            if (userId <= 0) {
                return unauthorized(exchange, "Invalid user ID");
            }

            // Extract and validate role
            String extractedRole = claims.get("role", String.class);

            if (extractedRole == null || extractedRole.isBlank()) {
                return forbidden(exchange, "Invalid user role");
            }

            final String role =
                    extractedRole.toUpperCase(Locale.ROOT);

            if (!role.equals("ADMIN") && !role.equals("FARMER")) {
                return forbidden(exchange, "Invalid user role");
            }

            // ADMIN can access all APIs
            if (path.equals("/api/admin")
                    || path.startsWith("/api/admin/")) {

                if (!role.equals("ADMIN")) {
                    return forbidden(
                            exchange,
                            "Admin access required"
                    );
                }
            }

            // FARMER access restrictions
            if (role.equals("FARMER")) {

                // Farmer cannot access Admin APIs
                if (path.equals("/api/admin")
                        || path.startsWith("/api/admin/")) {
                    return forbidden(
                            exchange,
                            "Farmers cannot access Admin APIs"
                    );
                }

                // Farmer has read-only access
                if (!HttpMethod.GET.equals(
                        exchange.getRequest().getMethod())) {
                    return forbidden(
                            exchange,
                            "Farmers have read-only access"
                    );
                }

                // Farmer can access only these modules
                if (!isFarmerAllowedPath(path)) {
                    return forbidden(
                            exchange,
                            "Access denied for this module"
                    );
                }
            }

            // Forward authenticated user details to services
            ServerHttpRequest modifiedRequest = exchange.getRequest()
                    .mutate()
                    .headers(headers -> {

                        // Remove client-provided identity headers
                        headers.remove("X-Authenticated-User-Id");
                        headers.remove("X-Authenticated-Username");
                        headers.remove("X-Authenticated-Role");

                        headers.set(
                                "X-Authenticated-User-Id",
                                userId.toString()
                        );

                        headers.set(
                                "X-Authenticated-Username",
                                username
                        );

                        headers.set(
                                "X-Authenticated-Role",
                                role
                        );
                    })
                    .build();

            ServerWebExchange modifiedExchange = exchange.mutate()
                    .request(modifiedRequest)
                    .build();

            return chain.filter(modifiedExchange);

        } catch (Exception e) {

            System.out.println(
                    "JWT VALIDATION FAILED: "
                            + e.getClass().getSimpleName()
            );

            return unauthorized(exchange, "Invalid or expired token");
        }
    }

    // Farmer allowed API paths
    private boolean isFarmerAllowedPath(String path) {

        List<String> allowedPaths = List.of(
                "/api/farms",
                "/api/sensors",
                "/api/weather",
                "/api/crops",
                "/api/irrigation",
                "/api/analytics"
        );

        return allowedPaths.stream().anyMatch(
                allowed -> path.equals(allowed)
                        || path.startsWith(allowed + "/")
        );
    }

    // 401 Unauthorized response
    private Mono<Void> unauthorized(
            ServerWebExchange exchange,
            String message) {

        return writeError(
                exchange,
                HttpStatus.UNAUTHORIZED,
                message
        );
    }

    // 403 Forbidden response
    private Mono<Void> forbidden(
            ServerWebExchange exchange,
            String message) {

        return writeError(
                exchange,
                HttpStatus.FORBIDDEN,
                message
        );
    }

    // Write JSON error response
    private Mono<Void> writeError(
            ServerWebExchange exchange,
            HttpStatus status,
            String message) {

        exchange.getResponse().setStatusCode(status);

        exchange.getResponse().getHeaders()
                .setContentType(MediaType.APPLICATION_JSON);

        String responseBody =
                "{\"status\":" + status.value()
                        + ",\"message\":\"" + message + "\"}";

        byte[] bytes = responseBody.getBytes(
                StandardCharsets.UTF_8
        );

        DataBuffer buffer = exchange.getResponse()
                .bufferFactory()
                .wrap(bytes);

        return exchange.getResponse()
                .writeWith(Mono.just(buffer));
    }
}
