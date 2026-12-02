package br.com.metalstock.config;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import br.com.metalstock.service.PainelService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:metalstock-demo-teste;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("demo")
class DadosDemonstracaoTests {

    @Autowired private DadosDemonstracao dados;
    @Autowired private MaterialRepository materiais;
    @Autowired private FuncionarioRepository funcionarios;
    @Autowired private MovimentacaoRepository movimentacoes;
    @Autowired private PainelService painel;

    @Test
    void deveCarregarDadosPorMovimentacoesSemDuplicarNaSegundaExecucao() {
        assertThat(materiais.count()).isEqualTo(3);
        assertThat(painel.resumo().alertasEstoque()).isEqualTo(1);
        assertThat(funcionarios.count()).isEqualTo(2);
        assertThat(movimentacoes.count()).isEqualTo(4);
        assertThat(materiais.findByNomeContainingIgnoreCase("chapa").getFirst().getQuantidadeEstoque())
                .isEqualByComparingTo("230");
        assertThat(materiais.findByNomeContainingIgnoreCase("parafuso").getFirst().getQuantidadeEstoque())
                .isEqualByComparingTo("200");
        assertThat(materiais.findByNomeContainingIgnoreCase("tubo").getFirst().getStatus())
                .isEqualTo(StatusMaterial.EM_INSPECAO);
        dados.run();
        assertThat(materiais.count()).isEqualTo(3);
        assertThat(funcionarios.count()).isEqualTo(2);
        assertThat(movimentacoes.count()).isEqualTo(4);
        assertThat(materiais.findByNomeContainingIgnoreCase("chapa").getFirst().getQuantidadeEstoque())
                .isEqualByComparingTo("230");
    }
}
