package fr.iris.formation.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import fr.iris.formation.security.SecurityErrorHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

import fr.iris.formation.repository.UtilisateurRepository;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setHeaderName("X-CSRF-Token");
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie.httpOnly(true).sameSite("Lax"));
        return repository;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory factory) {
        return new MongoTransactionManager(factory);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtTokens tokens, UtilisateurRepository utilisateurs,
            CookieCsrfTokenRepository csrfTokens, SecurityErrorHandler errors,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        return http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(frameOptions -> frameOptions.deny())
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "Referrer-Policy", "no-referrer"))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "Permissions-Policy", "camera=(), microphone=(), geolocation=()")))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/auth/csrf", "/auth/login", "/auth/register")
                        .permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new ForwardedHttpsFilter(), DisableEncodeUrlFilter.class)
                .addFilterBefore(new JwtCookieFilter(tokens, utilisateurs), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new UnexpectedErrorFilter(exceptionResolver), JwtCookieFilter.class)
                .build();
    }

    /**
     * Marks requests forwarded by a TLS proxy as secure, so cookies get the Secure attribute. It can only
     * upgrade a request: a forged header never removes a protection, and plain local http is unchanged.
     */
    private static final class ForwardedHttpsFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String proto = request.getHeader("X-Forwarded-Proto");
            if (proto == null || !proto.split(",", 2)[0].strip().equalsIgnoreCase("https")) {
                chain.doFilter(request, response);
                return;
            }
            chain.doFilter(new HttpServletRequestWrapper(request) {
                @Override
                public boolean isSecure() {
                    return true;
                }
            }, response);
        }
    }

    /**
     * Hands errors raised before the controllers, such as a database failure while reading the session, to
     * GlobalExceptionHandler. Left alone, they reach the container's /error page, which answers 401 without a session.
     */
    private static final class UnexpectedErrorFilter extends OncePerRequestFilter {

        private final HandlerExceptionResolver exceptionResolver;

        UnexpectedErrorFilter(HandlerExceptionResolver exceptionResolver) {
            this.exceptionResolver = exceptionResolver;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            try {
                chain.doFilter(request, response);
            } catch (AccessDeniedException | AuthenticationException exception) {
                throw exception;
            } catch (Exception exception) {
                if (response.isCommitted()
                        || exceptionResolver.resolveException(request, response, null, exception) == null) {
                    throw exception;
                }
            }
        }
    }
}
