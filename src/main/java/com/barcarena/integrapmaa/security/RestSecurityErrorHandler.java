package com.barcarena.integrapmaa.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Respostas JSON para as falhas barradas pela cadeia de seguranca.
 *
 * Sem um ponto de entrada configurado o Spring Security usa
 * Http403ForbiddenEntryPoint, o que faz requisicoes sem token (ou com token
 * invalido/expirado) receberem 403 em vez de 401. Aqui separamos os dois casos:
 * nao autenticado -> 401; autenticado sem permissao -> 403.
 *
 * O corpo segue o formato do GlobalExceptionHandler ({ timestamp, status,
 * mensagem }) e nunca expoe detalhes da excecao, do token ou do usuario.
 */
@Component
@RequiredArgsConstructor
public class RestSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String MENSAGEM_NAO_AUTENTICADO = "Sessao invalida ou expirada. Entre novamente.";
    static final String MENSAGEM_ACESSO_NEGADO = "Acesso negado. Voce nao tem permissao para esta operacao.";

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        escrever(response, HttpServletResponse.SC_UNAUTHORIZED, MENSAGEM_NAO_AUTENTICADO);
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        escrever(response, HttpServletResponse.SC_FORBIDDEN, MENSAGEM_ACESSO_NEGADO);
    }

    private void escrever(HttpServletResponse response, int status, String mensagem) throws IOException {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("timestamp", LocalDateTime.now().toString());
        corpo.put("status", status);
        corpo.put("mensagem", mensagem);

        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), corpo);
    }
}
