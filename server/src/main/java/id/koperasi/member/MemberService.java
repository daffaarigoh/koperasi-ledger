package id.koperasi.member;

import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Audit;
import id.koperasi.common.Problem;
import id.koperasi.ledger.EntryKind;
import id.koperasi.loan.LoanService;
import id.koperasi.loan.LoanViews.LoanRow;
import id.koperasi.member.SavingsService.Balances;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {
    public record MemberRow(long id, String number, String name, String department, LocalDate joinedOn, long savings, long owed) {}

    /** One line of a member's passbook. {@code savings} and {@code loan} say how each balance changed. */
    public record Movement(long entryId, LocalDate date, EntryKind kind, String description, long savings, long loan) {}

    public record MemberView(MemberRow member, Balances balances, List<LoanRow> loans, List<Movement> movements) {}

    public record Statement(String cooperative, MemberRow member, LocalDate from, LocalDate to, long opening, List<Movement> movements) {}

    private static final String ROW = """
        select members.id, members.number, members.name, department, joined_on,
               coalesce(sum(credit - debit) filter (where account_code in ('2101', '3101', '3102')), 0) as savings,
               coalesce(sum(debit - credit) filter (where account_code = '1201'), 0) as owed
        from members
        left join journal_entries on member_id = members.id
        left join journal_lines on entry_id = journal_entries.id
        """;

    private static final String MOVEMENT = """
        select entry.id as entry_id, entry_date as date, kind, description,
               coalesce(sum(credit - debit) filter (where account_code in ('2101', '3101', '3102')), 0) as savings,
               coalesce(sum(debit - credit) filter (where account_code = '1201'), 0) as loan
        from journal_entries entry join journal_lines on entry_id = entry.id
        where member_id = :member and entry_date between :from and :to
        group by entry.id
        """;

    private final JdbcClient jdbc;
    private final SavingsService savings;
    private final LoanService loans;
    private final Audit audit;

    MemberService(JdbcClient jdbc, SavingsService savings, LoanService loans, Audit audit) {
        this.audit = audit;
        this.jdbc = jdbc;
        this.savings = savings;
        this.loans = loans;
    }

    public List<MemberRow> search(String text) {
        var pattern = "%" + text.strip().replaceAll("([\\\\%_])", "\\\\$1") + "%";
        return jdbc.sql(ROW + "where members.name ilike :text or members.number ilike :text group by members.id order by members.number limit 100")
            .param("text", pattern).query(MemberRow.class).list();
    }

    /** Numbers continue from the highest one: A-001, A-002, and so on. */
    @Transactional
    public MemberRow add(CurrentUser officer, String name, String department, LocalDate on) {
        // New members wait for each other, so two of them never get the same number.
        jdbc.sql("select pg_advisory_xact_lock(1)").query((_, _) -> 0).list();
        var id = jdbc.sql("""
                insert into members (number, name, department, joined_on)
                select 'A-' || case when next < 1000 then lpad(next::text, 3, '0') else next::text end, ?, ?, ?
                from (select coalesce(max(substring(number from '^A-([0-9]+)$')::bigint), 0) + 1 as next from members) numbers
                returning id""")
            .params(name, department, on).query(Long.class).single();
        audit.record(officer, "Menambah", "Anggota", id, null, Map.of("nama", name, "bagian", department));
        return row(id);
    }

    @Transactional(readOnly = true)
    public MemberView get(long id, LocalDate today) {
        var movements = jdbc.sql(MOVEMENT + "order by entry_date desc, entry.id desc limit 30")
            .param("member", id).param("from", LocalDate.EPOCH).param("to", today).query(Movement.class).list();
        return new MemberView(row(id), savings.balances(id), loans.ofMember(id), movements);
    }

    @Transactional(readOnly = true)
    public Statement statement(long id, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || from.plusYears(1).isBefore(to)) throw Problem.badRequest("Pilih rentang paling lama satu tahun.");
        long opening = jdbc.sql("""
                select coalesce(sum(credit - debit), 0) from journal_lines join journal_entries on journal_entries.id = entry_id
                where member_id = ? and account_code in ('2101', '3101', '3102') and entry_date < ?""")
            .params(id, from).query(Long.class).single();
        var movements = jdbc.sql(MOVEMENT + "order by entry_date, entry.id")
            .param("member", id).param("from", from).param("to", to).query(Movement.class).list();
        var cooperative = jdbc.sql("select name from cooperative").query(String.class).optional().orElse("Koperasi");
        return new Statement(cooperative, row(id), from, to, opening, movements);
    }

    private MemberRow row(long id) {
        return jdbc.sql(ROW + "where members.id = :id group by members.id").param("id", id).query(MemberRow.class).optional()
            .orElseThrow(() -> Problem.notFound("Anggota tidak ditemukan."));
    }
}
