
package com.agriculture.gateway.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminControllerTesting {

    private AdminController adminController;

    private static final String SECRET =
            "my-super-secret-key-for-jwt-testing-123456";

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(
                SECRET.getBytes(StandardCharsets.UTF_8)
        );
    }

    @BeforeEach
    void setUp() {
        adminController = new AdminController();

        ReflectionTestUtils.setField(
                adminController,
                "secret",
                SECRET
        );
    }

    // Generate JWT token
    private String generateToken(String role) {

        return Jwts.builder()
                .subject("testuser")
                .claim("userId", 1L)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(
                        new Date(System.currentTimeMillis() + 60000)
                )
                .signWith(getKey())
                .compact();
    }

    // POSITIVE TEST CASE 1
    // Admin should access Admin API
    @Test
    void adminShouldAccessAdminAPI() {

        String token = generateToken("ADMIN");

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/admin/test")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                );

        var response = adminController.adminTest(exchange);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        assertEquals(
                "Welcome Admin! Admin access granted.",
                response.getBody()
        );
    }

    // POSITIVE TEST CASE 2
    // Admin should receive success message
    @Test
    void adminShouldReceiveSuccessMessage() {

        String token = generateToken("ADMIN");

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/admin/test")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                );

        var response = adminController.adminTest(exchange);

        assertEquals(200, response.getStatusCode().value());

        assertEquals(
                "Welcome Admin! Admin access granted.",
                response.getBody()
        );
    }

    // NEGATIVE TEST CASE 1
    // Farmer should not access Admin API
    @Test
    void farmerShouldNotAccessAdminAPI() {

        String token = generateToken("FARMER");

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/admin/test")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                );

        var response = adminController.adminTest(exchange);

        assertEquals(
                HttpStatus.FORBIDDEN,
                response.getStatusCode()
        );

        assertEquals(
                "Access Denied: Admin access required",
                response.getBody()
        );
    }

    // NEGATIVE TEST CASE 2
    // Missing token should return 401
    @Test
    void requestWithoutTokenShouldReturnUnauthorized() {

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/admin/test")
                );

        var response = adminController.adminTest(exchange);

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                response.getStatusCode()
        );

        assertEquals(
                "Unauthorized: Token required",
                response.getBody()
        );
    }

    // NEGATIVE TEST CASE 3
    // Invalid token should return 401
    @Test
    void invalidTokenShouldReturnUnauthorized() {

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/admin/test")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer invalid.token.value"
                                )
                );

        var response = adminController.adminTest(exchange);

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                response.getStatusCode()
        );

        assertEquals(
                "Unauthorized: Invalid or expired token",
                response.getBody()
        );
    }

    // DEMO FAILURE TEST CASE
    // Intentional assertion failure to demonstrate red color
    @Test
    void demoFailureTest() {

        String expected = "Admin";
        String actual = "Farmer";

        assertEquals(expected, actual);
    }
}
