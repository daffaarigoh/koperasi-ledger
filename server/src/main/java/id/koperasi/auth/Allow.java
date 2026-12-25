package id.koperasi.auth;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.springframework.security.access.prepost.PreAuthorize;

/** Who may call an endpoint. Without one of these, any signed-in user may. */
public interface Allow {
    @Retention(RetentionPolicy.RUNTIME) @PreAuthorize("hasRole('OFFICER')") @interface Officer {}
    @Retention(RetentionPolicy.RUNTIME) @PreAuthorize("hasRole('MANAGER')") @interface Manager {}
    @Retention(RetentionPolicy.RUNTIME) @PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')") @interface OfficerOrManager {}
    @Retention(RetentionPolicy.RUNTIME) @PreAuthorize("hasAnyRole('MANAGER', 'AUDITOR')") @interface ManagerOrAuditor {}
    @Retention(RetentionPolicy.RUNTIME) @PreAuthorize("hasAnyRole('OFFICER', 'MANAGER', 'AUDITOR')") @interface Staff {}
}
