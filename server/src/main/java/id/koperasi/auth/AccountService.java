package id.koperasi.auth;

import id.koperasi.common.Audit;
import id.koperasi.common.Problem;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The first setup, and the accounts people sign in with. */
@Service
class AccountService {
    record AccountRow(long id, String name, String email, Role role, @Nullable Long memberId, @Nullable String memberNumber, boolean active, boolean mustChangePassword) {}

    /** The temporary password is only shown this once. The database keeps its hash. */
    record NewAccount(AccountRow account, String temporaryPassword) {}

    record SetupState(boolean needed, @Nullable String cooperative) {}

    // Without letters and digits that are easy to confuse, because people copy these by hand.
    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final String ROW = """
        select users.id, users.name, email, role, member_id, members.number as member_number, active, must_change_password
        from users left join members on members.id = member_id
        """;

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final Ledger ledger;
    private final Audit audit;
    private final SecureRandom random = new SecureRandom();

    AccountService(JdbcClient jdbc, PasswordEncoder passwords, Ledger ledger, Audit audit) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.ledger = ledger;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public SetupState state() {
        var name = jdbc.sql("select name from cooperative").query(String.class).optional().orElse(null);
        return new SetupState(name == null && !anyUser(), name);
    }

    private boolean anyUser() {
        return jdbc.sql("select exists (select 1 from users)").query(Boolean.class).single();
    }

    /** Works once. The single row in "cooperative" decides which of two requests at the same time wins. */
    @Transactional
    public void setUp(String cooperative, String name, String email, String password, long capital, LocalDate on) {
        var first = jdbc.sql("insert into cooperative (name) values (?) on conflict do nothing").param(cooperative).update() == 1;
        if (!first || anyUser()) throw Problem.conflict("Koperasi ini sudah disiapkan. Silakan masuk.");
        long id = insert(name, email, password, Role.MANAGER, null, false);
        var manager = new CurrentUser(id, name, email, Role.MANAGER, null, "", false);
        audit.record(manager, "Menyiapkan", "Koperasi", id, null, Map.of("nama", cooperative, "modal", capital));
        if (capital > 0) {
            ledger.post(new NewEntry(on, EntryKind.OPENING, "Modal awal koperasi", null, null, null, id),
                List.of(Line.debit(Account.CASH, capital), Line.credit(Account.CAPITAL, capital)));
        }
    }

    public List<AccountRow> list() {
        return jdbc.sql(ROW + "order by active desc, users.name, users.id").query(AccountRow.class).list();
    }

    @Transactional
    public NewAccount add(CurrentUser manager, String name, String email, Role role, @Nullable Long memberId) {
        if (role == Role.MEMBER && memberId == null) throw Problem.badRequest("Pilih anggota pemilik akun ini.");
        if (role == Role.AUDITOR && memberId != null) throw Problem.badRequest("Auditor tidak boleh menjadi anggota koperasi yang diperiksanya.");
        if (memberId != null && !jdbc.sql("select exists (select 1 from members where id = ?)").param(memberId).query(Boolean.class).single()) {
            throw Problem.notFound("Anggota tidak ditemukan.");
        }
        var temporary = temporaryPassword();
        long id = insert(name, email, temporary, role, memberId, true);
        audit.record(manager, "Membuat", "Akun", id, null, Map.of("nama", name, "peran", role.name()));
        return new NewAccount(row(id), temporary);
    }

    @Transactional
    public NewAccount resetPassword(CurrentUser manager, long id) {
        var account = other(manager, id);
        var temporary = temporaryPassword();
        jdbc.sql("update users set password_hash = ?, must_change_password = true where id = ?").params(passwords.encode(temporary), id).update();
        audit.record(manager, "Mengatur ulang sandi", "Akun", id, null, Map.of("nama", account.name));
        return new NewAccount(row(id), temporary);
    }

    @Transactional
    public AccountRow setActive(CurrentUser manager, long id, boolean active) {
        var account = other(manager, id);
        jdbc.sql("update users set active = ? where id = ?").params(active, id).update();
        audit.record(manager, active ? "Membuka" : "Menutup", "Akun", id, Map.of("aktif", account.active), Map.of("aktif", active));
        return row(id);
    }

    @Transactional
    public void changePassword(CurrentUser user, String current, String password) {
        if (!passwords.matches(current, user.passwordHash())) throw Problem.badRequest("Kata sandi lama salah.");
        if (current.equals(password)) throw Problem.badRequest("Kata sandi baru harus berbeda dari yang lama.");
        jdbc.sql("update users set password_hash = ?, must_change_password = false where id = ?").params(passwords.encode(password), user.id()).update();
        audit.record(user, "Mengganti sandi", "Akun", user.id(), null, null);
    }

    /** A manager cannot lock themselves out, so there is always one manager left. */
    private AccountRow other(CurrentUser manager, long id) {
        if (manager.id() == id) throw Problem.badRequest("Akunmu sendiri tidak bisa diubah dari sini.");
        return row(id);
    }

    private AccountRow row(long id) {
        return jdbc.sql(ROW + "where users.id = ?").param(id).query(AccountRow.class).optional()
            .orElseThrow(() -> Problem.notFound("Akun tidak ditemukan."));
    }

    private long insert(String name, String email, String password, Role role, @Nullable Long memberId, boolean mustChange) {
        try {
            return jdbc.sql("insert into users (name, email, password_hash, role, member_id, must_change_password) values (?, ?, ?, ?, ?, ?) returning id")
                .params(name, email, passwords.encode(password), role.name(), memberId, mustChange).query(Long.class).single();
        } catch (DuplicateKeyException error) {
            throw Problem.conflict("Email atau anggota ini sudah punya akun.");
        }
    }

    private String temporaryPassword() {
        return random.ints(12, 0, LETTERS.length()).mapToObj(i -> String.valueOf(LETTERS.charAt(i))).collect(Collectors.joining());
    }
}
