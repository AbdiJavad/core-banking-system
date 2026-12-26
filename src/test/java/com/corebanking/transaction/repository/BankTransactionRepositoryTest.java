package com.corebanking.transaction.repository;

import com.corebanking.account.entity.Account;
import com.corebanking.account.entity.AccountType;
import com.corebanking.customer.entity.Customer;
import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class BankTransactionRepositoryTest {

    @Autowired
    private BankTransactionRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldFindIncomingAndOutgoingTransactionsWithPagination() {
        Account account = createAccount("CUST-HISTORY-001", "ACC-HISTORY-001");
        Account otherAccount = createAccount("CUST-HISTORY-002", "ACC-HISTORY-002");
        Account unrelatedAccount = createAccount("CUST-HISTORY-003", "ACC-HISTORY-003");

        Instant olderDate = Instant.parse("2026-01-10T10:00:00Z");
        Instant newerDate = Instant.parse("2026-01-11T10:00:00Z");

        createTransaction(
                "HISTORY-OUT-001",
                account,
                otherAccount,
                olderDate,
                TransactionStatus.COMPLETED
        );

        createTransaction(
                "HISTORY-IN-001",
                otherAccount,
                account,
                newerDate,
                TransactionStatus.COMPLETED
        );

        createTransaction(
                "HISTORY-UNRELATED-001",
                otherAccount,
                unrelatedAccount,
                newerDate,
                TransactionStatus.COMPLETED
        );

        entityManager.flush();
        entityManager.clear();

        PageRequest firstPageRequest = PageRequest.of(
                0,
                1,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<BankTransaction> firstPage =
                repository.findAccountTransactionHistory(
                        account.getId(),
                        null,
                        null,
                        null,
                        firstPageRequest
                );

        assertThat(firstPage.getContent()).hasSize(1);
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);

        BankTransaction newestTransaction = firstPage.getContent().get(0);

        assertThat(newestTransaction.getCreatedAt()).isEqualTo(newerDate);
        assertThat(newestTransaction.getDestinationAccount().getId())
                .isEqualTo(account.getId());

        assertThat(entityManager.getEntityManagerFactory()
                .getPersistenceUnitUtil()
                .isLoaded(newestTransaction, "sourceAccount")).isTrue();

        assertThat(entityManager.getEntityManagerFactory()
                .getPersistenceUnitUtil()
                .isLoaded(newestTransaction, "destinationAccount")).isTrue();

        Page<BankTransaction> secondPage =
                repository.findAccountTransactionHistory(
                        account.getId(),
                        null,
                        null,
                        null,
                        PageRequest.of(
                                1,
                                1,
                                Sort.by(Sort.Direction.DESC, "createdAt")
                        )
                );

        assertThat(secondPage.getContent()).hasSize(1);

        BankTransaction oldestTransaction = secondPage.getContent().get(0);

        assertThat(oldestTransaction.getCreatedAt()).isEqualTo(olderDate);
        assertThat(oldestTransaction.getSourceAccount().getId())
                .isEqualTo(account.getId());
    }

    @Test
    void shouldApplyDateAndStatusFilters() {
        Account account = createAccount("CUST-FILTER-001", "ACC-FILTER-001");
        Account otherAccount = createAccount("CUST-FILTER-002", "ACC-FILTER-002");

        Instant firstDate = Instant.parse("2026-02-01T10:00:00Z");
        Instant secondDate = Instant.parse("2026-02-02T10:00:00Z");
        Instant thirdDate = Instant.parse("2026-02-03T10:00:00Z");

        createTransaction(
                "FILTER-001",
                account,
                otherAccount,
                firstDate,
                TransactionStatus.COMPLETED
        );

        createTransaction(
                "FILTER-002",
                otherAccount,
                account,
                secondDate,
                TransactionStatus.COMPLETED
        );

        createTransaction(
                "FILTER-003",
                account,
                otherAccount,
                thirdDate,
                TransactionStatus.FAILED
        );

        entityManager.flush();
        entityManager.clear();

        Page<BankTransaction> result =
                repository.findAccountTransactionHistory(
                        account.getId(),
                        secondDate,
                        thirdDate,
                        TransactionStatus.COMPLETED,
                        PageRequest.of(
                                0,
                                10,
                                Sort.by(Sort.Direction.DESC, "createdAt")
                        )
                );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getId()).isNotNull();
        assertThat(result.getContent().get(0).getCreatedAt())
                .isEqualTo(secondDate);
        assertThat(result.getContent().get(0).getStatus())
                .isEqualTo(TransactionStatus.COMPLETED);
    }

    private Account createAccount(String customerNumber, String accountNumber) {
        Customer customer = new Customer(
                customerNumber,
                "Test",
                "Customer"
        );

        entityManager.persist(customer);

        Account account = new Account(
                accountNumber,
                customer,
                AccountType.CURRENT,
                "EUR"
        );

        entityManager.persist(account);

        return account;
    }

    private void createTransaction(
            String idempotencyKey,
            Account sourceAccount,
            Account destinationAccount,
            Instant createdAt,
            TransactionStatus status
    ) {
        BankTransaction transaction = new BankTransaction(
                idempotencyKey,
                sourceAccount,
                destinationAccount,
                new BigDecimal("100.00"),
                "EUR",
                "Repository integration test"
        );

        transaction.setStatus(status);

        ReflectionTestUtils.setField(
                transaction,
                "createdAt",
                createdAt
        );

        entityManager.persist(transaction);
    }
}
