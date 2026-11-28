
package com.wallet.wallet.controller;
import com.wallet.wallet.security.JwtAuthenticationFilter;
import com.wallet.wallet.dto.WalletResponse;
import com.wallet.wallet.service.WalletService;
import com.wallet.wallet.security.SecurityConfig;
import com.wallet.wallet.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WalletController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class
})
@TestPropertySource(properties =
        "wallet.internal.service-secret=test-secret")
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WalletService walletService;
    
    @MockBean
    private JwtService jwtService;

    private UsernamePasswordAuthenticationToken userAuth() {
        return new UsernamePasswordAuthenticationToken(
                1L, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }

    private UsernamePasswordAuthenticationToken adminAuth() {
        return new UsernamePasswordAuthenticationToken(
                2L, null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
    }

    private WalletResponse walletResponse() {
        return new WalletResponse(
                10L, 1L, new BigDecimal("500.00"),
                "INR", "ACTIVE", LocalDateTime.now()
        );
    }

    @Test
    void createWalletSuccessfully() throws Exception {
        when(walletService.createWallet(any()))
                .thenReturn(walletResponse());

        mockMvc.perform(post("/wallet")
                .with(authentication(userAuth()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "userId": 999,
                        "currency": "INR"
                    }
                    """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.balance").value(500.00));

        verify(walletService).createWallet(argThat(
                request -> request.getUserId().equals(1L)
        ));
    }
    @Test
    void debitUsesAuthenticatedUserId() throws Exception {
        when(walletService.debit(eq(1L), any()))
                .thenReturn(walletResponse());

        mockMvc.perform(post("/wallet/debit")
                .with(authentication(userAuth()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "amount": 100.00
                    }
                    """))
                .andExpect(status().isOk());

        verify(walletService).debit(eq(1L), any());
    }

    @Test
    void debitRejectsUnauthenticatedUser() throws Exception {
        mockMvc.perform(post("/wallet/debit")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "amount": 100.00
                    }
                    """))
                .andExpect(status().isUnauthorized());

        verify(walletService, never()).debit(anyLong(), any());
    }

    @Test
    void getOwnWalletSuccessfully() throws Exception {
        when(walletService.getWallet(1L))
                .thenReturn(walletResponse());

        mockMvc.perform(get("/wallet")
                .with(authentication(userAuth())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.currency").value("INR"));
    }

    @Test
    void getBalanceSuccessfully() throws Exception {
        when(walletService.getBalance(1L))
                .thenReturn(new BigDecimal("500.00"));

        mockMvc.perform(get("/wallet/balance")
                .with(authentication(userAuth())))
                .andExpect(status().isOk())
                .andExpect(content().string("500.00"));
    }

    @Test
    void depositSuccessfully() throws Exception {
        when(walletService.deposit(eq(1L), any()))
                .thenReturn(walletResponse());

        mockMvc.perform(post("/wallet/deposit")
                .with(authentication(userAuth()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "amount": 200.00
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.00));
    }

    @Test
    void allowAdminToViewAllWallets() throws Exception {
        when(walletService.getAllWallets())
                .thenReturn(List.of(walletResponse()));

        mockMvc.perform(get("/wallet/admin/all")
                .with(authentication(adminAuth())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void denyUserAccessToAllWallets() throws Exception {
        mockMvc.perform(get("/wallet/admin/all")
                .with(authentication(userAuth())))
                .andExpect(status().isForbidden());

        verify(walletService, never()).getAllWallets();
    }

    @Test
    void rejectUnauthenticatedWalletAccess() throws Exception {
        mockMvc.perform(get("/wallet"))
                .andExpect(status().isUnauthorized());
    }
}
