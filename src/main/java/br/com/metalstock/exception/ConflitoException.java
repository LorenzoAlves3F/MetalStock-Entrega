package br.com.metalstock.exception;

public class ConflitoException extends RegraNegocioException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
