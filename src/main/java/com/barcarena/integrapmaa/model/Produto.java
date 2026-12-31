package com.barcarena.integrapmaa.model;

import com.barcarena.integrapmaa.util.TextoNormalizador;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;

/** RF03 - Cadastro de produtos: Nome e Preco. */
@Entity
@Table(name = "produtos", uniqueConstraints = @UniqueConstraint(
        name = "uk_produtos_nome_normalizado", columnNames = "nome_normalizado"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Produto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Nome do produto e obrigatorio")
    @Column(nullable = false)
    private String nome;

    @JsonIgnore
    @Column(name = "nome_normalizado", nullable = false)
    private String nomeNormalizado;

    @Positive(message = "Preco deve ser maior que zero")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precoKg;

    @Column(nullable = false)
    @Builder.Default
    private boolean ativo = true;

    @PrePersist
    @PreUpdate
    private void sincronizarNomeNormalizado() {
        nomeNormalizado = TextoNormalizador.normalizar(nome);
    }
}
