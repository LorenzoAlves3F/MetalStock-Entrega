package br.com.metalstock.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracaoOpenApi {

    @Bean
    public OpenAPI documentacaoApi() {
        return new OpenAPI().info(new Info().title("MetalStock API").version("1.0")
                .description("Inventário metalúrgico — Lorenzo e Carlos. "
                        + "Todos os contratos usam DTOs. POST retorna 201 com Location, consultas e alterações 200, "
                        + "exclusão 204, dados inválidos 400, recurso ausente 404 e conflitos 409. "
                        + "Erros seguem ErroResposta (timestamp, status, erro, mensagem, caminho e campos opcionais). "
                        + "Datas e saldos são calculados pelo servidor. Listagens usam pagina (padrão 0) e tamanho "
                        + "(padrão 20, máximo 100), com arrays de DTOs e cabeçalhos X-Pagina, X-Tamanho, "
                        + "X-Total-Registros e X-Total-Paginas. Consulte o README para as quatro regras de negócio."));
    }
}
