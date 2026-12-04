package com.corebanking.ledger.service;

import com.corebanking.ledger.entity.LedgerEntryType;
import com.corebanking.ledger.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    public BigDecimal calculateBalance(UUID accountId) {
        return ledgerEntryRepository.calculateBalance(
                accountId,
                LedgerEntryType.CREDIT,
                LedgerEntryType.DEBIT
        );
    }
}
