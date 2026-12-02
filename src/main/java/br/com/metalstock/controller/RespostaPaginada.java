package br.com.metalstock.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;

final class RespostaPaginada {

    private RespostaPaginada() {
    }

    static <T> ResponseEntity<List<T>> de(Page<T> pagina) {
        return ResponseEntity.ok()
                .header("X-Pagina", Integer.toString(pagina.getNumber()))
                .header("X-Tamanho", Integer.toString(pagina.getSize()))
                .header("X-Total-Registros", Long.toString(pagina.getTotalElements()))
                .header("X-Total-Paginas", Integer.toString(pagina.getTotalPages()))
                .body(pagina.getContent());
    }
}
