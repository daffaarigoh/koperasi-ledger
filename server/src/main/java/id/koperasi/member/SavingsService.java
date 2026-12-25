package id.koperasi.member;

import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Audit;
import id.koperasi.common.Problem;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SavingsService {
    public static final long PRINCIPAL_AMOUNT = 100_000;
    public static final long MANDATORY_AMOUNT = 50_000;

    public record Receipt(long entryId, long amount, Balances balances) {}

    public record Balances(long principal, long mandatory, long voluntary) {}

    private final Ledger ledger;
    private final Audit audit;

    SavingsService(Ledger ledger, Audit audit) {
        this.ledger = ledger;
        this.audit = audit;
    }

    @Transactional
    public Receipt deposit(CurrentUser officer, long memberId, SavingsType type, long amount, LocalDate on) {
        officer.mustNotOwn(memberId);
        ledger.lockMember(memberId);
        var before = balances(memberId);
        if (type == SavingsType.PRINCIPAL) {
            if (amount != PRINCIPAL_AMOUNT) throw Problem.badRequest("Simpanan pokok harus Rp100.000.");
            if (before.principal > 0) throw Problem.conflict("Simpanan pokok anggota ini sudah dibayar.");
        }
        if (type == SavingsType.MANDATORY && amount % MANDATORY_AMOUNT != 0) {
            throw Problem.badRequest("Simpanan wajib harus kelipatan Rp50.000.");
        }
        var entry = ledger.post(new NewEntry(on, EntryKind.DEPOSIT, "Setoran " + type.label.toLowerCase(), memberId, null, null, officer.id()),
            List.of(Line.debit(Account.CASH, amount), Line.credit(type.account, amount)));
        return finish(officer, "Mencatat setoran", memberId, entry, amount, before);
    }

    @Transactional
    public Receipt withdraw(CurrentUser officer, long memberId, long amount, LocalDate on) {
        officer.mustNotOwn(memberId);
        ledger.lockMember(memberId);
        var before = balances(memberId);
        if (before.voluntary < amount) throw Problem.conflict("Saldo simpanan sukarela tidak cukup.");
        var entry = ledger.post(new NewEntry(on, EntryKind.WITHDRAWAL, "Penarikan simpanan sukarela", memberId, null, null, officer.id()),
            List.of(Line.debit(Account.VOLUNTARY, amount), Line.credit(Account.CASH, amount)));
        return finish(officer, "Mencatat penarikan", memberId, entry, amount, before);
    }

    private Receipt finish(CurrentUser officer, String action, long memberId, long entry, long amount, Balances before) {
        var after = balances(memberId);
        audit.record(officer, action, "Anggota", memberId, before, after);
        return new Receipt(entry, amount, after);
    }

    public Balances balances(long memberId) {
        return new Balances(ledger.savings(memberId, Account.PRINCIPAL), ledger.savings(memberId, Account.MANDATORY),
            ledger.savings(memberId, Account.VOLUNTARY));
    }
}
