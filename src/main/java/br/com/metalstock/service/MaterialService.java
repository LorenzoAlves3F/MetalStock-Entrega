package br.com.metalstock.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import br.com.metalstock.dto.MaterialAtualizacaoDto;
import br.com.metalstock.dto.MaterialCriacaoDto;
import br.com.metalstock.dto.MaterialRespostaDto;
import br.com.metalstock.dto.MaterialStatusDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.entity.Material;
import br.com.metalstock.enums.UnidadeMedida;
import br.com.metalstock.exception.ConflitoException;
import br.com.metalstock.exception.DadosInvalidosException;
import br.com.metalstock.exception.RecursoNaoEncontradoException;
import br.com.metalstock.repository.MaterialRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MaterialService {

    private final MaterialRepository materiais;
    private final MovimentacaoRepository movimentacoes;

    public MaterialService(MaterialRepository materiais, MovimentacaoRepository movimentacoes) {
        this.materiais = materiais;
        this.movimentacoes = movimentacoes;
    }

    @Transactional
    public MaterialRespostaDto criar(MaterialCriacaoDto entrada) {
        String codigo = normalizarCodigo(entrada.codigo());
        if (materiais.existsByCodigoIgnoreCase(codigo)) {
            throw new ConflitoException("Código de material já cadastrado.");
        }
        validarEstoqueMinimo(entrada.unidadeMedida(), entrada.estoqueMinimo());
        Material material = new Material(codigo, entrada.nome().strip(),
                entrada.descricao() == null ? null : entrada.descricao().strip(), entrada.categoria(),
                entrada.unidadeMedida(), entrada.estoqueMinimo(), entrada.localizacao().strip(),
                entrada.custoUnitario());
        return paraResposta(materiais.save(material));
    }

    public Page<MaterialRespostaDto> listar(PaginacaoDto paginacao) {
        return materiais.findAll(paginacao.paraConsulta()).map(this::paraResposta);
    }

    public MaterialRespostaDto buscarPorId(Long id) {
        return paraResposta(materiais.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado.")));
    }

    public Page<MaterialRespostaDto> buscarPorNome(String nome, PaginacaoDto paginacao) {
        return materiais.findByNomeContainingIgnoreCase(nome.strip(), paginacao.paraConsulta())
                .map(this::paraResposta);
    }

    @Transactional
    public MaterialRespostaDto atualizar(Long id, MaterialAtualizacaoDto entrada) {
        Material material = buscarParaAlteracao(id);
        String codigo = normalizarCodigo(entrada.codigo());
        if (materiais.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
            throw new ConflitoException("Código de material já cadastrado.");
        }
        if (material.getUnidadeMedida() != entrada.unidadeMedida()
                && movimentacoes.existsByMaterialId(id)) {
            throw new ConflitoException(
                    "Não é possível alterar a unidade de medida de material com histórico de movimentações.");
        }
        validarEstoqueMinimo(entrada.unidadeMedida(), entrada.estoqueMinimo());
        material.setCodigo(codigo);
        material.setNome(entrada.nome().strip());
        material.setDescricao(entrada.descricao() == null ? null : entrada.descricao().strip());
        material.setCategoria(entrada.categoria());
        material.setUnidadeMedida(entrada.unidadeMedida());
        material.setEstoqueMinimo(entrada.estoqueMinimo());
        material.setLocalizacao(entrada.localizacao().strip());
        material.setCustoUnitario(entrada.custoUnitario());
        return paraResposta(material);
    }

    @Transactional
    public MaterialRespostaDto alterarStatus(Long id, MaterialStatusDto entrada) {
        Material material = buscarParaAlteracao(id);
        material.setStatus(entrada.status());
        return paraResposta(material);
    }

    @Transactional
    public void excluir(Long id) {
        Material material = buscarParaAlteracao(id);
        if (movimentacoes.existsByMaterialId(id)) {
            throw new ConflitoException("Não é possível excluir material com histórico de movimentações.");
        }
        materiais.delete(material);
    }

    private Material buscarParaAlteracao(Long id) {
        return materiais.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }

    private String normalizarCodigo(String codigo) {
        return codigo.strip().toUpperCase(Locale.ROOT);
    }

    private void validarEstoqueMinimo(UnidadeMedida unidade, BigDecimal estoqueMinimo) {
        if (unidade == UnidadeMedida.UNIDADE && estoqueMinimo.stripTrailingZeros().scale() > 0) {
            throw new DadosInvalidosException("O estoque mínimo para UNIDADE deve ser inteiro.");
        }
    }

    private MaterialRespostaDto paraResposta(Material material) {
        List<String> avisos = material.getCustoUnitario().signum() == 0
                ? List.of("Material com custo unitário zero.") : List.of();
        return new MaterialRespostaDto(material.getId(), material.getCodigo(), material.getNome(),
                material.getDescricao(), material.getCategoria(), material.getUnidadeMedida(),
                material.getQuantidadeEstoque(), material.getEstoqueMinimo(), material.getLocalizacao(),
                material.getCustoUnitario(), material.getStatus(),
                material.getQuantidadeEstoque().compareTo(material.getEstoqueMinimo()) < 0, avisos);
    }
}
