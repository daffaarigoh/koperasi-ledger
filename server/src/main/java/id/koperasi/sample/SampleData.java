package id.koperasi.sample;

import id.koperasi.auth.CurrentUser;
import id.koperasi.auth.Role;
import id.koperasi.ledger.Account;
import id.koperasi.ledger.EntryKind;
import id.koperasi.ledger.Ledger;
import id.koperasi.ledger.Ledger.Line;
import id.koperasi.ledger.Ledger.NewEntry;
import id.koperasi.loan.LoanService;
import id.koperasi.loan.LoanViews.InstallmentView;
import id.koperasi.loan.Method;
import id.koperasi.member.SavingsService;
import id.koperasi.member.SavingsType;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * For development and tests only: fills an empty database with fictional people and six months of activity.
 * It does nothing unless SAMPLE_PASSWORD is set. Everything goes through the same services as real
 * requests, so the sample follows the same rules.
 */
@Component
class SampleData implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SampleData.class);
    private static final String[] FIRST = {"Raka", "Sinta", "Yoga", "Nadia", "Dimas", "Ayu", "Fajar", "Laras", "Bagas", "Maya",
        "Rizal", "Tari", "Hendra", "Wulan", "Galih", "Intan", "Arif", "Citra", "Joko", "Putri"};
    private static final String[] LAST = {"Wijaya", "Lestari", "Saputra", "Hartono", "Kirana", "Nugroho", "Siregar", "Wibowo"};
    private static final String[] DEPARTMENTS = {"Produksi", "Gudang", "Keuangan", "Pemasaran", "Teknik"};
    private static final String[] PURPOSES = {"Renovasi dapur", "Biaya sekolah anak", "Servis motor", "Modal usaha istri", "Biaya berobat orang tua"};

    /** Things happen in date order, like in a real cooperative. */
    private record Event(LocalDate on, Runnable action) {}

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final SavingsService savings;
    private final LoanService loans;
    private final Ledger ledger;
    private final LocalDate today;
    private final String samplePassword;
    // Always the same numbers, so every fresh install looks the same.
    private final Random random = new Random(20261225);

    SampleData(JdbcClient jdbc, PasswordEncoder passwords, SavingsService savings, LoanService loans, Ledger ledger, Clock clock, @Value("${app.sample-password}") String samplePassword) {
        this.samplePassword = samplePassword;
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.savings = savings;
        this.loans = loans;
        this.ledger = ledger;
        this.today = LocalDate.now(clock);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (samplePassword.isBlank()) return;
        if (samplePassword.length() < 8) throw new IllegalStateException("SAMPLE_PASSWORD needs at least 8 characters");
        if (jdbc.sql("select count(*) from users").query(Long.class).single() > 0) return;
        var start = today.minusMonths(6);
        var password = passwords.encode(samplePassword);
        jdbc.sql("insert into cooperative (name) values ('Koperasi Karyawan Mekar')").update();

        var members = new ArrayList<Long>();
        for (int i = 0; i < 40; i++) {
            members.add(jdbc.sql("insert into members (number, name, department, joined_on) values (?, ?, ?, ?) returning id")
                .params("A-%03d".formatted(i + 1), FIRST[i % 20] + " " + LAST[(i * 3 + i / 20) % 8], DEPARTMENTS[i % 5], start).query(Long.class).single());
        }
        var officer = user("petugas@example.com", "Rina Pertiwi", Role.OFFICER, null, password);
        var otherOfficer = user("petugas2@example.com", name(members.get(38)), Role.OFFICER, members.get(38), password);
        var manager = user("manajer@example.com", name(members.get(39)), Role.MANAGER, members.get(39), password);
        user("auditor@example.com", "Teguh Santoso", Role.AUDITOR, null, password);
        var borrowers = new ArrayList<CurrentUser>();
        for (int i = 0; i < 20; i++) {
            borrowers.add(user(i == 0 ? "anggota@example.com" : "anggota%d@example.com".formatted(i + 1), name(members.get(i)), Role.MEMBER, members.get(i), password));
        }

        ledger.post(new NewEntry(start, EntryKind.OPENING, "Modal awal koperasi", null, null, null, manager.id()),
            List.of(Line.debit(Account.CASH, 100_000_000), Line.credit(Account.CAPITAL, 100_000_000)));

        var events = new ArrayList<Event>();
        for (int i = 0; i < members.size(); i++) {
            var id = members.get(i);
            // Officers cannot handle their own savings, so the other one does.
            var clerk = i == 38 ? officer : i % 3 == 0 && i != 39 ? otherOfficer : officer;
            events.add(new Event(start, () -> savings.deposit(clerk, id, SavingsType.PRINCIPAL, SavingsService.PRINCIPAL_AMOUNT, start)));
            for (int month = 0; month < 6; month++) {
                var on = start.plusMonths(month).plusDays(random.nextInt(1, 6));
                events.add(new Event(on, () -> savings.deposit(clerk, id, SavingsType.MANDATORY, SavingsService.MANDATORY_AMOUNT, on)));
                if (random.nextInt(3) == 0) {
                    var amount = random.nextLong(1, 11) * 50_000;
                    var later = on.plusDays(random.nextInt(5, 15));
                    events.add(new Event(later, () -> savings.deposit(clerk, id, SavingsType.VOLUNTARY, amount, later)));
                    if (random.nextInt(4) == 0) {
                        var withdrawnOn = later.plusDays(3);
                        events.add(new Event(withdrawnOn, () -> savings.withdraw(clerk, id, amount / 2, withdrawnOn)));
                    }
                }
            }
        }

        // Members 2, 3, and 20 stay without a loan, so visitors can try to apply for one.
        for (int i = 0; i < 8; i++) {
            var borrower = borrowers.get(i == 0 ? 0 : i + 2);
            var months = i < 2 ? 12 : 6 + i;
            var on = today.minusMonths(5 - i % 4).plusDays(i == 6 ? -12 : i == 7 ? -9 : 9);
            // The last two borrowers stopped paying, so there is something to follow up.
            var paid = i == 6 ? 0 : i == 7 ? 1 : 99;
            events.add(new Event(on, () -> borrow(borrower, officer, manager, (3 + borrower.id() % 5) * 1_000_000, months, on, events, paid)));
        }
        for (int i = 0; i < 2; i++) {
            var borrower = borrowers.get(11 + i);
            var on = today.minusMonths(4).plusDays(i * 4L);
            events.add(new Event(on, () -> borrow(borrower, otherOfficer, manager, 1_500_000, 3, on, events, 99)));
        }
        for (int i = 0; i < 5; i++) {
            var borrower = borrowers.get(13 + i);
            var step = i;
            var on = today.minusDays(6 - i);
            events.add(new Event(on, () -> {
                var id = loans.submit(borrower, (step + 2) * 1_250_000L, 6 + step * 3, step % 2 == 0 ? Method.FLAT : Method.DECLINING, PURPOSES[step], on).loan().id();
                if (step == 4) loans.reject(officer, id, "Slip gaji belum dilampirkan.", on);
                if (step >= 2) return;
                loans.check(step == 0 ? officer : otherOfficer, id, "Angsuran di bawah 30% gaji.", on);
                if (step == 0) loans.approve(manager, id, on.plusDays(1));
            }));
        }

        // Loans add their own payments while the list is worked through.
        for (var next = first(events); next != null; next = first(events)) {
            events.remove(next);
            if (!next.on.isAfter(today)) next.action.run();
        }
        log.info("Sample data added. Sign in as anggota, petugas, manajer, or auditor @example.com with your SAMPLE_PASSWORD.");
    }

    private static Event first(List<Event> events) {
        return events.stream().min(Comparator.comparing(Event::on)).orElse(null);
    }

    private void borrow(CurrentUser borrower, CurrentUser officer, CurrentUser manager, long amount, int months, LocalDate on, List<Event> events, int paid) {
        var method = months % 2 == 0 ? Method.FLAT : Method.DECLINING;
        long id = loans.submit(borrower, amount, months, method, PURPOSES[months % 5], on).loan().id();
        loans.check(officer, id, "Angsuran di bawah 30% gaji.", on);
        loans.approve(manager, id, on);
        var schedule = loans.disburse(officer, id, on).installments();
        for (InstallmentView item : schedule.subList(0, Math.min(paid, schedule.size()))) {
            // Now and then someone pays a week late, with a small penalty.
            var payOn = item.dueOn().plusDays(random.nextInt(6) == 0 ? 7 : -random.nextInt(3));
            events.add(new Event(payOn, () -> {
                var due = loans.get(officer, id, payOn).installments().get(item.number() - 1);
                loans.pay(officer, id, due.total(), payOn);
            }));
        }
    }

    private String name(long memberId) {
        return jdbc.sql("select name from members where id = ?").param(memberId).query(String.class).single();
    }

    private CurrentUser user(String email, String name, Role role, Long memberId, String password) {
        long id = jdbc.sql("insert into users (email, password_hash, name, role, member_id) values (?, ?, ?, ?, ?) returning id")
            .params(email, password, name, role.name(), memberId).query(Long.class).single();
        return new CurrentUser(id, name, email, role, memberId, password, false);
    }
}
