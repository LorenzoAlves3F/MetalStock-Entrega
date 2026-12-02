# MetalStock

Sistema de controle de estoque de uma empresa metalúrgica fictícia, com interface web, API RESTful, materiais, funcionários responsáveis, movimentações e alertas automáticos de reposição.

**Integrantes:** Lorenzo e Carlos.
**Repositório:** [MetalStock-Entrega](https://github.com/LorenzoAlves3F/MetalStock-Entrega)

## Executar

Requisito: **JDK 21**. Maven é baixado pelo Wrapper; a primeira execução precisa de internet. Nenhum banco externo é necessário.

Para baixar o projeto com Git:

```powershell
git clone https://github.com/LorenzoAlves3F/MetalStock-Entrega.git
cd MetalStock-Entrega
```

Se baixar pelo botão **Code → Download ZIP**, extraia os arquivos e abra um terminal na pasta que contém `pom.xml`.

Com Java 21 configurado no `PATH` ou em `JAVA_HOME`, abra o PowerShell na raiz do projeto:

```powershell
java -version
.\mvnw.cmd clean package
java -jar target/metalstock-0.0.1-SNAPSHOT.jar
```

Depois que a aplicação iniciar, abra **http://localhost:8080/** para usar a interface. O perfil padrão começa sem registros; para experimentar com dados cadastrados, utilize o perfil `demo` abaixo.

Com JDK 21 já configurado, também é possível iniciar com `.\mvnw.cmd spring-boot:run`. No Linux/macOS: `sh ./mvnw clean package`, seguido do mesmo comando `java -jar`. No VS Code, selecione o JDK 21 em **Java: Configure Java Runtime**. Java 8 não atende ao projeto.

Para iniciar **com exemplos prontos**, use:

```powershell
java -jar target/metalstock-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

O perfil `demo` carrega três materiais, dois funcionários e quatro movimentações, usando os services. Os saldos iniciais resultantes são: chapa 230 kg, parafusos 200 unidades e tubo 30 m (em inspeção). Os parafusos têm mínimo de 250 unidades para demonstrar o alerta de reposição. O carregamento só ocorre se as duas bases estiverem vazias; uma nova chamada não duplica os dados. O perfil padrão começa vazio.

A aplicação escuta em `127.0.0.1:8080`. Encerre com `Ctrl+C`. O H2 é **em memória**: os dados são perdidos quando o processo termina.

### Porta e prefixo de URL

Para executar sob um prefixo, sem alterar o código:

```powershell
java -jar target/metalstock-0.0.1-SNAPSHOT.jar --server.port=9090 --server.servlet.context-path=/metalstock
```

Nesse exemplo, a base da API é `http://localhost:9090/metalstock`; Swagger fica em `/metalstock/swagger-ui.html` e H2 em `/metalstock/h2-console`. Configure `baseUrl` no Postman com essa base, sem barra final. Os cabeçalhos `Location` são gerados a partir da requisição e incluem o prefixo. Porta e prefixo também podem ser definidos por `SERVER_PORT` e `SERVER_SERVLET_CONTEXT_PATH`. URLs dos exemplos são endereços locais padrão, não caminhos fixos de instalação.

| Recurso | Endereço |
|---|---|
| Interface web | http://localhost:8080/ |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Console H2 | http://localhost:8080/h2-console |

No H2: driver `org.h2.Driver`, URL `jdbc:h2:mem:metalstock`, usuário `sa`, senha vazia. A raiz `/` abre a interface; os recursos da API são acessados em `/api`.

## Interface web

A interface é servida pelo próprio Spring Boot, sem instalar Node.js e sem dependências de CDN. Os arquivos HTML, CSS, JavaScript e SVG estão em `src/main/resources/static`. Para acessá-la, inicie a aplicação e abra o endereço da raiz no navegador. Com um prefixo configurado, use a raiz desse prefixo, por exemplo `http://localhost:9090/metalstock/`.

- **Visão geral:** quantidade de materiais, valor atual do estoque, movimentações efetivadas, funcionários ativos, itens em inspeção e operações recentes.
- **Materiais:** cadastro, edição, busca por nome, paginação, alteração de situação, exclusão permitida e acesso ao histórico.
- **Funcionários:** cadastro, edição, paginação, ativação, inativação, exclusão permitida e acesso ao histórico.
- **Movimentações:** cinco tipos de operação, seleção de responsável, estimativa de valores e saldo, filtros por material ou funcionário e cancelamento com confirmação.
- **Alertas:** materiais abaixo do mínimo, gravidade, quantidade necessária para reposição e atalho para registrar uma entrada.

Os formulários exibem mensagens retornadas pela API e preservam os dados quando ocorre um erro. As operações de exclusão e cancelamento pedem confirmação. A interface se adapta a celulares e permite navegação por teclado.

As listagens da interface exibem dez registros por página. Use **Anterior** e **Próxima** para navegar. O botão **Atualizar dados**, no cabeçalho, recarrega também cadastros e históricos alterados por outro cliente da API.

## Alertas automáticos

O servidor consulta o saldo real dos materiais a cada chamada de `/api/alertas/estoque`. Um material não inativo gera alerta quando `quantidadeEstoque < estoqueMinimo`: saldo zero é classificado como `CRITICO`; os demais casos, como `ATENCAO`. Materiais em inspeção também podem precisar de reposição. Materiais inativos ficam fora dos alertas.

A interface verifica os alertas a cada 15 segundos e depois de alterações realizadas por ela. O contador do menu, o sino e o painel refletem os resultados. Uma condição nova ou uma mudança de saldo/mínimo gera um aviso; consultas repetidas sem alterações não repetem a notificação. Ao repor o saldo até o mínimo, o alerta é removido automaticamente. Cancelamentos e alterações do estoque mínimo também são considerados.

Na página de alertas, **Ativar notificações** solicita permissão para avisos do navegador. A permissão é opcional: os alertas dentro da aplicação continuam funcionando sem ela. Esses avisos dependem da aplicação aberta no navegador; não há envio de e-mail ou monitoramento com o navegador fechado. Navegadores podem reduzir a frequência dos temporizadores em segundo plano.

### Experimentar os alertas com o perfil demo

1. Inicie a aplicação com `--spring.profiles.active=demo` e abra **Alertas**.
2. Confira o material **Parafuso sextavado M8**: saldo de 200 unidades e mínimo de 250.
3. Clique em **Registrar entrada**, selecione **Bruno Souza**, informe 50 unidades e confirme. O saldo chega a 250 e o alerta desaparece.
4. Em **Movimentações**, registre uma **Saída** de uma unidade do mesmo material. O saldo fica em 249 e o alerta volta a aparecer.
5. Para receber avisos do navegador em novas alterações, clique em **Ativar notificações** na página de alertas e permita as notificações. A aplicação deve permanecer aberta.

## Modelo e arquitetura

```mermaid
erDiagram
    MATERIAL ||--o{ MOVIMENTACAO : possui
    FUNCIONARIO ||--o{ MOVIMENTACAO : registra
```

- **Material:** código único, nome, descrição, categoria, unidade, saldo, estoque mínimo, localização, custo unitário e status.
- **Funcionario:** nome, e-mail único, matrícula única, setor, cargo, data de cadastro automática e situação de ativo.
- **Movimentacao:** referências obrigatórias a material e funcionário, tipo, quantidade, data automática, status, valor total, saldo histórico e data de cancelamento.

As três entidades têm IDs `Long`, relações JPA 1:N / N:1 e enums armazenados com `EnumType.STRING`. Código e matrícula são normalizados em maiúsculas; e-mail, em minúsculas. Quantidades usam `BigDecimal` com até três casas decimais; dinheiro usa duas casas. Para `UNIDADE`, a quantidade e o estoque mínimo devem ser inteiros.

```text
src/main/java/br/com/metalstock/
  controller/   Rotas HTTP e ResponseEntity
  service/      Regras de negócio, cálculos, DTOs e transações
  repository/   JpaRepository, consultas e locks
  entity/       Material, Funcionario e Movimentacao
  dto/          Contratos de entrada, saída e erros
  exception/    Exceções e tratamento global
  enums/        Categorias, unidades, tipos e status
  config/       Relógio UTC, OpenAPI e perfil demo
```

Controllers delegam aos services. Requisições e respostas usam somente DTOs, com `@Valid`, `@NotBlank`, `@Email` e demais restrições. O `TratadorGlobalErros` usa `@RestControllerAdvice`. `findByNomeContainingIgnoreCase` implementa a busca textual exigida.

Tecnologias: Java 21, Spring Boot 4.1.2, Spring Web MVC, Spring Data JPA/Hibernate, Validation, H2, DevTools, springdoc 3.2.0, Maven Wrapper, JUnit, HTML, CSS e JavaScript. Não há autenticação; o funcionário responsável é selecionado na interface e declarado por ID na requisição.

## Quatro regras de negócio

As quatro regras são executadas exclusivamente no `MovimentacaoService`.

| Regra | Comportamento e exemplo |
|---|---|
| **RN1 — Disponibilidade** | Nenhuma saída, ajuste ou estorno pode deixar saldo negativo. Saldo 10, saída 11: retorna 409 e mantém saldo 10. |
| **RN2 — Limite financeiro** | Uma `SAIDA` comum pode ter valor total de até R$ 5.000,00. Valor calculado acima do limite: 409. O limite vem de `metalstock.limite-valor-saida`. |
| **RN3 — Cálculos automáticos** | O backend gera data UTC, valor total (`quantidade × custo`, arredondamento `HALF_UP`) e saldo após movimentação. Esses campos não são aceitos no JSON. |
| **RN4 — Bloqueio por situação** | Material em inspeção não permite saídas; material inativo não admite novas movimentações. Inspeção permite entradas, devoluções e ajustes de entrada, sem mudar automaticamente o status. |

O limite financeiro é por saída, não acumulado por funcionário. Ajustes de saída não usam esse limite porque representam correções de inventário; continuam sujeitos a saldo, situação e funcionário ativo.

Regras complementares:

- Funcionário inativo não registra novas movimentações.
- Material novo começa disponível e com saldo zero. POST/PUT de material não recebem saldo; alterações de situação usam PATCH.
- Custo zero é permitido, com aviso em `MaterialRespostaDto.avisos`. Custo negativo é rejeitado. `estoqueAbaixoMinimo` é calculado como `saldo < mínimo` e não impede saída válida.
- Não é possível excluir material ou funcionário com qualquer histórico, inclusive cancelado, nem mudar a unidade de material com histórico.
- Cancelamento estorna uma única vez; a segunda tentativa retorna 409. Pode ocorrer mesmo com bases inativas ou material em inspeção, desde que não deixe saldo negativo.
- Valor, quantidade, data original e saldo histórico da movimentação são preservados. Alterar o custo atual não recalcula registros antigos. Não há PUT ou DELETE de movimentações; a atualização de status ocorre pelo cancelamento.
- Criação e cancelamento usam `@Transactional` e lock pessimista do material. Saldo e histórico são alterados juntos; falhas não deixam alterações parciais. Resultados fora da precisão do banco são rejeitados com 400.

| Tipo | Efeito no saldo | Efeito ao cancelar |
|---|---:|---:|
| ENTRADA | +quantidade | -quantidade |
| SAIDA | -quantidade | +quantidade |
| DEVOLUCAO | +quantidade | -quantidade |
| AJUSTE_ENTRADA | +quantidade | -quantidade |
| AJUSTE_SAIDA | -quantidade | +quantidade |

Devolução é uma entrada quantitativa; não exige vínculo com uma saída específica. `saldoAposMovimentacao` representa o saldo naquele momento, não o saldo atual.

## Endpoints

Todas as rotas abaixo têm prefixo `/api`. Listagens sem resultado retornam `200` com `[]`. Histórico de uma base inexistente retorna `404`.

### Paginação

As listagens de materiais, funcionários e movimentações, a busca textual, os dois históricos e os alertas são paginados no banco. Use `?pagina=0&tamanho=20`: página começa em zero, tamanho padrão 20 e máximo 100. Parâmetros inválidos retornam 400. As listagens e os históricos são ordenados por ID crescente; os alertas priorizam o menor saldo, com desempate por ID.

O corpo permanece um array de DTOs. Os cabeçalhos `X-Pagina`, `X-Tamanho`, `X-Total-Registros` e `X-Total-Paginas` permitem navegar pelos resultados. Uma página além do fim retorna `[]`, preservando os totais. Exemplo: `/api/materiais?pagina=1&tamanho=10`. Todos os registros podem ser consultados navegando pelas páginas.

| Método | Rota | Operação |
|---|---|---|
| POST | `/materiais` | Cadastrar; 201 + Location |
| GET | `/materiais` | Listar |
| GET | `/materiais/{id}` | Consultar por ID |
| GET | `/materiais/busca?nome=texto` | Buscar trecho do nome |
| PUT | `/materiais/{id}` | Atualizar cadastro |
| PATCH | `/materiais/{id}/status` | Alterar disponibilidade |
| DELETE | `/materiais/{id}` | Excluir sem histórico; 204 |
| GET | `/materiais/{id}/movimentacoes` | Histórico do material |
| POST | `/funcionarios` | Cadastrar; 201 + Location |
| GET | `/funcionarios` | Listar |
| GET | `/funcionarios/{id}` | Consultar por ID |
| PUT | `/funcionarios/{id}` | Atualizar cadastro |
| PATCH | `/funcionarios/{id}/status` | Ativar/inativar |
| DELETE | `/funcionarios/{id}` | Excluir sem histórico; 204 |
| GET | `/funcionarios/{id}/movimentacoes` | Histórico do funcionário |
| POST | `/movimentacoes` | Registrar e efetivar; 201 + Location |
| GET | `/movimentacoes` | Listar, incluindo canceladas |
| GET | `/movimentacoes/{id}` | Consultar por ID |
| PATCH | `/movimentacoes/{id}/cancelamento` | Cancelar e estornar; corpo vazio |
| GET | `/painel` | Consultar indicadores gerais |
| GET | `/alertas/estoque` | Consultar alertas paginados de reposição |

Demais sucessos retornam 200. Erros: **400** dados/JSON inválidos, **404** recurso inexistente, **409** duplicidade, regra de negócio, exclusão com histórico ou conflito de escrita. Erros de método e conteúdo mantêm 405/415. Não há exposição de stack trace ou SQL.

## Exemplos de requisição

Use os IDs retornados pelos cadastros. Os exemplos abaixo podem ser enviados pelo Swagger, Postman ou Insomnia.

`POST /api/materiais`

```json
{"codigo":"CH-001","nome":"Chapa de aco carbono","descricao":"Espessura 3 mm","categoria":"MATERIA_PRIMA","unidadeMedida":"QUILOGRAMA","estoqueMinimo":100,"localizacao":"Galpao A","custoUnitario":12.50}
```

`POST /api/funcionarios`

```json
{"nome":"Ana Silva","email":"ana@exemplo.com","matricula":"FUN-001","setor":"Producao","cargo":"Operadora"}
```

`POST /api/movimentacoes` — entrada inicial; depois envie `SAIDA` com quantidade 20.

```json
{"materialId":1,"funcionarioId":1,"tipo":"ENTRADA","quantidade":250}
```

Resposta da entrada, com data ilustrativa:

```json
{"id":1,"materialId":1,"funcionarioId":1,"tipo":"ENTRADA","quantidade":250,"dataMovimentacao":"2026-12-01T13:00:00Z","status":"EFETIVADA","valorTotal":3125.00,"saldoAposMovimentacao":250.000,"dataCancelamento":null}
```

`PATCH /api/materiais/1/status`: `{"status":"EM_INSPECAO"}`.
`PATCH /api/funcionarios/1/status`: `{"ativo":false}`.
`PATCH /api/movimentacoes/2/cancelamento`: sem corpo.

Exemplo de erro de negócio:

```json
{"timestamp":"2026-12-01T13:00:00Z","status":409,"erro":"Conflito","mensagem":"Estoque insuficiente para realizar a operação.","caminho":"/api/movimentacoes"}
```

Erros de validação também incluem `campos`, uma lista de objetos com `campo` e `mensagem`. Propriedades desconhecidas, datas/saldos enviados na criação, IDs fracionários e enums numéricos são rejeitados.

## Postman e testes

Importe [MetalStock_API.postman_collection.json](postman/MetalStock_API.postman_collection.json), inicie a aplicação e execute a coleção inteira pelo **Collection Runner**, na ordem. A variável `baseUrl` começa em `http://localhost:8080`.

São 53 requisições e 89 verificações automáticas: CRUD das bases, cinco tipos de movimentação, quatro regras, históricos, cancelamentos, paginação, indicadores, alertas e erros. Cada execução cria códigos/e-mails próprios; o histórico gerado é preservado. Funciona com banco vazio ou com perfil demo. Os cenários financeiros pressupõem o limite padrão de R$ 5.000.

Opcionalmente, com Node.js/npm, execute a mesma coleção pelo Newman:

```powershell
npx --yes newman@6.2.1 run postman/MetalStock_API.postman_collection.json
```

Se alterar a porta ou o prefixo, informe a base correspondente:

```powershell
npx --yes newman@6.2.1 run postman/MetalStock_API.postman_collection.json --env-var "baseUrl=http://localhost:9090/metalstock"
```

Testes Java e build:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean package
```

Os testes usam H2 e verificam persistência, DTOs, HTTP, CRUD, RN1–RN4, arredondamento, precisão numérica, preservação de histórico, rollback e concorrência. Funcionam sem aplicação iniciada. O perfil demo tem teste próprio de carregamento sem duplicação.

Em pastas sincronizadas pelo OneDrive, o Maven pode falhar ao limpar `target` por atributos de somente leitura. O script `powershell -ExecutionPolicy Bypass -File scripts/validar.ps1` prepara somente os arquivos gerados e executa `clean package`.

## Verificação

A suíte contém 177 testes de persistência, contratos HTTP, CRUD, regras de negócio, concorrência, paginação, portabilidade, indicadores e alertas. A coleção Postman contém 53 requisições e 89 verificações.
