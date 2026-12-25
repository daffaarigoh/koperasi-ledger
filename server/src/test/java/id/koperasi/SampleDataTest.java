package id.koperasi;

import static org.assertj.core.api.Assertions.assertThat;

import id.koperasi.loan.LoanViews.LoanRow;
import id.koperasi.loan.Status;
import id.koperasi.report.ReportService;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.sample-password=sandi-contoh")
class SampleDataTest extends IntegrationTest {
    @Autowired ReportService reports;

    @Test
    void showsEveryStepAndStaysBalanced() {
        Map<Status, Long> counts = loans.list(null).stream().collect(Collectors.groupingBy(LoanRow::status, Collectors.counting()));
        assertThat(counts).containsEntry(Status.SUBMITTED, 2L).containsEntry(Status.CHECKED, 1L).containsEntry(Status.APPROVED, 1L)
            .containsEntry(Status.REJECTED, 1L).containsEntry(Status.PAID, 2L).containsEntry(Status.ACTIVE, 8L);
        assertThat(reports.arrears(TODAY)).isNotEmpty();
        var trial = reports.trialBalance(TODAY);
        assertThat(trial.totalDebit()).isEqualTo(trial.totalCredit());
        assertThat(trial.rows()).filteredOn(row -> row.code().equals("1101")).allSatisfy(cash -> assertThat(cash.debit()).isPositive());
    }
}
