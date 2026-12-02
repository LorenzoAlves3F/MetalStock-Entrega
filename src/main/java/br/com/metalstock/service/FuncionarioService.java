package br.com.metalstock.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

import br.com.metalstock.dto.FuncionarioAtualizacaoDto;
import br.com.metalstock.dto.FuncionarioCriacaoDto;
import br.com.metalstock.dto.FuncionarioRespostaDto;
import br.com.metalstock.dto.FuncionarioStatusDto;
import br.com.metalstock.dto.PaginacaoDto;
import br.com.metalstock.entity.Funcionario;
import br.com.metalstock.exception.ConflitoException;
import br.com.metalstock.exception.RecursoNaoEncontradoException;
import br.com.metalstock.repository.FuncionarioRepository;
import br.com.metalstock.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class FuncionarioService {

    private final FuncionarioRepository funcionarios;
    private final MovimentacaoRepository movimentacoes;
    private final Clock relogio;

    public FuncionarioService(FuncionarioRepository funcionarios,
                              MovimentacaoRepository movimentacoes, Clock relogio) {
        this.funcionarios = funcionarios;
        this.movimentacoes = movimentacoes;
        this.relogio = relogio;
    }

    @Transactional
    public FuncionarioRespostaDto criar(FuncionarioCriacaoDto entrada) {
        String email = normalizarEmail(entrada.email());
        String matricula = normalizarMatricula(entrada.matricula());
        if (funcionarios.existsByEmailIgnoreCase(email)) {
            throw new ConflitoException("E-mail já cadastrado.");
        }
        if (funcionarios.existsByMatriculaIgnoreCase(matricula)) {
            throw new ConflitoException("Matrícula já cadastrada.");
        }
        Funcionario funcionario = new Funcionario(entrada.nome().strip(), email, matricula,
                entrada.setor().strip(), entrada.cargo().strip(), LocalDate.now(relogio));
        return paraResposta(funcionarios.save(funcionario));
    }

    public Page<FuncionarioRespostaDto> listar(PaginacaoDto paginacao) {
        return funcionarios.findAll(paginacao.paraConsulta()).map(this::paraResposta);
    }

    public FuncionarioRespostaDto buscarPorId(Long id) {
        return paraResposta(funcionarios.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionário não encontrado.")));
    }

    @Transactional
    public FuncionarioRespostaDto atualizar(Long id, FuncionarioAtualizacaoDto entrada) {
        Funcionario funcionario = buscarParaAlteracao(id);
        String email = normalizarEmail(entrada.email());
        String matricula = normalizarMatricula(entrada.matricula());
        if (funcionarios.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflitoException("E-mail já cadastrado.");
        }
        if (funcionarios.existsByMatriculaIgnoreCaseAndIdNot(matricula, id)) {
            throw new ConflitoException("Matrícula já cadastrada.");
        }
        funcionario.setNome(entrada.nome().strip());
        funcionario.setEmail(email);
        funcionario.setMatricula(matricula);
        funcionario.setSetor(entrada.setor().strip());
        funcionario.setCargo(entrada.cargo().strip());
        return paraResposta(funcionario);
    }

    @Transactional
    public FuncionarioRespostaDto alterarStatus(Long id, FuncionarioStatusDto entrada) {
        Funcionario funcionario = buscarParaAlteracao(id);
        funcionario.setAtivo(entrada.ativo());
        return paraResposta(funcionario);
    }

    @Transactional
    public void excluir(Long id) {
        Funcionario funcionario = buscarParaAlteracao(id);
        if (movimentacoes.existsByFuncionarioId(id)) {
            throw new ConflitoException("Não é possível excluir funcionário com histórico de movimentações.");
        }
        funcionarios.delete(funcionario);
    }

    private Funcionario buscarParaAlteracao(Long id) {
        return funcionarios.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionário não encontrado."));
    }

    private String normalizarEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private String normalizarMatricula(String matricula) {
        return matricula.strip().toUpperCase(Locale.ROOT);
    }

    private FuncionarioRespostaDto paraResposta(Funcionario funcionario) {
        return new FuncionarioRespostaDto(funcionario.getId(), funcionario.getNome(), funcionario.getEmail(),
                funcionario.getMatricula(), funcionario.getSetor(), funcionario.getCargo(),
                funcionario.getDataCadastro(), funcionario.isAtivo());
    }
}
