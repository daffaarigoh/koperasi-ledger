package id.koperasi.loan;

import id.koperasi.common.Problem;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "loans")
class Loan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "member_id") Borrower member;
    long amount;
    int months;
    @Enumerated(EnumType.STRING) Method method;
    int rateBp;
    String purpose;
    @Enumerated(EnumType.STRING) Status status;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "submitted_by") Person submittedBy;
    LocalDate submittedOn;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "checked_by") Person checkedBy;
    LocalDate checkedOn;
    String checkNote;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "approved_by") Person approvedBy;
    LocalDate approvedOn;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "disbursed_by") Person disbursedBy;
    LocalDate disbursedOn;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "rejected_by") Person rejectedBy;
    LocalDate rejectedOn;
    String rejectReason;

    @OneToMany(mappedBy = "loan", cascade = CascadeType.PERSIST)
    @OrderBy("number")
    List<Installment> installments = new ArrayList<>();

    protected Loan() {}

    Loan(Borrower member, long amount, int months, Method method, String purpose, Person by, LocalDate on) {
        this.member = member;
        this.amount = amount;
        this.months = months;
        this.method = method;
        this.rateBp = method.rateBp;
        this.purpose = purpose;
        this.status = Status.SUBMITTED;
        this.submittedBy = by;
        this.submittedOn = on;
    }

    void check(Person by, String note, LocalDate on) {
        move(Status.SUBMITTED, Status.CHECKED);
        checkedBy = by;
        checkedOn = on;
        checkNote = note;
    }

    void approve(Person by, LocalDate on) {
        move(Status.CHECKED, Status.APPROVED);
        if (checkedBy.id().equals(by.id())) throw Problem.forbidden("Pemeriksa dan penyetuju harus orang yang berbeda.");
        approvedBy = by;
        approvedOn = on;
    }

    void reject(Person by, String reason, LocalDate on) {
        if (status != Status.SUBMITTED && status != Status.CHECKED) throw changed();
        status = Status.REJECTED;
        rejectedBy = by;
        rejectedOn = on;
        rejectReason = reason;
    }

    void disburse(Person by, LocalDate on) {
        move(Status.APPROVED, Status.ACTIVE);
        disbursedBy = by;
        disbursedOn = on;
        Schedule.of(amount, months, method, rateBp, on).forEach(row -> installments.add(new Installment(this, row)));
    }

    Optional<Installment> nextUnpaid() {
        return installments.stream().filter(item -> !item.isPaid()).findFirst();
    }

    private void move(Status from, Status to) {
        if (status != from) throw changed();
        status = to;
    }

    private static Problem changed() {
        return Problem.conflict("Status pinjaman ini sudah berubah. Muat ulang halaman.");
    }
}
