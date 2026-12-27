package com.barcarena.integrapmaa;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class EnderecoSchemaMigrationTest {

    @Test
    void migraSchemaExistenteMantendoRegistrosEOutrasColunas() {
        JdbcTemplate jdbc = novoBanco("endereco-migration-existente");
        jdbc.execute("""
                CREATE TABLE agricultores (
                    id BIGINT PRIMARY KEY,
                    nome VARCHAR(150),
                    bairro_comunidade VARCHAR(120),
                    localidade_regiao VARCHAR(120),
                    cidade VARCHAR(100),
                    uf VARCHAR(2),
                    cep VARCHAR(8)
                )
                """);
        jdbc.execute("""
                CREATE TABLE beneficiarios (
                    id BIGINT PRIMARY KEY,
                    nome VARCHAR(150),
                    responsavel VARCHAR(150),
                    bairro_comunidade VARCHAR(120),
                    localidade_regiao VARCHAR(120),
                    cidade VARCHAR(100),
                    uf VARCHAR(2),
                    cep VARCHAR(8)
                )
                """);
        jdbc.update("INSERT INTO agricultores VALUES (1, 'Agricultor legado', 'Centro', 'Teste', 'Barcarena', 'PA', '68447000')");
        jdbc.update("INSERT INTO beneficiarios VALUES (2, 'Beneficiario legado', 'Responsavel', 'Vila', 'Teste', 'Barcarena', 'PA', '68447000')");

        migrar(jdbc.getDataSource());

        assertThat(colunaExiste(jdbc, "agricultores", "localidade_regiao")).isFalse();
        assertThat(colunaExiste(jdbc, "beneficiarios", "localidade_regiao")).isFalse();
        for (String tabela : new String[]{"agricultores", "beneficiarios"}) {
            assertThat(colunaExiste(jdbc, tabela, "bairro_comunidade")).isTrue();
            assertThat(colunaExiste(jdbc, tabela, "cidade")).isTrue();
            assertThat(colunaExiste(jdbc, tabela, "uf")).isTrue();
            assertThat(colunaExiste(jdbc, tabela, "cep")).isTrue();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class)).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject("SELECT nome FROM agricultores WHERE id = 1", String.class))
                .isEqualTo("Agricultor legado");
        assertThat(jdbc.queryForObject("SELECT bairro_comunidade FROM agricultores WHERE id = 1", String.class))
                .isEqualTo("Centro");
        assertThat(jdbc.queryForObject("SELECT nome FROM beneficiarios WHERE id = 2", String.class))
                .isEqualTo("Beneficiario legado");
        assertThat(jdbc.queryForObject("SELECT bairro_comunidade FROM beneficiarios WHERE id = 2", String.class))
                .isEqualTo("Vila");
    }

    @Test
    void scriptDeCompatibilidadeRodaEmBancoNovoSemTabelas() {
        JdbcTemplate jdbc = novoBanco("endereco-migration-vazio");

        migrar(jdbc.getDataSource());
        assertThat(colunaExiste(jdbc, "agricultores", "localidade_regiao")).isFalse();
        assertThat(colunaExiste(jdbc, "beneficiarios", "localidade_regiao")).isFalse();
    }

    private JdbcTemplate novoBanco(String nome) {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + nome + ";DB_CLOSE_DELAY=-1", "sa", "");
        return new JdbcTemplate(dataSource);
    }

    private void migrar(DataSource dataSource) {
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V1__remover_localidade_regiao_enderecos.sql"))
                .execute(dataSource);
    }

    private boolean colunaExiste(JdbcTemplate jdbc, String tabela, String coluna) {
        Integer quantidade = jdbc.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class,
                tabela.toUpperCase(),
                coluna.toUpperCase());
        return quantidade != null && quantidade > 0;
    }
}
