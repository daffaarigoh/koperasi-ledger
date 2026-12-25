package id.koperasi.auth;

import id.koperasi.common.Problem;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Ten attempts a minute for each address and email together. Kept in memory, because the app runs as one server. */
@Component
class LoginThrottle {
    private static final int LIMIT = 10;
    private record Window(long minute, int attempts) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    void check(String address, String email) {
        var minute = clock.millis() / 60_000;
        if (windows.size() > 10_000) windows.values().removeIf(window -> window.minute < minute);
        var window = windows.merge(address + "|" + email, new Window(minute, 1),
            (old, first) -> old.minute == minute ? new Window(minute, old.attempts + 1) : first);
        if (window.attempts > LIMIT) throw Problem.tooMany("Terlalu banyak percobaan. Coba lagi satu menit lagi.");
    }
}
