package id.koperasi.loan;

import id.koperasi.auth.Allow;
import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Idempotency;
import id.koperasi.loan.LoanViews.LoanRow;
import id.koperasi.loan.LoanViews.LoanView;
import id.koperasi.loan.LoanViews.Simulation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/loans")
class LoanController {
    record LoanTerms(
        @Min(value = 500_000, message = "Pinjaman minimal Rp500.000.") @Max(value = 20_000_000, message = "Pinjaman maksimal Rp20.000.000.") long amount,
        @Min(value = 3, message = "Lama pinjaman minimal 3 bulan.") @Max(value = 24, message = "Lama pinjaman maksimal 24 bulan.") int months,
        @NotNull(message = "Pilih jenis bunga.") Method method) {}

    record NewLoan(@Valid @NotNull LoanTerms terms,
                   @NotBlank(message = "Tulis keperluan pinjaman.") @Size(max = 200, message = "Keperluan maksimal 200 huruf.") String purpose) {}

    record CheckBody(@NotBlank(message = "Tulis hasil pemeriksaan.") @Size(max = 500) String note) {}

    record RejectBody(@NotBlank(message = "Tulis alasan penolakan.") @Size(max = 500) String reason) {}

    record PaymentBody(@Min(1) long amount) {}

    private final LoanService loans;
    private final Idempotency idempotency;
    private final Clock clock;

    LoanController(LoanService loans, Idempotency idempotency, Clock clock) {
        this.loans = loans;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    @PostMapping("/simulation")
    Simulation simulate(@Valid @RequestBody LoanTerms terms) {
        return loans.simulate(terms.amount, terms.months, terms.method, today());
    }

    @Allow.Staff @GetMapping
    List<LoanRow> list(@RequestParam(required = false) @Nullable Status status) {
        return loans.list(status);
    }

    @GetMapping("/{id}")
    LoanView get(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
        return loans.get(user, id, today());
    }

    @PostMapping
    LoanView submit(@AuthenticationPrincipal CurrentUser user, @RequestHeader("Idempotency-Key") UUID key, @Valid @RequestBody NewLoan body) {
        var terms = body.terms;
        return idempotency.once(user, key, List.of("submit", body), LoanView.class,
            () -> loans.submit(user, terms.amount, terms.months, terms.method, body.purpose.strip(), today()));
    }

    @Allow.Officer @PostMapping("/{id}/check")
    LoanView check(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @Valid @RequestBody CheckBody body) {
        return loans.check(user, id, body.note.strip(), today());
    }

    @Allow.Manager @PostMapping("/{id}/approve")
    LoanView approve(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
        return loans.approve(user, id, today());
    }

    @Allow.OfficerOrManager @PostMapping("/{id}/reject")
    LoanView reject(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @Valid @RequestBody RejectBody body) {
        return loans.reject(user, id, body.reason.strip(), today());
    }

    @Allow.Officer @PostMapping("/{id}/disburse")
    LoanView disburse(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestHeader("Idempotency-Key") UUID key) {
        return idempotency.once(user, key, List.of("disburse", id), LoanView.class, () -> loans.disburse(user, id, today()));
    }

    @Allow.Officer @PostMapping("/{id}/payments")
    LoanView pay(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestHeader("Idempotency-Key") UUID key,
                 @Valid @RequestBody PaymentBody body) {
        return idempotency.once(user, key, List.of("pay", id, body), LoanView.class, () -> loans.pay(user, id, body.amount, today()));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
