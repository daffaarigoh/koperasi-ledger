package id.koperasi.report;

import id.koperasi.auth.Allow;
import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Idempotency;
import id.koperasi.ledger.EntryKind;
import id.koperasi.report.JournalService.Entry;
import id.koperasi.report.JournalService.EntryPage;
import id.koperasi.report.ReportService.Arrear;
import id.koperasi.report.ReportService.AuditPage;
import id.koperasi.report.ReportService.TrialBalance;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ReportController {
    record ReverseBody(@NotBlank(message = "Tulis alasan pembalikan.") @Size(max = 200, message = "Alasan maksimal 200 huruf.") String reason) {}

    private final JournalService journal;
    private final ReportService reports;
    private final Idempotency idempotency;
    private final Clock clock;

    ReportController(JournalService journal, ReportService reports, Idempotency idempotency, Clock clock) {
        this.journal = journal;
        this.reports = reports;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    @Allow.ManagerOrAuditor @GetMapping("/journals")
    EntryPage journals(@RequestParam(required = false) @Nullable EntryKind kind, @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page) {
        return journal.page(kind, page);
    }

    @Allow.ManagerOrAuditor @GetMapping("/journals/{id}")
    Entry entry(@PathVariable long id) {
        return journal.get(id);
    }

    @Allow.Manager @PostMapping("/journals/{id}/reverse")
    Entry reverse(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestHeader("Idempotency-Key") UUID key,
                  @Valid @RequestBody ReverseBody body) {
        return idempotency.once(user, key, List.of("reverse", id, body), Entry.class,
            () -> journal.reverse(user, id, body.reason.strip(), LocalDate.now(clock)));
    }

    @Allow.ManagerOrAuditor @GetMapping("/reports/trial-balance")
    TrialBalance trialBalance(@RequestParam(required = false) @Nullable LocalDate on) {
        return reports.trialBalance(on == null ? LocalDate.now(clock) : on);
    }

    @Allow.Staff @GetMapping("/reports/arrears")
    List<Arrear> arrears() {
        return reports.arrears(LocalDate.now(clock));
    }

    @Allow.ManagerOrAuditor @GetMapping("/audit")
    AuditPage audit(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page) {
        return reports.audit(page);
    }
}
