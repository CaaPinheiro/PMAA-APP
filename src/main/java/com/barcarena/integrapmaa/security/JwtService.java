package com.barcarena.integrapmaa.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Date;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private Key chave() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String gerarToken(String login, String papel, Long id, long versaoSessao) {
        return Jwts.builder()
                .setSubject(login)
                .claim("papel", papel)
                .claim("id", id)
                .claim("versaoSessao", versaoSessao)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(chave(), SignatureAlgorithm.HS256)
                .compact();
    }

    /** Dados confiaveis extraidos de um token com assinatura e validade conferidas. */
    public record TokenPayload(String login, String papel, Long id, Long versaoSessao) {}

    /**
     * Valida assinatura e expiracao e devolve os claims usados na autenticacao
     * em uma unica leitura. Retorna {@code null} para token ausente, malformado,
     * com assinatura invalida ou expirado.
     */
    public TokenPayload validar(String token) {
        try {
            Claims claims = claims(token);
            Object id = claims.get("id");
            Object versaoSessao = claims.get("versaoSessao");
            return new TokenPayload(
                    claims.getSubject(),
                    claims.get("papel", String.class),
                    id instanceof Number numero ? numero.longValue() : null,
                    versaoSessao instanceof Number numero ? numero.longValue() : null);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    private Claims claims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(chave())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
