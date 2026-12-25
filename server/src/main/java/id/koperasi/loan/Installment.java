package id.koperasi.loan;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "installments")
class Installment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) Loan loan;
    int number;
    LocalDate dueOn;
    long principal;
    long interest;
    long penalty;
    LocalDate paidOn;
    Long entryId;

    protected Installment() {}

    Installment(Loan loan, Schedule.Row row) {
        this.loan = loan;
        this.number = row.number();
        this.dueOn = row.dueOn();
        this.principal = row.principal();
        this.interest = row.interest();
    }

    boolean isPaid() {
        return paidOn != null;
    }

    long penaltyOn(LocalDate today) {
        return isPaid() ? penalty : Schedule.penalty(principal + interest, dueOn, today);
    }

    void pay(LocalDate on, long penalty, long entryId) {
        this.paidOn = on;
        this.penalty = penalty;
        this.entryId = entryId;
    }

    void undoPayment() {
        this.paidOn = null;
        this.penalty = 0;
        this.entryId = null;
    }
}
