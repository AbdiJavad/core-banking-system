package com.corebanking.ledger;

import com.corebanking.ledger.entity.LedgerEntryType;
import com.corebanking.ledger.repository.LedgerEntryRepository;
import com.corebanking.ledger.service.LedgerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    private LedgerService ledgerService;

    @BeforeEach
    void setUp() {
        ledgerService = new LedgerService(ledgerEntryRepository);
    }

    @Test
    void shouldCalculateAccountBalance() {
        UUID accountId = UUID.randomUUID();

        when(ledgerEntryRepository.calculateBalance(
                accountId,
                LedgerEntryType.CREDIT,
                LedgerEntryType.DEBIT
        )).thenReturn(new BigDecimal("750.00"));

        BigDecimal balance = ledgerService.calculateBalance(accountId);

        assertEquals(0, new BigDecimal("750.00").compareTo(balance));

        verify(ledgerEntryRepository).calculateBalance(
                accountId,
                LedgerEntryType.CREDIT,
                LedgerEntryType.DEBIT
        );
    }

    @Test
    void shouldReturnZeroWhenAccountHasNoLedgerEntries() {
        UUID accountId = UUID.randomUUID();

        when(ledgerEntryRepository.calculateBalance(
                accountId,
                LedgerEntryType.CREDIT,
                LedgerEntryType.DEBIT
        )).thenReturn(BigDecimal.ZERO);

        BigDecimal balance = ledgerService.calculateBalance(accountId);

        assertEquals(0, BigDecimal.ZERO.compareTo(balance));
    }
}
