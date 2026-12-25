package id.koperasi.loan;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Installment math in whole rupiah. Whatever rounding leaves over goes into the last installment. */
public final class Schedule {
    public static final int GRACE_DAYS = 3;

    public record Row(int number, LocalDate dueOn, long principal, long interest) {
        public long total() {
            return principal + interest;
        }
    }

    private Schedule() {}

    public static List<Row> of(long amount, int months, Method method, int rateBp, LocalDate disbursedOn) {
        var rows = new ArrayList<Row>();
        var flatInterest = percent(amount * months, rateBp);
        var left = amount;
        for (int number = 1; number <= months; number++) {
            var last = number == months;
            var principal = last ? left : amount / months;
            var interest = switch (method) {
                case FLAT -> last ? flatInterest - flatInterest / months * (months - 1) : flatInterest / months;
                case DECLINING -> percent(left, rateBp);
            };
            rows.add(new Row(number, disbursedOn.plusMonths(number), principal, interest));
            left -= principal;
        }
        return rows;
    }

    /** 0.1% of the installment for each day from the fourth day late, up to 5%. */
    public static long penalty(long installment, LocalDate dueOn, LocalDate today) {
        var days = Math.clamp(ChronoUnit.DAYS.between(dueOn, today) - GRACE_DAYS, 0, 50);
        return installment * days / 1000;
    }

    /** Rounded to the nearest rupiah. */
    private static long percent(long amount, int basisPoints) {
        return (amount * basisPoints + 5_000) / 10_000;
    }
}
