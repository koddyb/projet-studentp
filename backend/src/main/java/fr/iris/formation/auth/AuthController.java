package fr.iris.formation.auth;

import java.time.Instant;

import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.security.CurrentUser;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService auth;
    private final JwtTokens tokens;
    private final CookieCsrfTokenRepository csrfTokens;

    public AuthController(AuthService auth, JwtTokens tokens, CookieCsrfTokenRepository csrfTokens) {
        this.auth = auth;
        this.tokens = tokens;
        this.csrfTokens = csrfTokens;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentResponse register(@Valid @RequestBody RegisterRequest request) {
        AuthService.RegisteredStudent result = auth.register(
                request.nom(), request.prenom(), request.email(), request.motDePasse(), request.niveau());
        var student = result.etudiant();
        return new StudentResponse(student.id().toHexString(), student.nom(), student.prenom(), student.email(),
                student.niveau(), StatutCompte.ACTIF, result.dateCreation());
    }

    @PostMapping("/login")
    public SessionResponse login(@Valid @RequestBody LoginRequest credentials,
            HttpServletRequest request, HttpServletResponse response) {
        Utilisateur user = auth.authenticate(credentials.email(), credentials.motDePasse());
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie(tokens.issue(user.id()), request, false).toString());
        csrfTokens.saveToken(null, request, response);
        return new SessionResponse(user.id().toHexString(), user.email(), user.role(), user.statut());
    }

    @GetMapping("/me")
    public SessionResponse me(@AuthenticationPrincipal CurrentUser user) {
        return new SessionResponse(user.id().toHexString(), user.email(), user.role(), StatutCompte.ACTIF);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie("", request, true).toString());
        csrfTokens.saveToken(null, request, response);
    }

    private ResponseCookie sessionCookie(String value, HttpServletRequest request, boolean clear) {
        return ResponseCookie.from(JwtCookieFilter.COOKIE_NAME, value)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(clear ? 0 : JwtTokens.LIFETIME.toSeconds())
                .build();
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String motDePasse) {
        public LoginRequest {
            email = email == null ? null : email.strip();
        }
    }

    public record RegisterRequest(
            @NotBlank String nom, @NotBlank String prenom, @NotBlank @Email String email,
            @NotBlank @Size(min = 8) String motDePasse, @NotNull Niveau niveau) {
        public RegisterRequest {
            email = email == null ? null : email.strip();
        }
    }

    public record CsrfResponse(String token) {
    }

    public record SessionResponse(String id, String email, Role role, StatutCompte statut) {
    }

    public record StudentResponse(String id, String nom, String prenom, String email, Niveau niveau,
            StatutCompte statut, Instant dateCreation) {
    }
}
