package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.koperasi.auth.Role;
import id.koperasi.common.Idempotency;
import id.koperasi.common.Problem;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import id.koperasi.member.SavingsService.Receipt;
import id.koperasi.member.SavingsType;
import id.koperasi.report.JournalService;
import id.koperasi.report.ReportService;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class LedgerTest extends IntegrationTest {
    @Autowired JournalService journal;
    @Autowired ReportService reports;
    @Autowired Idempotency idempotency;

    private long post(Line... lines) {
        return transaction.execute(_ -> ledger.post(new NewEntry(TODAY, EntryKind.OPENING, "Tes", null, null, null, null), List.of(lines)));
    }

    @Test
    void staysBalancedAfterHundredsOfRandomTransactions() {
        fund(50_000_000);
        var random = new Random(7);
        var officer = person(Role.OFFICER);
        var manager = person(Role.MANAGER);
        var members = List.of(saver(officer), saver(officer), saver(officer));
        int done = 0;
        for (int i = 0; i < 400; i++) {
            long member = members.get(random.nextInt(3)).memberId();
            long amount = random.nextLong(1_000, 500_000);
            try {
                var receipt = random.nextInt(5) < 3 ? savings.deposit(officer, member, SavingsType.VOLUNTARY, amount, TODAY)
                    : savings.withdraw(officer, member, amount, TODAY);
                if (random.nextInt(6) == 0) journal.reverse(manager, receipt.entryId(), "Tes", TODAY);
                done++;
            } catch (Problem refused) {
                // Not enough money: allowed to fail, but it must not leave anything behind.
            }
        }
        assertThat(done).isGreaterThan(200);
        var trial = reports.trialBalance(TODAY);
        assertThat(trial.totalDebit()).isEqualTo(trial.totalCredit()).isPositive();
        assertThat(jdbc.sql("select count(*) from (select entry_id from journal_lines group by entry_id having sum(debit) <> sum(credit)) bad")
            .query(Long.class).single()).isZero();
        assertThat(members).allSatisfy(member -> assertThat(savings.balances(member.memberId()).voluntary()).isNotNegative());
    }

    @Test
    void theDatabaseRefusesUnbalancedAndEmptyEntries() {
        assertThatThrownBy(() -> post(Line.debit(Account.CASH, 100), Line.credit(Account.CAPITAL, 99))).hasStackTraceContaining("is not balanced");
        assertThatThrownBy(() -> post()).hasStackTraceContaining("is not balanced");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "update journal_entries set description = 'x'", "delete from journal_entries", "truncate journal_entries cascade",
        "update journal_lines set debit = debit + 1 where debit > 0", "delete from journal_lines", "truncate journal_lines",
        "update audit_log set action = 'x'", "delete from audit_log", "truncate audit_log"})
    void theDatabaseRefusesEveryChangeToTheBooks(String statement) {
        post(Line.debit(Account.CASH, 1), Line.credit(Account.CAPITAL, 1));
        assertThatThrownBy(() -> jdbc.sql(statement).update()).hasStackTraceContaining("can only be added");
    }

    @Test
    void nobodyCanAddLinesToAnOldEntry() {
        long id = post(Line.debit(Account.CASH, 100), Line.credit(Account.CAPITAL, 100));
        assertThatThrownBy(() -> jdbc.sql("insert into journal_lines (entry_id, account_code, debit) values (?, '1101', 5)").param(id).update())
            .hasStackTraceContaining("already closed");
    }

    @Test
    void simultaneousWithdrawalsCannotOverdraw() throws Exception {
        var officer = person(Role.OFFICER);
        long member = saver(officer).memberId();
        savings.deposit(officer, member, SavingsType.VOLUNTARY, 100_000, TODAY);
        var errors = together(20, () -> savings.withdraw(officer, member, 60_000, TODAY));
        assertThat(errors.stream().filter(Objects::isNull)).hasSize(1);
        assertThat(errors.stream().filter(Objects::nonNull)).hasSize(19).allMatch(Problem.class::isInstance);
        assertThat(savings.balances(member).voluntary()).isEqualTo(40_000);
    }

    @Test
    void theSameKeyIsProcessedOnce() throws Exception {
        var officer = person(Role.OFFICER);
        long member = saver(officer).memberId();
        var key = UUID.randomUUID();
        var errors = together(10, () -> idempotency.once(officer, key, "setor 25000", Receipt.class,
            () -> savings.deposit(officer, member, SavingsType.VOLUNTARY, 25_000, TODAY)));
        assertThat(errors).containsOnlyNulls();
        assertThat(savings.balances(member).voluntary()).isEqualTo(25_000);
        assertThatThrownBy(() -> idempotency.once(officer, key, "setor 99000", Receipt.class, () -> null)).hasMessageContaining("409");
    }

    @Test
    void aFailedRequestCanBeTriedAgainWithTheSameKey() {
        var officer = person(Role.OFFICER);
        long member = saver(officer).memberId();
        var key = UUID.randomUUID();
        assertThatThrownBy(() -> idempotency.once(officer, key, "tarik", Receipt.class, () -> savings.withdraw(officer, member, 5_000, TODAY)))
            .isInstanceOf(Problem.class);
        savings.deposit(officer, member, SavingsType.VOLUNTARY, 5_000, TODAY);
        idempotency.once(officer, key, "tarik", Receipt.class, () -> savings.withdraw(officer, member, 5_000, TODAY));
        assertThat(savings.balances(member).voluntary()).isZero();
    }

    @Test
    void aMistakeIsCorrectedWithOneMirroredEntry() throws Exception {
        var officer = person(Role.OFFICER);
        var manager = person(Role.MANAGER);
        long member = saver(officer).memberId();
        long entry = savings.deposit(officer, member, SavingsType.VOLUNTARY, 70_000, TODAY).entryId();
        var errors = together(5, () -> journal.reverse(manager, entry, "Salah anggota", TODAY));
        assertThat(errors.stream().filter(Objects::isNull)).hasSize(1);
        assertThat(savings.balances(member).voluntary()).isZero();
        var original = journal.get(entry);
        assertThat(original.lines()).extracting(JournalService.EntryLine::debit).containsExactly(70_000L, 0L);
        assertThat(journal.get(original.reversedById()).lines()).extracting(JournalService.EntryLine::credit).containsExactly(70_000L, 0L);
    }

    @Test
    void aDepositThatWasSpentCannotBeReversed() {
        var officer = person(Role.OFFICER);
        long member = saver(officer).memberId();
        long entry = savings.deposit(officer, member, SavingsType.VOLUNTARY, 70_000, TODAY).entryId();
        savings.withdraw(officer, member, 70_000, TODAY);
        assertThatThrownBy(() -> journal.reverse(person(Role.MANAGER), entry, "Tes", TODAY)).isInstanceOf(Problem.class);
        assertThat(savings.balances(member).voluntary()).isZero();
    }
}
