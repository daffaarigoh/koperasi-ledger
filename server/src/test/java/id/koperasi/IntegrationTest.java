package id.koperasi;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import id.koperasi.loan.LoanService;
import id.koperasi.loan.Method;
import id.koperasi.member.SavingsService;
import id.koperasi.member.SavingsType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Shared by all tests that need the real database. Every test makes its own people. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(IntegrationTest.Database.class)
abstract class IntegrationTest {
    static final LocalDate TODAY = LocalDate.now(java.time.ZoneId.of("Asia/Jakarta"));

    @TestConfiguration
    static class Database {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:18-alpine");
        }
    }

    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transaction;
    @Autowired MockMvc http;
    @Autowired Ledger ledger;
    @Autowired SavingsService savings;
    @Autowired LoanService loans;

    /** A user with a member account, except for auditors. */
    CurrentUser person(Role role) {
        var tag = UUID.randomUUID().toString();
        Long member = role == Role.AUDITOR ? null
            : jdbc.sql("insert into members (number, name, department, joined_on) values (?, 'Tes', 'Tes', ?) returning id")
                .params(tag, TODAY).query(Long.class).single();
        long id = jdbc.sql("insert into users (email, password_hash, name, role, member_id) values (?, 'x', 'Tes', ?, ?) returning id")
            .params(tag + "@example.com", role.name(), member).query(Long.class).single();
        return new CurrentUser(id, "Tes", tag + "@example.com", role, member, "x", false);
    }

    /** Puts enough cash in the cooperative to lend out. */
    void fund(long amount) {
        transaction.executeWithoutResult(_ -> ledger.post(new NewEntry(TODAY, EntryKind.OPENING, "Modal tes", null, null, null, null),
            List.of(Line.debit(Account.CASH, amount), Line.credit(Account.CAPITAL, amount))));
    }

    /** A member who paid the principal savings, so they may borrow. */
    CurrentUser saver(CurrentUser officer) {
        var member = person(Role.MEMBER);
        savings.deposit(officer, member.memberId(), SavingsType.PRINCIPAL, SavingsService.PRINCIPAL_AMOUNT, TODAY);
        return member;
    }

    long submitted(CurrentUser member) {
        return loans.submit(member, 1_000_000, 3, Method.FLAT, "Tes", TODAY).loan().id();
    }

    /** Runs all tasks at the same moment and returns the errors, with null for each success. */
    static <T> List<Throwable> together(int count, Callable<T> task) throws InterruptedException {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var running = new ArrayList<Future<T>>();
            for (int i = 0; i < count; i++) {
                running.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            var errors = new ArrayList<Throwable>();
            for (var item : running) {
                try {
                    item.get();
                    errors.add(null);
                } catch (ExecutionException error) {
                    errors.add(error.getCause());
                }
            }
            return errors;
        }
    }
}
