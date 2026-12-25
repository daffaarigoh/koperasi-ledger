package id.koperasi.auth;

import id.koperasi.common.Problem;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The signed-in user, kept in the server-side session. */
public record CurrentUser(long id, String name, String email, Role role, Long memberId, String passwordHash, boolean mustChangePassword) implements UserDetails {
    public boolean owns(long memberId) {
        return this.memberId != null && this.memberId == memberId;
    }

    /** Nobody may process their own money, whatever their role. */
    public void mustNotOwn(long memberId) {
        if (owns(memberId)) throw Problem.forbidden("Kamu tidak bisa memproses transaksi milikmu sendiri.");
    }

    public long ownMember() {
        if (memberId == null) throw Problem.forbidden("Akun ini bukan akun anggota.");
        return memberId;
    }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        // Someone with a temporary password can only replace it.
        return List.of(new SimpleGrantedAuthority(mustChangePassword ? "ROLE_NEW" : "ROLE_" + role));
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public String toString() { return "CurrentUser[" + id + ", " + role + "]"; }
}
