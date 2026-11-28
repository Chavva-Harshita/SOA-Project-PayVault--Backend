package com.wallet.transaction.client;

import com.wallet.transaction.entity.LedgerEntry;
import com.wallet.transaction.repository.LedgerEntryRepository;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class LedgerClient {

    private final LedgerEntryRepository ledgerRepository;

    public LedgerClient(LedgerEntryRepository ledgerRepository) {
        this.ledgerRepository = ledgerRepository;
    }

    public String createEntry(
            Long transactionId,
            Long walletId,
            String entryType,
            BigDecimal amount,
            BigDecimal balanceAfter) {

        LedgerEntry entry = new LedgerEntry();

        entry.setTransactionId(transactionId);
        entry.setWalletId(walletId);
        entry.setEntryType(entryType);
        entry.setAmount(amount);
        entry.setBalanceAfter(balanceAfter);
        entry.setCreatedAt(LocalDateTime.now());

        ledgerRepository.save(entry);

        return "Ledger entry saved successfully";
    }
}