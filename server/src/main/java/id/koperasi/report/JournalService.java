package id.koperasi.report;

import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Audit;
import id.koperasi.common.Problem;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import id.koperasi.loan.LoanService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JournalService {
    static final int PAGE_SIZE = 25;

    public record EntryLine(String accountCode, String accountName, long debit, long credit) {}

    public record Entry(long id, LocalDate date, EntryKind kind, String description, @Nullable String member, @Nullable Long loanId,
                        @Nullable String createdBy, @Nullable Long reversesId, @Nullable Long reversedById, List<EntryLine> lines) {}

    public record EntryPage(List<Entry> items, long total, int page, int pages) {}

    private record Head(long id, LocalDate entryDate, EntryKind kind, String description, String member, Long memberId, Long loanId,
                        String createdBy, Long reversesId, Long reversedById) {}

    private record LineRow(long entryId, String accountCode, String accountName, long debit, long credit) {}

    private static final String HEAD = """
        select entry.id, entry.entry_date, entry.kind, entry.description, members.name as member, entry.member_id, entry.loan_id,
               users.name as created_by, entry.reverses_id, reversal.id as reversed_by_id
        from journal_entries entry
        left join members on members.id = entry.member_id
        left join users on users.id = entry.created_by
        left join journal_entries reversal on reversal.reverses_id = entry.id
        """;

    private final JdbcClient jdbc;
    private final Ledger ledger;
    private final LoanService loans;
    private final Audit audit;

    JournalService(JdbcClient jdbc, Ledger ledger, LoanService loans, Audit audit) {
        this.jdbc = jdbc;
        this.ledger = ledger;
        this.loans = loans;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public EntryPage page(EntryKind kind, int page) {
        var kindName = kind == null ? "" : kind.name();
        long total = jdbc.sql("select count(*) from journal_entries where :kind = '' or kind = :kind").param("kind", kindName)
            .query(Long.class).single();
        var heads = jdbc.sql(HEAD + "where :kind = '' or entry.kind = :kind order by entry.entry_date desc, entry.id desc limit :size offset :start")
            .param("kind", kindName).param("size", PAGE_SIZE).param("start", (long) page * PAGE_SIZE).query(Head.class).list();
        return new EntryPage(withLines(heads), total, page, (int) Math.max(1, Math.ceilDiv(total, PAGE_SIZE)));
    }

    @Transactional(readOnly = true)
    public Entry get(long id) {
        return withLines(List.of(head(id))).getFirst();
    }

    private Head head(long id) {
        return jdbc.sql(HEAD + "where entry.id = ?").param(id).query(Head.class).optional()
            .orElseThrow(() -> Problem.notFound("Jurnal tidak ditemukan."));
    }

    private List<Entry> withLines(List<Head> heads) {
        if (heads.isEmpty()) return List.of();
        var lines = jdbc.sql("""
                select entry_id, account_code, accounts.name as account_name, debit, credit
                from journal_lines join accounts on accounts.code = account_code
                where entry_id in (:ids) order by journal_lines.id""")
            .param("ids", heads.stream().map(Head::id).toList()).query(LineRow.class).list()
            .stream().collect(Collectors.groupingBy(LineRow::entryId));
        return heads.stream().map(head -> new Entry(head.id, head.entryDate, head.kind, head.description, head.member, head.loanId,
            head.createdBy, head.reversesId, head.reversedById,
            lines.get(head.id).stream().map(line -> new EntryLine(line.accountCode, line.accountName, line.debit, line.credit)).toList())).toList();
    }

    /** Corrects a mistake with a mirrored entry. The original stays exactly as it was. */
    @Transactional
    public Entry reverse(CurrentUser manager, long id, String reason, LocalDate on) {
        var original = head(id);
        switch (original.kind) {
            case DEPOSIT, WITHDRAWAL, INSTALLMENT -> {}
            default -> throw Problem.conflict("Jurnal jenis ini tidak bisa dibalik.");
        }
        manager.mustNotOwn(original.memberId);
        if (original.kind == EntryKind.INSTALLMENT) {
            // A second reversal of the same payment must fail before the loan is touched.
            if (original.reversedById != null) throw alreadyReversed();
            loans.undoPayment(original.loanId, id);
        }
        ledger.lockMember(original.memberId);
        if (head(id).reversedById != null) throw alreadyReversed();

        var mirrored = withLines(List.of(original)).getFirst().lines.stream()
            .map(line -> new Line(line.accountCode, line.credit, line.debit)).toList();
        var reversal = ledger.post(new NewEntry(on, EntryKind.REVERSAL, "Pembalik jurnal #" + id + ": " + reason, original.memberId,
            original.loanId, id, manager.id()), mirrored);
        if (ledger.savings(original.memberId, Account.VOLUNTARY) < 0) {
            throw Problem.conflict("Uang setoran ini sudah ditarik, jadi jurnalnya tidak bisa dibalik.");
        }
        audit.record(manager, "Membalik jurnal", "Jurnal", id, null, Map.of("pembalik", reversal, "alasan", reason));
        return get(reversal);
    }

    private static Problem alreadyReversed() {
        return Problem.conflict("Jurnal ini sudah pernah dibalik.");
    }
}
