
package com.wallet.transaction.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.transaction.client.LedgerClient;
import com.wallet.transaction.client.WalletClient;
import com.wallet.transaction.dto.SendMoneyRequest;
import com.wallet.transaction.dto.TransactionResponse;
import com.wallet.transaction.entity.Transaction;
import com.wallet.transaction.repository.TransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private WalletClient walletClient;

    @Mock
    private LedgerClient ledgerClient;

    private TransactionService transactionService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String TOKEN = "Bearer test-token";

    @BeforeEach
    void setUp() {
        transactionService = new TransactionService(
                transactionRepository,
                walletClient,
                ledgerClient,
                objectMapper
        );
    }

    private SendMoneyRequest request(Long receiver, String amount) {
        SendMoneyRequest request = new SendMoneyRequest();
        request.setReceiverWalletId(receiver);
        request.setAmount(amount == null ? null : new BigDecimal(amount));
        request.setDescription("Test transfer");
        return request;
    }

    private String walletJson(Long id, String balance, String status) {
        return """
                {
                    "id": %d,
                    "balance": %s,
                    "status": "%s"
                }
                """.formatted(id, balance, status);
    }

    private void mockSuccessfulTransfer() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn(walletJson(1L, "1000.00", "ACTIVE"));

        when(walletClient.getWallet(2L, TOKEN))
                .thenReturn(walletJson(2L, "500.00", "ACTIVE"));

        when(walletClient.debit(eq(1L), eq(TOKEN), anyString()))
                .thenReturn(walletJson(1L, "800.00", "ACTIVE"));

        when(walletClient.deposit(eq(2L), eq(TOKEN), anyString()))
                .thenReturn(walletJson(2L, "700.00", "ACTIVE"));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void sendMoneySuccessfully() {
        mockSuccessfulTransfer();

        TransactionResponse response =
                transactionService.sendMoney(1L, request(2L, "200"), TOKEN);

        assertThat(response.getSenderWalletId()).isEqualTo(1L);
        assertThat(response.getReceiverWalletId()).isEqualTo(2L);
        assertThat(response.getAmount()).isEqualByComparingTo("200");
        assertThat(response.getStatus()).isEqualTo("SUCCESS");

        verify(walletClient).debit(eq(1L), eq(TOKEN), anyString());
        verify(walletClient).deposit(eq(2L), eq(TOKEN), anyString());
        verify(transactionRepository).save(any(Transaction.class));
        verify(ledgerClient, times(2)).createEntry(
                any(), any(), anyString(), any(), any()
        );
    }

    @Test
    void rejectMissingReceiverWalletId() {
        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(null, "100"), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Receiver wallet ID is required");
    }

    @Test
    void rejectNullAmount() {
        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, null), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
    }

    @Test
    void rejectZeroAmount() {
        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "0"), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
    }

    @Test
    void rejectNegativeAmount() {
        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "-50"), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amount must be greater than zero");
    }

    @Test
    void rejectSameSenderAndReceiver() {
        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(1L, "100"), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Sender and receiver wallets must be different");
    }

    @Test
    void rejectInsufficientBalance() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn(walletJson(1L, "50.00", "ACTIVE"));

        when(walletClient.getWallet(2L, TOKEN))
                .thenReturn(walletJson(2L, "500.00", "ACTIVE"));

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "100"), TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient balance");

        verify(walletClient, never()).debit(anyLong(), anyString(), anyString());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void rejectInactiveSenderWallet() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn(walletJson(1L, "500.00", "FROZEN"));

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "100"), TOKEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Sender wallet is inactive");

        verify(walletClient, never()).debit(anyLong(), anyString(), anyString());
    }

    @Test
    void rejectInactiveReceiverWallet() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn(walletJson(1L, "500.00", "ACTIVE"));

        when(walletClient.getWallet(2L, TOKEN))
                .thenReturn(walletJson(2L, "500.00", "FROZEN"));

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "100"), TOKEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Receiver wallet is inactive");

        verify(walletClient, never()).debit(anyLong(), anyString(), anyString());
    }

    @Test
    void rejectMissingSenderWallet() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn("""
                        {"balance": 500.00, "status": "ACTIVE"}
                        """);

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "100"), TOKEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Sender wallet not found");
    }

    @Test
    void rejectInvalidWalletServiceResponse() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn("invalid-json");

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "100"), TOKEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Invalid response received from Wallet Service");
    }

    @Test
    void compensateSenderWhenReceiverCreditFails() {
        when(walletClient.getWallet(1L, TOKEN))
                .thenReturn(walletJson(1L, "500.00", "ACTIVE"));

        when(walletClient.getWallet(2L, TOKEN))
                .thenReturn(walletJson(2L, "200.00", "ACTIVE"));

        when(walletClient.debit(eq(1L), eq(TOKEN), anyString()))
                .thenReturn(walletJson(1L, "300.00", "ACTIVE"));

        when(walletClient.deposit(eq(2L), eq(TOKEN), anyString()))
                .thenThrow(new RuntimeException("Credit failed"));

        assertThatThrownBy(() ->
                transactionService.sendMoney(1L, request(2L, "200"), TOKEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Receiver credit failed. Sender debit was compensated.");

        verify(walletClient).deposit(eq(1L), eq(TOKEN), anyString());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void getAllTransactionsSuccessfully() {
        Transaction transaction = new Transaction();
        transaction.setSenderWalletId(1L);
        transaction.setReceiverWalletId(2L);
        transaction.setAmount(new BigDecimal("100"));
        transaction.setStatus("SUCCESS");
        transaction.setDescription("Test");

        when(transactionRepository.findAll())
                .thenReturn(List.of(transaction));

        List<TransactionResponse> result =
                transactionService.getAllTransactions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void getTransactionsByWalletSuccessfully() {
        Transaction transaction = new Transaction();
        transaction.setSenderWalletId(1L);
        transaction.setReceiverWalletId(2L);
        transaction.setAmount(new BigDecimal("100"));
        transaction.setStatus("SUCCESS");

        when(transactionRepository
                .findBySenderWalletIdOrReceiverWalletId(1L, 1L))
                .thenReturn(List.of(transaction));

        List<TransactionResponse> result =
                transactionService.getTransactions(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSenderWalletId()).isEqualTo(1L);
    }

    @Test
    void getTransactionSuccessfully() {
        Transaction transaction = new Transaction();
        transaction.setSenderWalletId(1L);
        transaction.setReceiverWalletId(2L);
        transaction.setAmount(new BigDecimal("100"));
        transaction.setStatus("SUCCESS");

        when(transactionRepository.findById(1L))
                .thenReturn(Optional.of(transaction));

        TransactionResponse response =
                transactionService.getTransaction(1L);

        assertThat(response.getAmount()).isEqualByComparingTo("100");
        assertThat(response.getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void rejectTransactionNotFound() {
        when(transactionRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                transactionService.getTransaction(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Transaction not found");
    }
}
