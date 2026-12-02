package br.com.metalstock.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;

import br.com.metalstock.dto.MovimentacaoCriacaoDto;
import br.com.metalstock.dto.MovimentacaoRespostaDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.entity.Material;
import br.com.metalstock.entity.Movimentacao;
import br.com.metalstock.enums.StatusMaterial;
import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.exception.ConflitoException;
import br.com.metalstock.exception.DadosInvalidosException;
import br.com.metalstock.exception.RecursoNaoEncontradoException;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MovimentacaoService {

    private final MovimentacaoRepository movimentacoes;
    private final MaterialRepository materiais;
    private final FuncionarioRepository funcionarios;
    private final Clock relogio;
    private final BigDecimal limiteValorSaida;

    public MovimentacaoService(MovimentacaoRepository movimentacoes, MaterialRepository materiais,
            FuncionarioRepository funcionarios, Clock relogio,
            @Value("${metalstock.limite-valor-saida}") BigDecimal limiteValorSaida) {
        if (limiteValorSaida.signum() <= 0) {
            throw new IllegalArgumentException("O limite de saída deve ser positivo.");
        }
        this.movimentacoes = movimentacoes;
        this.materiais = materiais;
        this.funcionarios = funcionarios;
        this.relogio = relogio;
        this.limiteValorSaida = limiteValorSaida;
    }

    @Transactional
    public MovimentacaoRespostaDto criar(MovimentacaoCriacaoDto entrada) {

        Material material = buscarMaterialParaAlteracao(entrada.materialId());
        var funcionario = funcionarios.findByIdForUpdate(entrada.funcionarioId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionário não encontrado."));
        if (!funcionario.isAtivo()) {
            throw new ConflitoException("Funcionário inativo não pode registrar movimentações.");
        }
        validarDisponibilidade(material, entrada.tipo());
        if (material.getUnidadeMedida() == UnidadeMedida.UNIDADE
                && entrada.quantidade().stripTrailingZeros().scale() > 0) {
            throw new DadosInvalidosException("A quantidade para UNIDADE deve ser inteira.");
        }
        BigDecimal valor = entrada.quantidade().multiply(material.getCustoUnitario())
                .setScale(2, RoundingMode.HALF_UP);
        validarPrecisao(valor, "O valor total");
        if (entrada.tipo() == TipoMovimentacao.SAIDA && valor.compareTo(limiteValorSaida) > 0) {
            throw new ConflitoException("O valor da saída ultrapassa o limite de R$ "
                    + limiteValorSaida.toPlainString() + ".");
        }
        BigDecimal variacao = eSaida(entrada.tipo()) ? entrada.quantidade().negate() : entrada.quantidade();
        BigDecimal saldo = calcularSaldo(material, variacao);
        Movimentacao movimentacao = new Movimentacao(material, funcionario, entrada.tipo(),
                entrada.quantidade(), Instant.now(relogio), valor, saldo);
        material.setQuantidadeEstoque(saldo);
        return paraResposta(movimentacoes.save(movimentacao));
    }

    public Page<MovimentacaoRespostaDto> listar(PaginacaoDto paginacao) {
        return movimentacoes.findAll(paginacao.paraConsulta()).map(this::paraResposta);
    }

    public MovimentacaoRespostaDto buscarPorId(Long id) {
        return paraResposta(buscarMovimentacao(id));
    }

    public Page<MovimentacaoRespostaDto> listarPorMaterial(Long id, PaginacaoDto paginacao) {
        if (!materiais.existsById(id)) {
            throw new RecursoNaoEncontradoException("Material não encontrado.");
        }
        return movimentacoes.findByMaterialId(id, paginacao.paraConsulta()).map(this::paraResposta);
    }

    public Page<MovimentacaoRespostaDto> listarPorFuncionario(Long id, PaginacaoDto paginacao) {
        if (!funcionarios.existsById(id)) {
            throw new RecursoNaoEncontradoException("Funcionário não encontrado.");
        }
        return movimentacoes.findByFuncionarioId(id, paginacao.paraConsulta()).map(this::paraResposta);
    }

    @Transactional
    public MovimentacaoRespostaDto cancelar(Long id) {

        Long materialId = movimentacoes.buscarMaterialId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Movimentação não encontrada."));
        Material material = buscarMaterialParaAlteracao(materialId);
        Movimentacao movimentacao = buscarMovimentacao(id);
        if (movimentacao.getStatus() == StatusMovimentacao.CANCELADA) {
            throw new ConflitoException("A movimentação já foi cancelada.");
        }
        BigDecimal estorno = eSaida(movimentacao.getTipo())
                ? movimentacao.getQuantidade() : movimentacao.getQuantidade().negate();
        BigDecimal saldo = calcularSaldo(material, estorno);
        material.setQuantidadeEstoque(saldo);
        movimentacao.setStatus(StatusMovimentacao.CANCELADA);
        movimentacao.setDataCancelamento(Instant.now(relogio));

        return paraResposta(movimentacao);
    }

    private Material buscarMaterialParaAlteracao(Long id) {
        return materiais.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }

    private Movimentacao buscarMovimentacao(Long id) {
        return movimentacoes.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Movimentação não encontrada."));
    }

    private void validarDisponibilidade(Material material, TipoMovimentacao tipo) {
        if (material.getStatus() == StatusMaterial.INATIVO) {
            throw new ConflitoException("Material inativo não admite novas movimentações.");
        }
        if (material.getStatus() == StatusMaterial.EM_INSPECAO && eSaida(tipo)) {
            throw new ConflitoException("Material em inspeção não permite retiradas.");
        }
    }

    private boolean eSaida(TipoMovimentacao tipo) {
        return tipo == TipoMovimentacao.SAIDA || tipo == TipoMovimentacao.AJUSTE_SAIDA;
    }

    private BigDecimal calcularSaldo(Material material, BigDecimal variacao) {
        BigDecimal saldo = material.getQuantidadeEstoque().add(variacao).setScale(3);
        if (saldo.signum() < 0) {
            throw new ConflitoException("Estoque insuficiente para realizar a operação.");
        }
        validarPrecisao(saldo, "O saldo resultante");
        return saldo;
    }

    private void validarPrecisao(BigDecimal valor, String campo) {
        if (valor.precision() > 19) {
            throw new DadosInvalidosException(campo + " ultrapassa a capacidade numérica do sistema.");
        }
    }

    private MovimentacaoRespostaDto paraResposta(Movimentacao movimentacao) {
        return new MovimentacaoRespostaDto(movimentacao.getId(), movimentacao.getMaterial().getId(),
                movimentacao.getFuncionario().getId(), movimentacao.getTipo(), movimentacao.getQuantidade(),
                movimentacao.getDataMovimentacao(), movimentacao.getStatus(), movimentacao.getValorTotal(),
                movimentacao.getSaldoAposMovimentacao(), movimentacao.getDataCancelamento());
    }
}
