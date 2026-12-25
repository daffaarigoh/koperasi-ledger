package id.koperasi.member;

import id.koperasi.auth.Allow;
import id.koperasi.auth.CurrentUser;
import id.koperasi.common.Idempotency;
import id.koperasi.member.MemberService.MemberRow;
import id.koperasi.member.MemberService.MemberView;
import id.koperasi.member.SavingsService.Receipt;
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
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
class MemberController {
    record DepositBody(
        @NotNull(message = "Pilih jenis simpanan.") SavingsType type,
        @Min(value = 1000, message = "Setoran minimal Rp1.000.") @Max(value = 1_000_000_000, message = "Jumlah terlalu besar.") long amount) {}

    record WithdrawalBody(
        @Min(value = 1000, message = "Penarikan minimal Rp1.000.") @Max(value = 1_000_000_000, message = "Jumlah terlalu besar.") long amount) {}

    record NewMemberBody(
        @NotBlank(message = "Isi nama anggota.") @Size(max = 80) String name,
        @NotBlank(message = "Isi bagian atau unit kerjanya.") @Size(max = 60) String department) {}

    private final MemberService members;
    private final SavingsService savings;
    private final Idempotency idempotency;
    private final Clock clock;

    MemberController(MemberService members, SavingsService savings, Idempotency idempotency, Clock clock) {
        this.members = members;
        this.savings = savings;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    /** The passbook of the signed-in member. */
    @GetMapping("/me/member")
    MemberView mine(@AuthenticationPrincipal CurrentUser user) {
        return members.get(user.ownMember(), today());
    }

    @GetMapping("/me/statement.pdf")
    ResponseEntity<byte[]> myStatement(@AuthenticationPrincipal CurrentUser user, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return pdf(user.ownMember(), from, to);
    }

    @Allow.Staff @GetMapping("/members")
    List<MemberRow> search(@RequestParam(defaultValue = "") @Size(max = 80) String q) {
        return members.search(q);
    }

    @Allow.Officer @PostMapping("/members")
    MemberRow add(@AuthenticationPrincipal CurrentUser user, @RequestHeader("Idempotency-Key") UUID key, @Valid @RequestBody NewMemberBody body) {
        return idempotency.once(user, key, List.of("member", body), MemberRow.class,
            () -> members.add(user, body.name.strip(), body.department.strip(), today()));
    }

    @Allow.Staff @GetMapping("/members/{id}")
    MemberView get(@PathVariable long id) {
        return members.get(id, today());
    }

    @Allow.Staff @GetMapping("/members/{id}/statement.pdf")
    ResponseEntity<byte[]> statement(@PathVariable long id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return pdf(id, from, to);
    }

    @Allow.Officer @PostMapping("/members/{id}/deposits")
    Receipt deposit(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestHeader("Idempotency-Key") UUID key,
                    @Valid @RequestBody DepositBody body) {
        return idempotency.once(user, key, List.of("deposit", id, body), Receipt.class,
            () -> savings.deposit(user, id, body.type, body.amount, today()));
    }

    @Allow.Officer @PostMapping("/members/{id}/withdrawals")
    Receipt withdraw(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestHeader("Idempotency-Key") UUID key,
                     @Valid @RequestBody WithdrawalBody body) {
        return idempotency.once(user, key, List.of("withdraw", id, body), Receipt.class,
            () -> savings.withdraw(user, id, body.amount, today()));
    }

    private ResponseEntity<byte[]> pdf(long id, LocalDate from, LocalDate to) {
        var statement = members.statement(id, from, to);
        var name = "rekening-koran-%s.pdf".formatted(statement.member().number());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(name).build().toString())
            .body(StatementPdf.render(statement, today()));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
