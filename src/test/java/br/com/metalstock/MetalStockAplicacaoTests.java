package br.com.metalstock;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class MetalStockAplicacaoTests {

    @Autowired
    private DataSource fonteDados;

    @Test
    void deveInicializarAplicacaoComBancoH2EmMemoria() throws Exception {
        try (Connection conexao = fonteDados.getConnection()) {
            assertThat(conexao.isValid(2)).isTrue();
            assertThat(conexao.getMetaData().getURL()).isEqualTo("jdbc:h2:mem:metalstock");
            assertThat(conexao.getMetaData().getDatabaseProductName()).isEqualTo("H2");
        }
    }
}
