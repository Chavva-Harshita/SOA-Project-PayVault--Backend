
package com.wallet.auth.service;

import com.wallet.auth.entity.User;
import com.wallet.auth.exception.InvalidCredentialsException;
import com.wallet.auth.exception.UserAlreadyExistsException;
import com.wallet.auth.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerUserSuccessfully() {
        when(userRepository.existsByUsername("testuser")).thenReturn(false);
        when(userRepository.existsByEmail("test@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("hashedPassword");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User user = authService.register(
                "testuser", "test@gmail.com", "Password@123"
        );

        assertThat(user.getUsername()).isEqualTo("testuser");
        assertThat(user.getEmail()).isEqualTo("test@gmail.com");
        assertThat(user.getPassword()).isEqualTo("hashedPassword");
        assertThat(user.getRole()).isEqualTo("USER");

        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("testuser")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register("testuser", "test@gmail.com", "Password@123")
        ).isInstanceOf(UserAlreadyExistsException.class)
         .hasMessage("Username already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByUsername("testuser")).thenReturn(false);
        when(userRepository.existsByEmail("test@gmail.com")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register("testuser", "test@gmail.com", "Password@123")
        ).isInstanceOf(UserAlreadyExistsException.class)
         .hasMessage("Email already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "hashedPassword", "USER"
        );

        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "hashedPassword"))
                .thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("sample-jwt-token");

        String token = authService.login("testuser", "Password@123");

        assertThat(token).isEqualTo("sample-jwt-token");
        verify(jwtService).generateToken(user);
    }

    @Test
    void loginRejectsIncorrectPassword() {
        User user = new User(
                "testuser", "test@gmail.com", "hashedPassword", "USER"
        );

        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongPassword", "hashedPassword"))
                .thenReturn(false);

        assertThatThrownBy(() ->
                authService.login("testuser", "wrongPassword")
        ).isInstanceOf(InvalidCredentialsException.class)
         .hasMessage("Invalid username or password");

        verify(jwtService, never()).generateToken(any(User.class));
    }

    @Test
    void loginRejectsNonexistentUser() {
        when(userRepository.findByUsername("unknown"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                authService.login("unknown", "Password@123")
        ).isInstanceOf(InvalidCredentialsException.class)
         .hasMessage("Invalid username or password");
    }

    @Test
    void getUserByUsernameSuccessfully() {
        User user = new User(
                "testuser", "test@gmail.com", "hashedPassword", "USER"
        );

        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));

        User result = authService.getUserByUsername("testuser");

        assertThat(result.getUsername()).isEqualTo("testuser");
    }

    @Test
    void getAllUsersSuccessfully() {
        List<User> users = List.of(
                new User("user1", "user1@gmail.com", "hash1", "USER"),
                new User("admin", "admin@gmail.com", "hash2", "ADMIN")
        );

        when(userRepository.findAll()).thenReturn(users);

        List<User> result = authService.getAllUsers();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(User::getRole)
                .containsExactly("USER", "ADMIN");
    }
}
