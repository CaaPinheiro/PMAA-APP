package com.barcarena.integrapmaa.config;

import com.barcarena.integrapmaa.security.JwtFilter;
import com.barcarena.integrapmaa.security.RestSecurityErrorHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtFilter jwtFilter;
    private final RestSecurityErrorHandler securityErrorHandler;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Navegacao e arquivos da SPA nova (History API).
                // O fallback so existe em /novo/** durante a transicao.
                .requestMatchers("/novo", "/novo/**").permitAll()
                // Frontend legado continua servido em / ate o corte.
                .requestMatchers("/",
                        "/index.html",
                        "/css/**",
                        "/js/**",
                        "/favicon.ico",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/swagger-ui.html",
                        "/error")
                    .permitAll()
                .requestMatchers("/api/auth/login").permitAll()
                // O console do H2 NAO e liberado: ele da acesso total ao banco
                // (CPFs, hashes de senha, pagamentos) sem pedir login do sistema.
                // Selecao minima de funcionarios para formularios (ex.: "Recebido por").
                // Precisa vir antes da regra administrativa abaixo para nao ser barrada.
                .requestMatchers("/api/funcionarios/opcoes").authenticated()
                // RF07 - operacoes administrativas restritas
                .requestMatchers("/api/funcionarios/**").hasRole("ADMINISTRADOR")
                .requestMatchers("/api/pagamentos/**").hasRole("ADMINISTRADOR")
                .requestMatchers("/api/saldos/**").hasRole("ADMINISTRADOR")
                .anyRequest().authenticated()
            )
            // Sem esta configuracao o Spring usa Http403ForbiddenEntryPoint e
            // requisicoes sem autenticacao recebem 403. Aqui a distincao fica
            // explicita: falha de autenticacao -> 401, falta de permissao -> 403.
            .exceptionHandling(e -> e
                .authenticationEntryPoint(securityErrorHandler)
                .accessDeniedHandler(securityErrorHandler))
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
