package com.barcarena.integrapmaa.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final FuncionarioRepository funcionarioRepository;
    private final RestSecurityErrorHandler securityErrorHandler;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            JwtService.TokenPayload payload = jwtService.validar(token);
            if (payload == null
                    || payload.login() == null
                    || payload.id() == null
                    || payload.versaoSessao() == null) {
                rejeitar(request, response);
                return;
            }

            var funcionario = funcionarioRepository.findById(payload.id()).orElse(null);
            if (funcionario == null
                    || !funcionario.isAtivo()
                    || !funcionario.getLogin().equals(payload.login())
                    || funcionario.getVersaoSessao() != payload.versaoSessao()) {
                rejeitar(request, response);
                return;
            }

            var principal = new FuncionarioAutenticado(
                    funcionario.getId(),
                    funcionario.getLogin(),
                    funcionario.getNome(),
                    funcionario.getCargo(),
                    funcionario.getPapel(),
                    funcionario.getVersaoSessao());
            var auth = new UsernamePasswordAuthenticationToken(
                    principal, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + funcionario.getPapel().name())));
            SecurityContextHolder.getContext().setAuthentication(auth);
        } else if (header != null && header.toLowerCase().startsWith("bearer")) {
            rejeitar(request, response);
            return;
        }

        chain.doFilter(request, response);
    }

    private void rejeitar(HttpServletRequest request, HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext();
        securityErrorHandler.commence(
                request, response, new InsufficientAuthenticationException("JWT invalido"));
    }
}
