
package com.wallet.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.auth.config.SecurityConfig;
import com.wallet.auth.dto.AuthResponse;
import com.wallet.auth.entity.User;
import com.wallet.auth.service.AuthService;
import com.wallet.auth.service.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private JwtService jwtService;

    @Test
    void registerSuccessfully() throws Exception {
        User user = new User(
                "testuser", "test@gmail.com", "hashedPassword", "USER"
        );

        when(authService.register(
                "testuser", "test@gmail.com", "Password@123"
        )).thenReturn(user);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "username": "testuser",
                        "email": "test@gmail.com",
                        "password": "Password@123"
                    }
                    """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("testuser"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void rejectInvalidRegistration() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "username": "",
                        "email": "invalid-email",
                        "password": "123"
                    }
                    """))
                .andExpect(status().isBadRequest());

        verify(authService, never())
                .register(anyString(), anyString(), anyString());
    }

    @Test
    void loginSuccessfully() throws Exception {
        when(authService.login("testuser", "Password@123"))
                .thenReturn("sample-jwt-token");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "username": "testuser",
                        "password": "Password@123"
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(content().string("sample-jwt-token"));
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getCurrentUserSuccessfully() throws Exception {
        User user = new User(
                "testuser", "test@gmail.com", "hashedPassword", "USER"
        );

        when(authService.getUserByUsername("testuser"))
                .thenReturn(user);

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("testuser"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void rejectUserAccessToAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/auth/admin/users"))
                .andExpect(status().isForbidden());

        verify(authService, never()).getAllUsers();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void allowAdminAccessToAdminEndpoint() throws Exception {
        List<User> users = List.of(
                new User("testuser", "test@gmail.com", "hash", "USER"),
                new User("admin", "admin@gmail.com", "hash", "ADMIN")
        );

        when(authService.getAllUsers()).thenReturn(users);

        mockMvc.perform(get("/api/auth/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].role").value("ADMIN"));
    }

    @Test
    void rejectUnauthenticatedAccessToProfile() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }
}
