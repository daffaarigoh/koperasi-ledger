package id.koperasi.ledger;

import id.koperasi.common.Problem;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only place that writes journal entries. PostgreSQL refuses entries that do not balance,
 * and refuses every change to entries that exist.
 */
@Component
public class Ledger {
    public record Line(String account, long debit, long credit) {
        public static Line debit(String account, long amount) {
            return new Line(account, amount, 0);
        }

        public static Line credit(String account, long amount) {
            return new Line(account, 0, amount);
        }
    }

    public record NewEntry(LocalDate date, EntryKind kind, String description, Long memberId, Long loanId, Long reversesId, Long userId) {}

    private final JdbcClient jdbc;

    Ledger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Saves one entry. The cash account is locked, so money movements happen one after the other and
     * cash can never go below zero. Callers lock the loan first and then the member, always in that order.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long post(NewEntry entry, List<Line> lines) {
        jdbc.sql("select code from accounts where code = ? for update").param(Account.CASH).query(String.class).single();
        long id = jdbc.sql("""
                insert into journal_entries (entry_date, kind, description, member_id, loan_id, reverses_id, created_by)
                values (?, ?, ?, ?, ?, ?, ?) returning id""")
            .params(entry.date, entry.kind.name(), entry.description, entry.memberId, entry.loanId, entry.reversesId, entry.userId)
            .query(Long.class).single();
        for (var line : lines) {
            if (line.debit == 0 && line.credit == 0) continue;
            jdbc.sql("insert into journal_lines (entry_id, account_code, debit, credit) values (?, ?, ?, ?)")
                .params(id, line.account, line.debit, line.credit).update();
        }
        if (balance(Account.CASH) < 0) throw Problem.conflict("Kas koperasi tidak cukup untuk transaksi ini.");
        return id;
    }

    /** Debit minus credit, so an asset such as cash is positive. */
    private long balance(String account) {
        return jdbc.sql("select coalesce(sum(debit - credit), 0) from journal_lines where account_code = ?")
            .param(account).query(Long.class).single();
    }

    /** What the cooperative owes a member on one savings account. */
    public long savings(long memberId, String account) {
        return jdbc.sql("""
                select coalesce(sum(credit - debit), 0) from journal_lines
                join journal_entries on journal_entries.id = entry_id
                where member_id = ? and account_code = ?""")
            .params(memberId, account).query(Long.class).single();
    }

    /** Members are locked before their balance is read, so two withdrawals cannot spend the same money. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockMember(long memberId) {
        jdbc.sql("select id from members where id = ? for update").param(memberId).query(Long.class).optional()
            .orElseThrow(() -> Problem.notFound("Anggota tidak ditemukan."));
    }
}
