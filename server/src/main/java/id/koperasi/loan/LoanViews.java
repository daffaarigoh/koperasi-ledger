package id.koperasi.loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the API shows about loans. */
public final class LoanViews {
    public record LoanRow(long id, long memberId, String memberNumber, String memberName, long amount, int months,
                          Method method, Status status, LocalDate submittedOn) {
        static LoanRow of(Loan loan) {
            return new LoanRow(loan.id, loan.member.id(), loan.member.number(), loan.member.name(), loan.amount, loan.months,
                loan.method, loan.status, loan.submittedOn);
        }
    }

    /** One signature on the loan: who did it and when. */
    public record Step(String by, LocalDate on, @Nullable String note) {
        static Step of(Person by, LocalDate on, String note) {
            return by == null ? null : new Step(by.name(), on, note);
        }
    }

    public record InstallmentView(int number, LocalDate dueOn, long principal, long interest, long penalty, long total,
                                  @Nullable LocalDate paidOn, long daysLate) {
        static InstallmentView of(Installment item, LocalDate today) {
            var penalty = item.penaltyOn(today);
            var until = item.isPaid() ? item.paidOn : today;
            return new InstallmentView(item.number, item.dueOn, item.principal, item.interest, penalty,
                item.principal + item.interest + penalty, item.paidOn, Math.max(0, ChronoUnit.DAYS.between(item.dueOn, until)));
        }
    }

    /** {@code own} is true when the viewer is the borrower, who may never process this loan. */
    public record LoanView(LoanRow loan, int rateBp, String purpose, boolean own, Step submitted, @Nullable Step checked,
                           @Nullable Step approved, @Nullable Step disbursed, @Nullable Step rejected,
                           List<InstallmentView> installments) {
        static LoanView of(Loan loan, boolean own, LocalDate today) {
            return new LoanView(LoanRow.of(loan), loan.rateBp, loan.purpose, own,
                Step.of(loan.submittedBy, loan.submittedOn, null),
                Step.of(loan.checkedBy, loan.checkedOn, loan.checkNote),
                Step.of(loan.approvedBy, loan.approvedOn, null),
                Step.of(loan.disbursedBy, loan.disbursedOn, null),
                Step.of(loan.rejectedBy, loan.rejectedOn, loan.rejectReason),
                loan.installments.stream().map(item -> InstallmentView.of(item, today)).toList());
        }
    }

    public record Simulation(int rateBp, long totalInterest, long total, List<Schedule.Row> rows) {}

    private LoanViews() {}
}
