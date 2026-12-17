package fr.iris.formation.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.repository.UtilisateurRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.bson.types.ObjectId;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtCookieFilter extends OncePerRequestFilter {

    public static final String COOKIE_NAME = "formation_session";
    private final JwtTokens tokens;
    private final UtilisateurRepository utilisateurs;

    public JwtCookieFilter(JwtTokens tokens, UtilisateurRepository utilisateurs) {
        this.tokens = tokens;
        this.utilisateurs = utilisateurs;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Cookie[] cookies = request.getCookies();
        List<Cookie> sessionCookies = cookies == null ? List.of() : Arrays.stream(cookies)
                .filter(cookie -> COOKIE_NAME.equals(cookie.getName()))
                .toList();
        if (sessionCookies.size() == 1) {
            authenticate(sessionCookies.getFirst().getValue());
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        Jwt jwt;
        try {
            jwt = tokens.decode(token);
        } catch (JwtException exception) {
            logger.debug("Rejected invalid session token");
            return;
        }
        String subject = jwt.getSubject();
        if (subject == null || !ObjectId.isValid(subject)) {
            logger.debug("Rejected session token with invalid subject");
            return;
        }
        utilisateurs.findById(new ObjectId(subject))
                .filter(user -> user.statut() == StatutCompte.ACTIF)
                .ifPresent(user -> {
                    CurrentUser principal = new CurrentUser(user.id(), user.email(), user.role());
                    var authentication = UsernamePasswordAuthenticationToken.authenticated(
                            principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                });
    }
}
