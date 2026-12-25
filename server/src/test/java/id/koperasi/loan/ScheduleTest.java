package id.koperasi.loan;

import static org.assertj.core.api.Assertions.assertThat;

import id.koperasi.loan.Schedule.Row;
import java.time.LocalDate;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The expected numbers were worked out by hand. */
class ScheduleTest {
    private static final LocalDate START = LocalDate.of(2027, 1, 31);

    @Test
    void flat() {
        // Interest: 1% x 1,000,000 x 3 = 30,000. Principal: 333,333 + 333,333 + 333,334.
        assertThat(Schedule.of(1_000_000, 3, Method.FLAT, 100, START)).containsExactly(
            new Row(1, LocalDate.of(2027, 2, 28), 333_333, 10_000),
            new Row(2, LocalDate.of(2027, 3, 31), 333_333, 10_000),
            new Row(3, LocalDate.of(2027, 4, 30), 333_334, 10_000));
    }

    @Test
    void flatWithInterestThatDoesNotDivide() {
        // 1% x 1,000,033 x 7 = 70,002.31, so 70,002. Each month 10,000, and 10,002 in the last.
        var rows = Schedule.of(1_000_033, 7, Method.FLAT, 100, START);
        assertThat(rows).extracting(Row::interest).containsExactly(10_000L, 10_000L, 10_000L, 10_000L, 10_000L, 10_000L, 10_002L);
    }

    @Test
    void declining() {
        // 1.5% of what is left: 1,000,000 -> 15,000; 666,667 -> 10,000.005; 333,334 -> 5,000.01.
        assertThat(Schedule.of(1_000_000, 3, Method.DECLINING, 150, START)).extracting(Row::total)
            .containsExactly(348_333L, 343_333L, 338_334L);
    }

    @Test
    void alwaysAddsUpExactly() {
        var random = new Random(3);
        for (int i = 0; i < 5_000; i++) {
            long amount = random.nextLong(500_000, 20_000_001);
            int months = random.nextInt(3, 25);
            var flat = Schedule.of(amount, months, Method.FLAT, 100, START);
            assertThat(flat.stream().mapToLong(Row::principal).sum()).isEqualTo(amount);
            assertThat(flat.stream().mapToLong(Row::total).sum()).isEqualTo(amount + Math.round(amount * months / 100.0));
            assertThat(Schedule.of(amount, months, Method.DECLINING, 150, START).stream().mapToLong(Row::principal).sum()).isEqualTo(amount);
        }
    }

    @ParameterizedTest
    @CsvSource({"-5,0", "0,0", "3,0", "4,343", "13,3433", "53,17166", "300,17166"})
    void penalty(int daysLate, long expected) {
        // 0.1% a day of 343,333 from the fourth day, rounded down, and at most 5%.
        assertThat(Schedule.penalty(343_333, START, START.plusDays(daysLate))).isEqualTo(expected);
    }
}
