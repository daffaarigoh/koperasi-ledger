package id.koperasi.auth;

import id.koperasi.common.Problem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    record LoginBody(
        @NotBlank(message = "Isi emailmu.") @Size(max = 200) String email,
        @NotBlank(message = "Isi kata sandimu.") @Size(max = 200) String password) {}

    record UserView(String name, String email, Role role, @Nullable Long memberId) {
        static UserView of(CurrentUser user) {
            return new UserView(user.name(), user.email(), user.role(), user.memberId());
        }
    }

    private final AuthenticationManager manager;
    private final SecurityContextRepository contexts;
    private final LoginThrottle throttle;

    AuthController(AuthenticationManager manager, SecurityContextRepository contexts, LoginThrottle throttle) {
        this.manager = manager;
        this.contexts = contexts;
        this.throttle = throttle;
    }

    @PostMapping("/login")
    UserView login(@Valid @RequestBody LoginBody body, HttpServletRequest request, HttpServletResponse response) {
        var email = body.email().strip().toLowerCase(Locale.ROOT);
        throttle.check(request.getRemoteAddr(), email);
        try {
            var signedIn = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
            // A new session id, so an id known from before the login is useless.
            request.getSession();
            request.changeSessionId();
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(signedIn);
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, request, response);
            return UserView.of((CurrentUser) signedIn.getPrincipal());
        } catch (AuthenticationException error) {
            throw Problem.unauthorized("Email atau kata sandi salah.");
        }
    }

    @GetMapping("/me")
    UserView me(@AuthenticationPrincipal CurrentUser user) {
        return UserView.of(user);
    }
}
