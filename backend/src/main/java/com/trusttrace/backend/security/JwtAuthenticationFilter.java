package com.trusttrace.backend.security;

import com.trusttrace.backend.entity.AccountStatus;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.repository.RevokedTokenRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;
    private final RevokedTokenRepository revokedTokenRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserAccountRepository userAccountRepository,
            RevokedTokenRepository revokedTokenRepository
    ) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawToken = header.substring(7).trim();
        if (rawToken.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtService.parseClaims(rawToken);
            String tokenId = claims.getId();
            String email = claims.getSubject();
            Instant issuedAt = claims.getIssuedAt() != null ? claims.getIssuedAt().toInstant() : Instant.EPOCH;

            if (tokenId != null && revokedTokenRepository.existsByTokenId(tokenId)) {
                filterChain.doFilter(request, response);
                return;
            }

            UserAccount user = userAccountRepository.findByEmailIgnoreCase(email).orElse(null);
            if (user == null || user.getStatus() != AccountStatus.ACTIVE) {
                filterChain.doFilter(request, response);
                return;
            }

            if (user.getTokensInvalidBefore() != null && issuedAt.isBefore(user.getTokensInvalidBefore())) {
                filterChain.doFilter(request, response);
                return;
            }

            TrustTracePrincipal principal = new TrustTracePrincipal(
                    user.getId(),
                    user.getPublicId(),
                    user.getEmail(),
                    user.getFullName(),
                    user.getRole(),
                    tokenId,
                    claims.getExpiration() != null ? claims.getExpiration().toInstant() : Instant.now()
            );

            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
            );
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);
        } catch (JwtException | IllegalArgumentException ignored) {
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
