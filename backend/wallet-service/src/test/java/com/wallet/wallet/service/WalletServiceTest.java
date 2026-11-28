
package com.wallet.wallet.service;

import com.wallet.wallet.dto.CreateWalletRequest;
import com.wallet.wallet.dto.DepositRequest;
import com.wallet.wallet.dto.DebitRequest;
import com.wallet.wallet.dto.WalletResponse;
import com.wallet.wallet.entity.Wallet;
import com.wallet.wallet.repository.WalletRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private WalletService walletService;

    private Wallet createWallet(Long id, Long userId,
                                String balance, String status) {
        Wallet wallet = new Wallet(
                userId,
                new BigDecimal(balance),
                "INR",
                status,
                LocalDateTime.now()
        );
        wallet.setId(id);
        return wallet;
    }

    @Test
    void createWalletSuccessfully() {
        CreateWalletRequest request = new CreateWalletRequest();
        request.setUserId(1L);
        request.setCurrency("inr");

        when(walletRepository.existsByUserId(1L)).thenReturn(false);
        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> {
                    Wallet wallet = invocation.getArgument(0);
                    wallet.setId(10L);
                    return wallet;
                });

        WalletResponse response = walletService.createWallet(request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getUserId()).isEqualTo(1L);
        assertThat(response.getBalance()).isEqualByComparingTo("0");
        assertThat(response.getCurrency()).isEqualTo("INR");
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void rejectWalletCreationWithoutUserId() {
        CreateWalletRequest request = new CreateWalletRequest();
        request.setCurrency("INR");

        assertThatThrownBy(() -> walletService.createWallet(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User ID is required");
    }

    @Test
    void rejectWalletCreationWithoutCurrency() {
        CreateWalletRequest request = new CreateWalletRequest();
        request.setUserId(1L);

        assertThatThrownBy(() -> walletService.createWallet(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Currency is required");
    }

    @Test
    void rejectDuplicateWallet() {
        CreateWalletRequest request = new CreateWalletRequest();
        request.setUserId(1L);
        request.setCurrency("INR");

        when(walletRepository.existsByUserId(1L)).thenReturn(true);

        assertThatThrownBy(() -> walletService.createWallet(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Wallet already exists for this user");

        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void getWalletSuccessfully() {
        Wallet wallet = createWallet(10L, 1L, "500.00", "ACTIVE");

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));

        WalletResponse response = walletService.getWallet(1L);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getBalance()).isEqualByComparingTo("500.00");
    }

    @Test
    void getBalanceSuccessfully() {
        Wallet wallet = createWallet(10L, 1L, "750.00", "ACTIVE");

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));

        BigDecimal balance = walletService.getBalance(1L);

        assertThat(balance).isEqualByComparingTo("750.00");
    }

    @Test
    void depositSuccessfully() {
        Wallet wallet = createWallet(10L, 1L, "500.00", "ACTIVE");

        DepositRequest request = new DepositRequest();
        request.setAmount(new BigDecimal("200.00"));

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        WalletResponse response = walletService.deposit(1L, request);

        assertThat(response.getBalance()).isEqualByComparingTo("700.00");
        verify(walletRepository).save(wallet);
    }

    @Test
    void debitSuccessfully() {
        Wallet wallet = createWallet(10L, 1L, "500.00", "ACTIVE");

        DebitRequest request = new DebitRequest();
        request.setAmount(new BigDecimal("200.00"));

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        WalletResponse response = walletService.debit(1L, request);

        assertThat(response.getBalance()).isEqualByComparingTo("300.00");
    }

    @Test
    void rejectDebitWithInsufficientBalance() {
        Wallet wallet = createWallet(10L, 1L, "100.00", "ACTIVE");

        DebitRequest request = new DebitRequest();
        request.setAmount(new BigDecimal("200.00"));

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));

        assertThatThrownBy(() -> walletService.debit(1L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient balance");

        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void rejectDepositWithInvalidAmount() {
        DepositRequest request = new DepositRequest();
        request.setAmount(BigDecimal.ZERO);

        assertThatThrownBy(() -> walletService.deposit(1L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Deposit amount must be greater than zero");
    }

    @Test
    void rejectDebitWithNegativeAmount() {
        DebitRequest request = new DebitRequest();
        request.setAmount(new BigDecimal("-50.00"));

        assertThatThrownBy(() -> walletService.debit(1L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
    }

    @Test
    void rejectOperationOnInactiveWallet() {
        Wallet wallet = createWallet(10L, 1L, "500.00", "FROZEN");

        DepositRequest request = new DepositRequest();
        request.setAmount(new BigDecimal("100.00"));

        when(walletRepository.findByUserId(1L))
                .thenReturn(Optional.of(wallet));

        assertThatThrownBy(() -> walletService.deposit(1L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Wallet is not active");
    }

    @Test
    void rejectMissingWallet() {
        when(walletRepository.findByUserId(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletService.getWallet(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Wallet not found for user: 99");
    }

    @Test
    void getAllWalletsSuccessfully() {
        List<Wallet> wallets = List.of(
                createWallet(10L, 1L, "500.00", "ACTIVE"),
                createWallet(11L, 2L, "1000.00", "ACTIVE")
        );

        when(walletRepository.findAll()).thenReturn(wallets);

        List<WalletResponse> result = walletService.getAllWallets();

        assertThat(result).hasSize(2);
        assertThat(result)
                .extracting(WalletResponse::getUserId)
                .containsExactly(1L, 2L);
    }
}
