package id.koperasi.loan;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import id.koperasi.common.Audit;
import id.koperasi.common.Problem;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import id.koperasi.loan.LoanViews.LoanRow;
import id.koperasi.loan.LoanViews.LoanView;
import id.koperasi.loan.LoanViews.Simulation;
import id.koperasi.member.SavingsService;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanService {
    private final LoanRepository loans;
    private final EntityManager entities;
    private final Ledger ledger;
    private final SavingsService savings;
    private final Audit audit;

    LoanService(LoanRepository loans, EntityManager entities, Ledger ledger, SavingsService savings, Audit audit) {
        this.loans = loans;
        this.entities = entities;
        this.ledger = ledger;
        this.savings = savings;
        this.audit = audit;
    }

    public Simulation simulate(long amount, int months, Method method, LocalDate from) {
        var rows = Schedule.of(amount, months, method, method.rateBp, from);
        var interest = rows.stream().mapToLong(Schedule.Row::interest).sum();
        return new Simulation(method.rateBp, interest, amount + interest, rows);
    }

    @Transactional(readOnly = true)
    public List<LoanRow> list(Status status) {
        var limit = Limit.of(200);
        var found = status == null ? loans.findAllByOrderByIdDesc(limit) : loans.findByStatusOrderByIdDesc(status, limit);
        return found.stream().map(LoanRow::of).toList();
    }

    @Transactional(readOnly = true)
    public List<LoanRow> ofMember(long memberId) {
        return loans.findByMemberIdOrderByIdDesc(memberId).stream().map(LoanRow::of).toList();
    }

    /** Members only see their own loans. Others look as if they do not exist. */
    @Transactional(readOnly = true)
    public LoanView get(CurrentUser user, long id, LocalDate today) {
        var loan = loans.findById(id).orElseThrow(LoanService::notFound);
        if (user.role() == Role.MEMBER && !user.owns(loan.member.id())) throw notFound();
        return LoanView.of(loan, user.owns(loan.member.id()), today);
    }

    @Transactional
    public LoanView submit(CurrentUser user, long amount, int months, Method method, String purpose, LocalDate on) {
        var memberId = user.ownMember();
        ledger.lockMember(memberId);
        if (savings.balances(memberId).principal() == 0) throw Problem.conflict("Bayar simpanan pokok dulu sebelum meminjam.");
        if (loans.hasOpenLoan(memberId)) throw Problem.conflict("Kamu masih punya pinjaman atau pengajuan yang belum selesai.");
        var loan = loans.save(new Loan(entities.getReference(Borrower.class, memberId), amount, months, method, purpose, person(user), on));
        return done(user, "Mengajukan pinjaman", loan, null, on);
    }

    @Transactional
    public LoanView check(CurrentUser officer, long id, String note, LocalDate on) {
        var loan = lockForStaff(officer, id);
        var before = loan.status;
        loan.check(person(officer), note, on);
        return done(officer, "Memeriksa pinjaman", loan, before, on);
    }

    @Transactional
    public LoanView approve(CurrentUser manager, long id, LocalDate on) {
        var loan = lockForStaff(manager, id);
        var before = loan.status;
        loan.approve(person(manager), on);
        return done(manager, "Menyetujui pinjaman", loan, before, on);
    }

    @Transactional
    public LoanView reject(CurrentUser staff, long id, String reason, LocalDate on) {
        var loan = lockForStaff(staff, id);
        var before = loan.status;
        // Officers decide before the check, managers after it.
        if (staff.role() == Role.OFFICER && before == Status.CHECKED) throw Problem.forbidden("Pengajuan ini sekarang diputuskan manajer.");
        if (staff.role() == Role.MANAGER && before == Status.SUBMITTED) throw Problem.forbidden("Pengajuan ini harus diperiksa petugas dulu.");
        loan.reject(person(staff), reason, on);
        return done(staff, "Menolak pinjaman", loan, before, on);
    }

    @Transactional
    public LoanView disburse(CurrentUser officer, long id, LocalDate on) {
        var loan = lockForStaff(officer, id);
        var before = loan.status;
        loan.disburse(person(officer), on);
        ledger.lockMember(loan.member.id());
        ledger.post(new NewEntry(on, EntryKind.DISBURSEMENT, "Pencairan pinjaman #" + id, loan.member.id(), id, null, officer.id()),
            List.of(Line.debit(Account.LOANS, loan.amount), Line.credit(Account.CASH, loan.amount)));
        return done(officer, "Mencairkan pinjaman", loan, before, on);
    }

    /** Pays the oldest unpaid installment in full. {@code expected} is the amount the officer saw on screen. */
    @Transactional
    public LoanView pay(CurrentUser officer, long id, long expected, LocalDate on) {
        var loan = lockForStaff(officer, id);
        if (loan.status != Status.ACTIVE) throw Problem.conflict("Pinjaman ini tidak punya angsuran yang harus dibayar.");
        var next = loan.nextUnpaid().orElseThrow();
        var penalty = next.penaltyOn(on);
        var total = next.principal + next.interest + penalty;
        if (total != expected) throw Problem.conflict("Jumlah angsuran sudah berubah. Muat ulang halaman.");

        ledger.lockMember(loan.member.id());
        var entry = ledger.post(
            new NewEntry(on, EntryKind.INSTALLMENT, "Angsuran ke-" + next.number + " pinjaman #" + id, loan.member.id(), id, null, officer.id()),
            List.of(Line.debit(Account.CASH, total), Line.credit(Account.LOANS, next.principal),
                Line.credit(Account.INTEREST, next.interest), Line.credit(Account.PENALTY, penalty)));
        next.pay(on, penalty, entry);
        if (loan.nextUnpaid().isEmpty()) loan.status = Status.PAID;
        audit.record(officer, "Mencatat angsuran", "Pinjaman", id, null, Map.of("angsuran", next.number, "jumlah", total));
        return LoanView.of(loan, false, on);
    }

    /** Called when the journal entry of an installment is reversed. Only the latest payment can be undone. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void undoPayment(long loanId, long entryId) {
        var loan = loans.lock(loanId).orElseThrow(LoanService::notFound);
        var lastPaid = loan.installments.stream().filter(Installment::isPaid).reduce((first, second) -> second).orElseThrow();
        if (lastPaid.entryId != entryId) throw Problem.conflict("Batalkan dulu angsuran yang dibayar setelah ini.");
        if (loan.status == Status.PAID && loans.hasOpenLoan(loan.member.id())) {
            throw Problem.conflict("Anggota ini sudah punya pinjaman baru, jadi pinjaman lamanya tidak bisa dibuka lagi.");
        }
        lastPaid.undoPayment();
        loan.status = Status.ACTIVE;
        loans.flush();
    }

    private Loan lockForStaff(CurrentUser staff, long id) {
        var loan = loans.lock(id).orElseThrow(LoanService::notFound);
        staff.mustNotOwn(loan.member.id());
        return loan;
    }

    private LoanView done(CurrentUser user, String action, Loan loan, Status before, LocalDate on) {
        audit.record(user, action, "Pinjaman", loan.id, before == null ? null : Map.of("status", before), Map.of("status", loan.status));
        return LoanView.of(loan, user.owns(loan.member.id()), on);
    }

    private Person person(CurrentUser user) {
        return entities.getReference(Person.class, user.id());
    }

    private static Problem notFound() {
        return Problem.notFound("Pinjaman tidak ditemukan.");
    }
}
