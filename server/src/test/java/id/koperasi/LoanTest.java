package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import id.koperasi.common.Problem;
import id.koperasi.loan.Status;
import id.koperasi.report.JournalService;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LoanTest extends IntegrationTest {
    @Autowired JournalService journal;
    CurrentUser officer;
    CurrentUser manager;
    CurrentUser member;

    @BeforeEach
    void people() {
        fund(20_000_000);
        officer = person(Role.OFFICER);
        manager = person(Role.MANAGER);
        member = saver(officer);
    }

    private long active() {
        long id = submitted(member);
        loans.check(officer, id, "Baik", TODAY);
        loans.approve(manager, id, TODAY);
        loans.disburse(officer, id, TODAY);
        return id;
    }

    @Test
    void goesFromRequestToPaidOff() {
        long id = active();
        for (int i = 0; i < 3; i++) {
            var loan = loans.get(officer, id, TODAY);
            loans.pay(officer, id, loan.installments().get(i).total(), TODAY);
        }
        assertThat(loans.get(officer, id, TODAY).loan().status()).isEqualTo(Status.PAID);
        assertThat(jdbc.sql("select sum(debit - credit) from journal_lines join journal_entries on journal_entries.id = entry_id where loan_id = ? and account_code = '1201'")
            .param(id).query(Long.class).single()).isZero();
        assertThatThrownBy(() -> loans.pay(officer, id, 343_333, TODAY)).isInstanceOf(Problem.class);
        submitted(member);
    }

    @Test
    void staffCannotProcessTheirOwnLoan() {
        var boss = person(Role.MANAGER);
        id.koperasi.member.SavingsType type = id.koperasi.member.SavingsType.PRINCIPAL;
        savings.deposit(officer, boss.memberId(), type, 100_000, TODAY);
        long id = submitted(boss);
        loans.check(officer, id, "Baik", TODAY);
        assertThatThrownBy(() -> loans.approve(boss, id, TODAY)).hasMessageContaining("403");
        assertThatThrownBy(() -> loans.reject(boss, id, "Tes", TODAY)).hasMessageContaining("403");
        assertThatThrownBy(() -> savings.deposit(officer, officer.memberId(), type, 100_000, TODAY)).hasMessageContaining("403");
    }

    @Test
    void theDatabaseItselfWantsDifferentPeople() {
        long id = submitted(member);
        loans.check(officer, id, "Baik", TODAY);
        for (long user : new long[] {officer.id(), member.id()}) {
            assertThatThrownBy(() -> jdbc.sql("update loans set status = 'APPROVED', approved_by = ? where id = ?").params(user, id).update())
                .hasStackTraceContaining("loans_four_eyes");
        }
        assertThatThrownBy(() -> jdbc.sql("update loans set status = 'ACTIVE' where id = ?").param(id).update())
            .hasStackTraceContaining("loans_steps_in_order");
    }

    @Test
    void stepsCannotBeSkippedOrRepeated() throws Exception {
        long id = submitted(member);
        assertThatThrownBy(() -> loans.approve(manager, id, TODAY)).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> loans.disburse(officer, id, TODAY)).isInstanceOf(Problem.class);
        loans.check(officer, id, "Baik", TODAY);
        loans.approve(manager, id, TODAY);
        var errors = together(8, () -> loans.disburse(officer, id, TODAY));
        assertThat(errors.stream().filter(Objects::isNull)).hasSize(1);
        assertThat(jdbc.sql("select count(*) from journal_entries where loan_id = ?").param(id).query(Long.class).single()).isOne();
    }

    @Test
    void aMemberHasOneOpenLoanAtATime() throws Exception {
        var errors = together(6, () -> submitted(member));
        assertThat(errors.stream().filter(Objects::isNull)).hasSize(1);
        var newcomer = person(Role.MEMBER);
        assertThatThrownBy(() -> submitted(newcomer)).isInstanceOf(Problem.class);
    }

    @Test
    void theSameInstallmentIsNotPaidTwiceAtOnce() throws Exception {
        long id = active();
        // All officers see the same first installment. The amounts are equal, so a second payment covers the next month.
        together(10, () -> loans.pay(officer, id, 343_333, TODAY));
        var paid = loans.get(officer, id, TODAY).installments().stream().filter(item -> item.paidOn() != null).toList();
        assertThat(paid).hasSize(2);
        assertThat(jdbc.sql("select count(*) from journal_entries where loan_id = ? and kind = 'INSTALLMENT'").param(id).query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void latePaymentsIncludeThePenalty() {
        long id = active();
        var late = TODAY.plusMonths(1).plusDays(13);
        assertThatThrownBy(() -> loans.pay(officer, id, 343_333, late)).isInstanceOf(Problem.class);
        var paid = loans.pay(officer, id, 343_333 + 3_433, late).installments().getFirst();
        assertThat(paid.penalty()).isEqualTo(3_433);
        assertThat(paid.daysLate()).isEqualTo(13);
    }

    @Test
    void onlyTheLatestPaymentCanBeReversed() {
        long id = active();
        loans.pay(officer, id, 343_333, TODAY);
        loans.pay(officer, id, 343_333, TODAY);
        loans.pay(officer, id, 343_334, TODAY);
        var entries = jdbc.sql("select entry_id from installments where loan_id = ? order by number").param(id).query(Long.class).list();
        assertThatThrownBy(() -> journal.reverse(manager, entries.getFirst(), "Tes", TODAY)).isInstanceOf(Problem.class);
        journal.reverse(manager, entries.getLast(), "Salah catat", TODAY);
        var loan = loans.get(officer, id, TODAY);
        assertThat(loan.loan().status()).isEqualTo(Status.ACTIVE);
        assertThat(loan.installments().getLast().paidOn()).isNull();
        assertThatThrownBy(() -> journal.reverse(manager, entries.getLast(), "Tes", TODAY)).isInstanceOf(Problem.class);
    }

    @Test
    void cashCannotGoBelowZero() {
        long cash = jdbc.sql("select sum(debit - credit) from journal_lines where account_code = '1101'").query(Long.class).single();
        transaction.executeWithoutResult(status -> {
            var lines = java.util.List.of(id.koperasi.ledger.Ledger.Line.debit("3201", cash + 1), id.koperasi.ledger.Ledger.Line.credit("1101", cash + 1));
            assertThatThrownBy(() -> ledger.post(new id.koperasi.ledger.Ledger.NewEntry(TODAY, id.koperasi.ledger.EntryKind.OPENING, "Tes", null, null, null, null), lines))
                .isInstanceOf(Problem.class);
            status.setRollbackOnly();
        });
    }
}
