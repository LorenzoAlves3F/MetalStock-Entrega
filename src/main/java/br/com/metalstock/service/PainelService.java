package br.com.metalstock.service;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;

import br.com.metalstock.dto.AlertaEstoqueDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.dto.PainelRespostaDto;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PainelService {

    private final MaterialRepository materiais;
    private final FuncionarioRepository funcionarios;
    private final MovimentacaoRepository movimentacoes;
    private final Clock relogio;

    public PainelService(MaterialRepository materiais, FuncionarioRepository funcionarios,
            MovimentacaoRepository movimentacoes, Clock relogio) {
        this.materiais = materiais;
        this.funcionarios = funcionarios;
        this.movimentacoes = movimentacoes;
        this.relogio = relogio;
    }

    public PainelRespostaDto resumo() {
        return new PainelRespostaDto(materiais.count(), funcionarios.countByAtivoTrue(),
                movimentacoes.countByStatus(StatusMovimentacao.EFETIVADA), materiais.contarEstoqueBaixo(),
                materiais.countByStatus(StatusMaterial.EM_INSPECAO),
                materiais.calcularValorEstoque().setScale(2, RoundingMode.HALF_UP), Instant.now(relogio));
    }

    public Page<AlertaEstoqueDto> alertas(PaginacaoDto paginacao) {
        return materiais.buscarEstoqueBaixo(PageRequest.of(paginacao.pagina(), paginacao.tamanho()))
                .map(material -> new AlertaEstoqueDto(material.getId(), material.getCodigo(), material.getNome(),
                        material.getQuantidadeEstoque(), material.getEstoqueMinimo(),
                        material.getEstoqueMinimo().subtract(material.getQuantidadeEstoque()),
                        material.getUnidadeMedida(), material.getLocalizacao(), material.getStatus(),
                        material.getQuantidadeEstoque().signum() == 0 ? "CRITICO" : "ATENCAO"));
    }
}
