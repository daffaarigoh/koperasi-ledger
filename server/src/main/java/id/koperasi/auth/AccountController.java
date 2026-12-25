package id.koperasi.auth;

import id.koperasi.auth.AccountService.AccountRow;
import id.koperasi.auth.AccountService.NewAccount;
import id.koperasi.auth.AccountService.SetupState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class AccountController {
    record SetupBody(
        @NotBlank(message = "Isi nama koperasi.") @Size(max = 80) String cooperative,
        @NotBlank(message = "Isi namamu.") @Size(max = 80) String name,
        @NotBlank(message = "Isi emailmu.") @Email(message = "Tulis alamat email yang benar.") @Size(max = 200) String email,
        @NotNull @Size(min = 8, max = 72, message = "Kata sandi harus 8 sampai 72 karakter.") String password,
        @Min(value = 0, message = "Modal tidak boleh minus.") @Max(value = 100_000_000_000L, message = "Jumlah terlalu besar.") long capital) {}

    record AccountBody(
        @NotBlank(message = "Isi namanya.") @Size(max = 80) String name,
        @NotBlank(message = "Isi emailnya.") @Email(message = "Tulis alamat email yang benar.") @Size(max = 200) String email,
        @NotNull(message = "Pilih perannya.") Role role,
        @Nullable Long memberId) {}

    record ActiveBody(@NotNull Boolean active) {}
    record Empty() {}

    private final AccountService accounts;
    private final Clock clock;

    AccountController(AccountService accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    @GetMapping("/setup")
    SetupState state() {
        return accounts.state();
    }

    @PostMapping("/setup")
    SetupState setUp(@Valid @RequestBody SetupBody body) {
        accounts.setUp(body.cooperative.strip(), body.name.strip(), address(body.email), body.password, body.capital, LocalDate.now(clock));
        return accounts.state();
    }

    @Allow.Manager @GetMapping("/accounts")
    List<AccountRow> list() {
        return accounts.list();
    }

    @Allow.Manager @PostMapping("/accounts")
    NewAccount add(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody AccountBody body) {
        return accounts.add(user, body.name.strip(), address(body.email), body.role, body.memberId);
    }

    @Allow.Manager @PostMapping("/accounts/{id}/password")
    NewAccount resetPassword(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @RequestBody Empty body) {
        return accounts.resetPassword(user, id);
    }

    @Allow.Manager @PostMapping("/accounts/{id}/active")
    AccountRow setActive(@AuthenticationPrincipal CurrentUser user, @PathVariable long id, @Valid @RequestBody ActiveBody body) {
        return accounts.setActive(user, id, body.active);
    }

    private static String address(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
