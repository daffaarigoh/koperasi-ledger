package id.koperasi.report;

import id.koperasi.loan.Schedule;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ReportService {
    /** The balance stands on the side where the account normally has it: debit for assets, credit for the rest. */
    public record TrialRow(String code, String name, String type, long debit, long credit) {}

    public record TrialBalance(LocalDate on, List<TrialRow> rows, long totalDebit, long totalCredit) {}

    public record Arrear(long loanId, long memberId, String memberNumber, String memberName, int number, LocalDate dueOn, long daysLate,
                         long installment, long penalty) {}

    public record AuditRow(long id, OffsetDateTime at, @Nullable String userName, String action, String entity, long entityId,
                           @Nullable JsonNode before, @Nullable JsonNode after) {}

    public record AuditPage(List<AuditRow> items, long total, int page, int pages) {}

    private record Unpaid(long loanId, long memberId, String memberNumber, String memberName, int number, LocalDate dueOn, long installment) {}

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    ReportService(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public TrialBalance trialBalance(LocalDate on) {
        var rows = jdbc.sql("""
                select code, name, type, greatest(net, 0) as debit, greatest(-net, 0) as credit
                from (
                  select accounts.code, accounts.name, accounts.type, coalesce(sum(debit - credit) filter (where entry_date <= :on), 0) as net
                  from accounts
                  left join journal_lines on account_code = code
                  left join journal_entries on journal_entries.id = entry_id
                  group by accounts.code
                ) balances order by code""")
            .param("on", on).query(TrialRow.class).list();
        return new TrialBalance(on, rows, rows.stream().mapToLong(TrialRow::debit).sum(), rows.stream().mapToLong(TrialRow::credit).sum());
    }

    public List<Arrear> arrears(LocalDate today) {
        return jdbc.sql("""
                select loan_id, member_id, members.number as member_number, members.name as member_name, installments.number, due_on,
                       principal + interest as installment
                from installments
                join loans on loans.id = loan_id
                join members on members.id = member_id
                where paid_on is null and due_on < ? and status = 'ACTIVE'
                order by due_on, loan_id""")
            .param(today).query(Unpaid.class).list().stream()
            .map(row -> new Arrear(row.loanId, row.memberId, row.memberNumber, row.memberName, row.number, row.dueOn,
                ChronoUnit.DAYS.between(row.dueOn, today), row.installment, Schedule.penalty(row.installment, row.dueOn, today)))
            .toList();
    }

    @Transactional(readOnly = true)
    public AuditPage audit(int page) {
        long total = jdbc.sql("select count(*) from audit_log").query(Long.class).single();
        var items = jdbc.sql("""
                select audit_log.id, at, users.name as user_name, action, entity, entity_id, before::text as before, after::text as after
                from audit_log left join users on users.id = user_id
                order by audit_log.id desc limit ? offset ?""")
            .params(JournalService.PAGE_SIZE, (long) page * JournalService.PAGE_SIZE)
            .query((row, index) -> new AuditRow(row.getLong("id"), row.getObject("at", OffsetDateTime.class), row.getString("user_name"),
                row.getString("action"), row.getString("entity"), row.getLong("entity_id"), tree(row.getString("before")), tree(row.getString("after"))))
            .list();
        return new AuditPage(items, total, page, (int) Math.max(1, Math.ceilDiv(total, JournalService.PAGE_SIZE)));
    }

    private JsonNode tree(String text) {
        return text == null ? null : json.readTree(text);
    }
}
