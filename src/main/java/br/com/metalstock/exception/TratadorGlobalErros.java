package br.com.metalstock.exception;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import br.com.metalstock.dto.CampoErro;
import br.com.metalstock.dto.ErroResposta;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class TratadorGlobalErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorGlobalErros.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<Object> tratarRecursoNaoEncontrado(RecursoNaoEncontradoException erro,
                                                            WebRequest requisicao) {
        return responder(erro, HttpStatus.NOT_FOUND, HttpHeaders.EMPTY, requisicao,
                erro.getMessage(), List.of());
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<Object> tratarRegraNegocio(RegraNegocioException erro, WebRequest requisicao) {
        return responder(erro, HttpStatus.CONFLICT, HttpHeaders.EMPTY, requisicao,
                erro.getMessage(), List.of());
    }

    @ExceptionHandler(DadosInvalidosException.class)
    public ResponseEntity<Object> tratarDadosInvalidos(DadosInvalidosException erro, WebRequest requisicao) {
        return responder(erro, HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY, requisicao,
                erro.getMessage(), List.of());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> tratarViolacoes(ConstraintViolationException erro, WebRequest requisicao) {
        List<CampoErro> campos = erro.getConstraintViolations().stream()
                .map(violacao -> new CampoErro(violacao.getPropertyPath().toString(), violacao.getMessage()))
                .toList();
        return responder(erro, HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY, requisicao,
                "Os dados informados são inválidos.", campos);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> tratarIntegridade(DataIntegrityViolationException erro,
                                                   WebRequest requisicao) {
        return responder(erro, HttpStatus.CONFLICT, HttpHeaders.EMPTY, requisicao,
                "A operação viola a unicidade ou os vínculos dos dados.", List.of());
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Object> tratarConcorrencia(Exception erro, WebRequest requisicao) {
        return responder(erro, HttpStatus.CONFLICT, HttpHeaders.EMPTY, requisicao,
                "O registro está sendo alterado. Tente novamente.", List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> tratarErroInesperado(Exception erro, WebRequest requisicao) {
        LOG.error("Erro inesperado ao processar {}.", caminho(requisicao), erro);
        return responder(erro, HttpStatus.INTERNAL_SERVER_ERROR, HttpHeaders.EMPTY, requisicao,
                "Não foi possível concluir a operação. Tente novamente mais tarde.", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException erro,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        List<CampoErro> campos = erro.getBindingResult().getAllErrors().stream()
                .map(falha -> new CampoErro(
                        falha instanceof org.springframework.validation.FieldError campo
                                ? campo.getField() : "requisicao",
                        falha.getDefaultMessage() == null ? "Valor inválido." : falha.getDefaultMessage()))
                .toList();
        return responder(erro, status, cabecalhos, requisicao, "Os dados informados são inválidos.", campos);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException erro,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        return responder(erro, status, cabecalhos, requisicao,
                "JSON inválido: confira os campos, tipos e valores informados.", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException erro,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        return responder(erro, status, cabecalhos, requisicao,
                "Um parâmetro da requisição possui tipo inválido.", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception erro, Object corpo,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        return responder(erro, status, cabecalhos, requisicao, mensagemPadrao(status.value()), List.of());
    }

    private ResponseEntity<Object> responder(Exception erro, HttpStatusCode status, HttpHeaders cabecalhos,
            WebRequest requisicao, String mensagem, List<CampoErro> campos) {
        List<CampoErro> camposOrdenados = campos.stream().distinct()
                .sorted(Comparator.comparing(CampoErro::campo).thenComparing(CampoErro::mensagem)).toList();
        ErroResposta resposta = new ErroResposta(Instant.now(), status.value(), descricaoStatus(status.value()),
                mensagem, caminho(requisicao), camposOrdenados);
        return super.handleExceptionInternal(erro, resposta, cabecalhos, status, requisicao);
    }

    private String caminho(WebRequest requisicao) {
        return requisicao instanceof ServletWebRequest servlet
                ? servlet.getRequest().getRequestURI() : requisicao.getDescription(false);
    }

    private String descricaoStatus(int status) {
        return switch (status) {
            case 400 -> "Requisição inválida";
            case 404 -> "Não encontrado";
            case 405 -> "Método não permitido";
            case 406 -> "Representação não disponível";
            case 409 -> "Conflito";
            case 415 -> "Tipo de conteúdo não suportado";
            case 500 -> "Erro interno do servidor";
            default -> "Erro HTTP";
        };
    }

    private String mensagemPadrao(int status) {
        return switch (status) {
            case 400 -> "Os dados da requisição são inválidos.";
            case 404 -> "Recurso não encontrado.";
            case 405 -> "Método HTTP não permitido para este recurso.";
            case 406 -> "O formato de resposta solicitado não está disponível.";
            case 415 -> "Tipo de conteúdo não suportado para este recurso.";
            default -> "Não foi possível processar a requisição.";
        };
    }
}
