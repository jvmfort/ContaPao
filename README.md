# Grupo 09 — Conta Pão

## 1. Identificação do Projeto

- **Instituição:** Universidade Federal da Paraíba (UFPB) — Campus IV (Rio Tinto / Mamanguape)
- **Cursos:** Ciência da Computação / Sistemas de Informação
- **Disciplina:** Análise e Projeto de Sistemas (APS) — Semestre 2026.2 (Unidade III)
- **Professor:** Dr. Dorgival Netto
- **Equipe:** Grupo 09
- **Tema:** Conta Pão — Contabilidade para Rede de Padarias (Reposição de Três Padarias)
- **Repositório:** https://github.com/jvmfort/ContaPao (`main`)
- **Ambiente:** Java `[confirmar versão do pom.xml, ex.: JDK 17]` · Apache Maven · SQLite (`sqlite-jdbc`) · JUnit 5 · Swing

### Objetivo
Gerenciar o fluxo completo de reposição de insumos entre a matriz central e três padarias filiais (`Padaria A`, `Padaria B` e `Padaria C`), atendendo ao desafio do Grupo 09: solicitação isolada por unidade, consolidação de demandas, distribuição parametrizável em cenários de escassez com arredondamento explícito, bloqueio de atendimento acima do solicitado ou disponível e consistência transacional entre distribuição, saldos e situação das solicitações, sem confirmação duplicada.

---

## 2. Integrantes e Contribuições

| João Vítor Monteiro Fortunato | joao.monteiro@dcx.ufpb.br | [@jvmfort](https://github.com/jvmfort) |

| Hisadora Tavares Barros Mangueira | hisadora.tavares@dcx.ufpb.br | [@hisadora-tbm](https://github.com/hisadora-tbm) |

| Mônica de Lima Sales | monica.lima@dcx.ufpb.br | [@Monica-Lima80](https://github.com/Monica-lima80) |

As contribuições dos integrantes estão registradas no histórico de commits do repositório, abrangendo análise, arquitetura, implementação, testes automatizados, diagramas, validação e documentação.

---

## 3. Origem dos Requisitos e Adaptações

- **Documentação anterior:** `https://www.notion.so/Projeto-de-Modelagem-de-Dados-`
- **Revisões e adaptações realizadas para a Unidade III:**
  - Formalização do ciclo de reposição em máquina de estados (`ABERTO` → `ENCERRADO` → `DISTRIBUIDO`) com suporte a múltiplos insumos no mesmo ciclo.
  - Inclusão do enum `SituacaoSolicitacao` (`PENDENTE`, `ATENDIDA`, `PARCIAL`, `NAO_ATENDIDA`), persistido na tabela `solicitacao` e atualizado dentro da mesma transação da distribuição.
  - Remoção de qualquer acesso direto da camada `view` ao repositório, centralizando operações e consultas filtradas na `ReposicaoPadariaFacade`.
  - Integração do fornecedor legado (`MoinhoLegadoAdapter`) ao fluxo de reabastecimento central da fachada (`reabastecerViaFornecedor`).

---

## 4. Escopo Implementado

### Perfis de Acesso (autorização verificada na camada de aplicação)
- **Contador Central (`PerfilContadorCentral`):** abre e encerra ciclos, cadastra estoque central, reabastece via fornecedor, consulta todas as unidades, confirma distribuições e restaura os dados de demonstração. Bloqueado para registrar solicitações de filial.
- **Gerente de Filial (`PerfilGerenteFilial`):** registra, atualiza e consulta solicitações, situações e atendimentos **apenas da própria padaria** (`A`, `B` ou `C`). Bloqueado para operações de ciclo, estoque central e distribuição.

### Casos de Uso (todos com persistência real em SQLite)
- **UC01 — Gerenciar Estoque Central:** entrada de insumos no depósito da matriz, consulta de saldo e reabastecimento via fornecedor adaptado.
- **UC02 — Gerenciar Ciclo de Reposição:** abertura (`ABERTO`) e encerramento (`ENCERRADO`) de ciclos com notificação automática aos observadores.
- **UC03 — Registrar Solicitação por Unidade:** envio e atualização de pedidos (`quantidade > 0`) por filial enquanto o ciclo estiver `ABERTO`.
- **UC04 — Consolidar Demandas e Confirmar Distribuição:** aplicação da política de rateio sob escassez, checagem de invariantes, baixa atômica de estoque, gravação dos atendimentos, atualização da situação das solicitações e expedição (cálculo de custo/frete, alerta e guia).

### Regras de Negócio
- **RN01 — Autorização por perfil:** operações administrativas exigem `PerfilContadorCentral`; registro e consulta por filial restringem-se à padaria do `PerfilGerenteFilial` (`ReposicaoPadariaFacade` / `PerfilAcesso`).
- **RN02 — Máquina de estados do ciclo e entrada válida:** solicitações exigem ciclo `ABERTO` e quantidade `> 0`; distribuições exigem ciclo `ENCERRADO`; um ciclo só pode ser encerrado se estiver `ABERTO`.
- **RN03 — Invariantes de atendimento e estoque:** nenhum atendimento pode ser negativo, exceder o pedido da unidade ou fazer a soma atendida ultrapassar o saldo central disponível.
- **RN04 — Políticas de rateio e tratamento de arredondamento:**
  - *Proporcional (`RateioProporcional`):* divisão inteira truncada `(estoque * demanda) / demandaTotal`, alocando o resto unidade a unidade para a maior demanda pendente (desempate determinístico na ordem `Padaria A` → `Padaria B` → `Padaria C`).
  - *Prioridade (`RateioPorPrioridade`):* atendimento sequencial determinístico na ordem `Padaria A` → `Padaria B` → `Padaria C`.
  - *Igualitário (`RateioIgualitario` — extensão):* alocação rodada a rodada (`+1` por unidade com demanda restante) respeitando o teto solicitado.
- **RN05 — Prevenção de distribuição duplicada:** a repetição da confirmação para o mesmo `(ciclo_id, insumo)` é bloqueada tanto no serviço quanto no SQLite; o ciclo só transita para `DISTRIBUIDO` quando todos os insumos solicitados no ciclo foram distribuídos.
- **RN06 — Consistência e atomicidade transacional:** baixa do saldo central, inserção dos atendimentos em `distribuicao`, atualização de `solicitacao.situacao` (`ATENDIDA`, `PARCIAL`, `NAO_ATENDIDA`) e transição do ciclo ocorrem em transação única com `rollback` em caso de falha.

---

## 5. Arquitetura e Organização de Pacotes

Arquitetura em camadas com injeção de dependências por construtor e fachada única (`View` → `Facade` → `Service` / `Domain` → `Repository`). O `Main` / `MainGui` apenas inicializa e conecta os componentes, sem regras de negócio. Erros esperados lançam exceções com mensagens claras e não há blocos `catch` vazios.

| Camada | Pacotes | Responsabilidade |
| :--- | :--- | :--- |
| **Apresentação / Bootstrap** | `view`, `app` | Telas Swing (`TelaLogin`, `JanelaPrincipal`, `VisaoGerente`, `TemaContaPao`) e inicialização (`Main`, `MainGui`, `InicializadorDemonstracao`). Sem acesso direto ao repositório. |
| **Aplicação / Serviço** | `fachada`, `servico`, `acesso` | Coordenação de casos de uso e autorização (`ReposicaoPadariaFacade`, `PerfilAcesso`), validação de distribuição (`ConfirmacaoDistribuicaoService`), estoque (`EstoqueMatrizService`), financeiro e guias. |
| **Domínio / Políticas** | `rateio`, `catalogo`, `frete`, `expedicao`, `integracao` | Estados (`StatusCiclo`, `SituacaoSolicitacao`), estratégias de rateio, composição de kits, cálculo de frete, eventos de expedição e adaptadores externos. |
| **Persistência** | `persistencia` | Contrato `RepositorioReposicao` e implementação transacional `RepositorioReposicaoSQLite`. |

```text
src/contapao/
├── acesso/        # PerfilAcesso, PerfilContadorCentral, PerfilGerenteFilial
├── app/           # Main, MainGui, InicializadorDemonstracao
├── catalogo/      # ItemReposicao, Insumo, KitReposicao (Composite)
├── expedicao/     # StatusCiclo, SituacaoSolicitacao, CentralExpedicaoMatriz, ObservadorExpedicao, Notificadores
├── fachada/       # ReposicaoPadariaFacade (Facade)
├── frete/         # FreteFactory, fábricas concretas, CalculoFrete e PedidoReposicao (Factory Method)
├── integracao/    # FornecedorInsumo, MoinhoLegadoAdapter, ApiMoinhoLegado (Adapter) e AlertaSonoro* (Null Object)
├── persistencia/  # RepositorioReposicao, RepositorioReposicaoSQLite
├── rateio/        # PoliticaRateio, RateioProporcional, RateioPorPrioridade, RateioIgualitario (Strategy)
├── servico/       # ConfirmacaoDistribuicaoService, EstoqueMatrizService, FinanceiroInternoService, GuiaRemessa*
└── view/          # TelaLogin, JanelaPrincipal, VisaoGerente, TemaContaPao
```

---

## 6. Persistência, Integridade e Cenários de Demonstração

- **Tecnologia:** SQLite (`~/.contapao/padaria.db` para a GUI e `~/.contapao/console_demo.db` para a demonstração em console). Os dados permanecem gravados após encerrar e reiniciar o programa.
- **Integridade no banco:** chaves primárias compostas em `solicitacao` e `distribuicao`, restrições `CHECK(saldo >= 0)` e `CHECK(qtd_solicitada > 0)`, migração automática condicional de schema (`PRAGMA table_info(solicitacao)`) e transação explícita (`setAutoCommit(false)` / `commit()` / `rollback()`) em `registrarDistribuicaoAtomica`.
- **Credenciais fictícias (senha `123`):** `ana` (Contador Central), `carlos` (Padaria A), `beatriz` (Padaria B) e `diego` (Padaria C). Não depende de contas externas nem serviços pagos.
- **Como voltar à situação inicial:** logar como `ana` na interface gráfica e clicar em **Resetar demo** (recria os 8 insumos padrão com `Farinha de Trigo 50kg = 100` e o Ciclo 1 no estado `ABERTO`). Nos testes, cada execução usa um banco temporário isolado (`@TempDir`).

### Cenários Reproduzíveis para Apresentação
1. **Fluxo principal:** `carlos`, `beatriz` e `diego` solicitam `Farinha de Trigo 50kg` (70, 40 e 40) no Ciclo 1 (`ABERTO`); `ana` encerra o ciclo e confirma a distribuição *Proporcional* → atendimentos `{Padaria A=48, Padaria B=26, Padaria C=26}`, saldo central `0`, situações atualizadas para `PARCIAL` e ciclo `DISTRIBUIDO`.
2. **Violação de regra:** `carlos` tenta solicitar após o ciclo encerrado (`RN02`) ou tenta confirmar distribuição (`RN01`), recebendo bloqueio sem alterar o banco.
3. **Repetição de comando:** `ana` tenta confirmar novamente a distribuição do mesmo `(ciclo, insumo)` já distribuído → bloqueado sem descontar estoque nem duplicar registros (`RN05`).
4. **Recuperação após reinício:** fechar completamente o sistema, executar `MainGui` novamente e verificar saldo, estado do ciclo, atendimentos e situação das solicitações preservados no SQLite.

---

## 7. Padrões de Projeto e Extensão Demonstrável

Foram aplicados **8 padrões GoF** abrangendo as três categorias (Criação, Estrutura e Comportamento), acima do mínimo de 4 padrões em 2 categorias.

| Padrão (Categoria) | Problema Concreto | Alternativa Considerada | Participantes e Localização | Benefício Observado | Teste Associado |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Strategy** *(Comportamental)* | Variar o critério de rateio sob escassez em tempo de execução. | `if/else` ou `switch` dentro de `ConfirmacaoDistribuicaoService`. | `PoliticaRateio`, `RateioProporcional`, `RateioPorPrioridade`, `RateioIgualitario` (`src/contapao/rateio/`) | Novas políticas entram sem alterar serviço, fachada ou banco (OCP). | `PoliticasRateioTest`, `ConfirmacaoDistribuicaoServiceTest` |
| **Observer** *(Comportamental)* | Atualizar painel central, notificadores de filial e interface Swing quando um ciclo encerra ou é distribuído. | Acoplar `ReposicaoPadariaFacade` diretamente às telas e notificadores. | `ObservadorExpedicao`, `CentralExpedicaoMatriz`, `NotificadorPainelCentral`, `NotificadorGerenteFilial`, `JanelaPrincipal` (`src/contapao/expedicao/`, `view/`) | Desacopla publicação de eventos dos consumidores; falha em um observador é registrada sem derrubar os demais. | `ExpedicaoTest`, `ReposicaoPadariaFacadeTest` |
| **Null Object** *(Comportamental)* | Permitir expedição com ou sem alerta sonoro (ex.: testes silenciosos ou ambiente sem áudio). | Checagens `if (alertaSonoro != null)` espalhadas pela fachada. | `AlertaSonoro`, `AlertaSireneReal`, `AlertaSonoroNulo` (`src/contapao/integracao/`) | Elimina verificações de nulo e reduz risco de `NullPointerException`. | `IntegracaoTest`, `ReposicaoPadariaFacadeTest` |
| **Factory Method** *(Criacional)* | Criar diferentes cálculos de frete (`FrotaPropria`, `FreteRefrigerado`, `RetiradaMatriz`) sem acoplar o cliente às classes concretas. | Método estático com `switch` por enum ou `String`. | `FreteFactory` (`criarFrete()`), `FrotaPropriaFactory`, `FreteRefrigeradoFactory`, `RetiradaMatrizFactory`, `CalculoFrete` (`src/contapao/frete/`) | Delegação por método sobrescrevível permite criar novas modalidades (inclusive mocks em teste) sem editar o cliente. | `FreteTest`, `ReposicaoPadariaFacadeTest` |
| **Singleton** *(Criacional)* | Compartilhar um único barramento de eventos de expedição entre fachada, notificadores e janelas. | Instanciar e repassar o barramento manualmente em todos os construtores. | `CentralExpedicaoMatriz` com *Initialization-on-demand holder* (`src/contapao/expedicao/`) | Garante estado único de assinantes com carregamento preguiçoso *thread-safe*. | `ExpedicaoTest`, `ReposicaoPadariaFacadeTest` |
| **Facade** *(Estrutural)* | Evitar que a `view` coordene diretamente autorização, repositório, rateio, estoque, financeiro, alertas e guias. | Controladores/telas chamando múltiplos serviços e o `RepositorioReposicao`. | `ReposicaoPadariaFacade` (`src/contapao/fachada/`) | Fronteira única da aplicação; garante desacoplamento total entre GUI e persistência. | `ReposicaoPadariaFacadeTest`, `VisaoGerenteTest` |
| **Composite** *(Estrutural)* | Calcular custo de expedição uniformemente para um insumo isolado ou kits compostos (inclusive sub-kits). | Tratar insumos e listas de kits em métodos separados. | `ItemReposicao`, `Insumo`, `KitReposicao` (`src/contapao/catalogo/`) | Cálculo recursivo transparente com proteção contra ciclos diretos e indiretos. | `KitReposicaoTest`, `ReposicaoPadariaFacadeTest` |
| **Adapter** *(Estrutural)* | Integrar a API legada de fornecedor de farinha (`double`, resposta textual) ao contrato booleano/inteiro da aplicação. | Reescrever a classe legada ou espalhar conversões na fachada. | `FornecedorInsumo`, `MoinhoLegadoAdapter`, `ApiMoinhoLegado` (`src/contapao/integracao/`) | Isola a tradução de tipos e protocolo externo ao reabastecer via `reabastecerViaFornecedor`. | `IntegracaoTest`, `ReposicaoPadariaFacadeTest` |

- **Justificativa do Singleton e impacto em testes:** `CentralExpedicaoMatriz` concentra os assinantes de eventos de expedição em memória para que qualquer tela ou notificador receba os eventos publicados pela fachada. Como o estado global pode vazar entre testes automatizados, a classe expõe `limparObservadores()` (chamado em `@BeforeEach`/`@AfterEach` nos testes) e `remover(...)` (chamado no fechamento de `JanelaPrincipal`).
- **Evidência do Factory Method:** `FreteFactory` é uma classe abstrata com operação sobrescrevível `public abstract CalculoFrete criarFrete()`. Cada subclasse concreta fabrica seu produto sem condicionais estáticas; os testes inclusive estendem `FreteFactory` anonimamente para injetar cenários extremos (como frete negativo) sem tocar no código de produção.

### Extensão Demonstrável (Strategy — `RateioIgualitario`)
- **Funcionalidade adicionada:** política `RateioIgualitario` para repartição equitativa rodada a rodada respeitando o pedido de cada filial.
- **Código acrescentado:** `src/contapao/rateio/RateioIgualitario.java` e cenários específicos em `PoliticasRateioTest` e `ConfirmacaoDistribuicaoServiceTest`.
- **Código alterado:** apenas a exposição da opção `"Igualitário"` no `JComboBox` (`cbPolitica` / método `politica()`) em `JanelaPrincipal.java`.
- **Código reutilizado sem modificação:** `ConfirmacaoDistribuicaoService`, `ReposicaoPadariaFacade`, `RepositorioReposicaoSQLite`, `StatusCiclo`, `SituacaoSolicitacao` e todas as validações de invariantes e transação.

---

## 8. Registros de Decisão Arquitetural (ADRs)

### ADR-01 — Arquitetura em Camadas com Fachada Única
- **Contexto:** Na primeira versão da interface Swing, `TelaLogin`, `JanelaPrincipal` e `VisaoGerente` recebiam `RepositorioReposicao` diretamente, violando o isolamento entre apresentação e persistência e duplicando regras de filtragem por filial.
- **Opções avaliadas:** (a) Manter repositório na view com acesso somente leitura; (b) Criar controladores separados para cada tela; (c) Centralizar todo acesso da interface na `ReposicaoPadariaFacade`.
- **Decisão:** Adotar a opção (c), removendo todas as referências a `contapao.persistencia` na camada `view` e exigindo `PerfilAcesso` nas consultas e comandos da fachada.
- **Consequências:** Zero acoplamento da GUI ao SQLite e autorização uniforme (RN01), ao custo de ampliar a interface pública da fachada.
- **Evidência:** `src/contapao/fachada/ReposicaoPadariaFacade.java`, `src/contapao/view/JanelaPrincipal.java`, `src/contapao/view/VisaoGerente.java` e `test/contapao/view/VisaoGerenteTest.java`.

### ADR-02 — Persistência em SQLite com Transação Explícita e Migração Condicional
- **Contexto:** O desafio exige persistência real entre reinícios, garantia de tudo ou nada em operações multi-tabela e prevenção de confirmação duplicada.
- **Opções avaliadas:** (a) Arquivos CSV/JSON com escrita temporária; (b) Banco cliente-servidor (PostgreSQL/MySQL); (c) SQLite embarcado via JDBC com controle transacional manual.
- **Decisão:** Adotar SQLite embarcado com transações explícitas (`setAutoCommit(false)` / `commit` / `rollback`) e checagem de schema (`PRAGMA table_info(solicitacao)`) para adicionar a coluna `situacao` em bancos pré-existentes.
- **Consequências:** Execução imediata em qualquer máquina sem instalar servidor de banco e rollback real em caso de falha parcial; limitações de concorrência pesada ficam fora do escopo acadêmico.
- **Evidência:** `src/contapao/persistencia/RepositorioReposicaoSQLite.java` (`inicializarBanco`, `garantirColunaSituacao`, `registrarDistribuicaoAtomica`) e `test/contapao/persistencia/RepositorioReposicaoSQLiteTest.java`.

### ADR-03 — Seleção de Padrões GoF no Domínio de Reposição
- **Contexto:** O domínio exige políticas intercambiáveis de rateio, múltiplas modalidades de frete, cálculo de kits compostos, notificações desacopladas, adaptação de fornecedor legado e alertas opcionais.
- **Opções avaliadas:** (a) Implementar condicionais diretas nos serviços; (b) Aplicar padrões GoF dedicados a cada ponto de variação.
- **Decisão:** Aplicar Strategy (rateio), Factory Method (frete), Composite (catálogo), Observer + Singleton (expedição), Facade (aplicação), Adapter (fornecedor legado) e Null Object (alerta sonoro).
- **Consequências:** Maior número de classes pequenas e coesas, facilitando extensões isoladas (como `RateioIgualitario`) e testes unitários por responsabilidade; requer atenção ao ciclo de vida do Singleton nos testes.
- **Evidência:** pacotes `rateio`, `frete`, `catalogo`, `expedicao`, `fachada` e `integracao`, validados por suas respectivas classes de teste.

### ADR-04 — Integridade em Duas Camadas e Testes Isolados com `@TempDir`
- **Contexto:** Uma política de rateio incorreta ou uma repetição de comando não pode gerar saldo negativo, atendimento acima do pedido ou atualização parcial.
- **Opções avaliadas:** (a) Validar apenas na interface ou no serviço em memória; (b) Dupla barreira: validação de invariantes no serviço (`ConfirmacaoDistribuicaoService`) e revalidação transacional no SQLite (`RepositorioReposicaoSQLite`), testada com bancos descartáveis por caso de teste.
- **Decisão:** Adotar dupla barreira (incluindo pré-validação via `simular(...)` antes de gravar/expedir) e suíte JUnit 5 com `@TempDir`.
- **Consequências:** Testes 100% determinísticos e independentes de estado residual em disco; garantia de consistência mesmo sob falhas induzidas no meio da transação.
- **Evidência:** `src/contapao/servico/ConfirmacaoDistribuicaoService.java`, `test/contapao/servico/ConfirmacaoDistribuicaoServiceTest.java` e `test/contapao/persistencia/RepositorioReposicaoSQLiteTest.java`.

---

## 9. Diagrama de Classes UML

### Visão 1 — Camadas Principais, Persistência, Perfis, Facade, Strategy, Singleton e Observer

```mermaid
classDiagram
    direction TB

    namespace View {
        class TelaLogin {
            -fachada: ReposicaoPadariaFacade
            -autenticar() void
        }
        class JanelaPrincipal {
            -fachada: ReposicaoPadariaFacade
            -perfilLogado: PerfilAcesso
            -isContador: boolean
            +aoEncerrarCiclo(cicloId: int) void
            +aoDistribuirCiclo(cicloId: int, insumo: String, atendimentos: Map~String, Integer~) void
            -enviarSolicitacao() void
            -confirmar() void
            -atualizar() void
        }
        class VisaoGerente {
            +consultar(fachada: ReposicaoPadariaFacade, perfil: PerfilAcesso, cicloId: int, insumo: String)$ Resultado
        }
    }

    namespace Acesso {
        class PerfilAcesso {
            <<interface>>
            +getNome() String
            +podeRegistrarSolicitacao(codigo: String) boolean
            +podeConsultarPadaria(codigo: String) boolean
            +podeGerenciarCiclo() boolean
            +podeConfirmarDistribuicao() boolean
            +exigirRegistroSolicitacao(codigo: String) void
            +exigirGerenciarCiclo() void
            +exigirConfirmarDistribuicao() void
        }
        class PerfilContadorCentral {
            -nome: String
        }
        class PerfilGerenteFilial {
            -nome: String
            -codigoPadaria: String
            +getCodigoPadaria() String
        }
    }

    namespace Fachada {
        class ReposicaoPadariaFacade {
            <<Facade>>
            -repositorio: RepositorioReposicao
            -distribuicaoService: ConfirmacaoDistribuicaoService
            -estoqueService: EstoqueMatrizService
            -financeiroService: FinanceiroInternoService
            -guiaService: GuiaRemessaService
            -central: CentralExpedicaoMatriz
            -fornecedorInsumo: FornecedorInsumo
            -alertaSonoro: AlertaSonoro
            +abrirCiclo(perfil: PerfilAcesso, cicloId: int) void
            +encerrarCiclo(perfil: PerfilAcesso, cicloId: int) void
            +cadastrarEstoque(perfil: PerfilAcesso, insumo: String, qtd: int) void
            +reabastecerViaFornecedor(perfil: PerfilAcesso, insumo: String, qtd: int) boolean
            +registrarSolicitacao(perfil: PerfilAcesso, cicloId: int, codigoPadaria: String, insumo: String, qtd: int) void
            +confirmarDistribuicao(perfil: PerfilAcesso, cicloId: int, insumo: String, demandas: Map~String, Integer~) Map~String, Integer~
            +confirmarDistribuicaoEExpedir(perfil: PerfilAcesso, cicloId: int, insumo: String, item: ItemReposicao, frete: FreteFactory, demandas: Map~String, Integer~) Map~String, Integer~
            +consultarSolicitacoes(perfil: PerfilAcesso, cicloId: int, insumo: String) Map~String, Integer~
            +consultarSituacoesSolicitacoes(perfil: PerfilAcesso, cicloId: int, insumo: String) Map~String, SituacaoSolicitacao~
            +consultarAtendimentos(perfil: PerfilAcesso, cicloId: int, insumo: String) Map~String, Integer~
            +trocarPolitica(novaPolitica: PoliticaRateio) void
            +resetarDadosInterface(perfil: PerfilAcesso) void
        }
    }

    namespace Servicos {
        class ConfirmacaoDistribuicaoService {
            -repositorio: RepositorioReposicao
            -politicaRateio: PoliticaRateio
            +trocarPolitica(novaPolitica: PoliticaRateio) void
            +simular(cicloId: int, insumo: String, demandas: Map~String, Integer~) Map~String, Integer~
            +confirmar(cicloId: int, insumo: String, demandas: Map~String, Integer~) Map~String, Integer~
        }
        class EstoqueMatrizService {
            -repositorio: RepositorioReposicao
            +consultarSaldo(insumo: String) int
            +cadastrarEstoque(insumo: String, qtd: int) void
            +validarDisponibilidade(insumo: String, solicitada: int, atendida: int) boolean
            +baixarEstoque(insumo: String, qtd: int) boolean
        }
        class FinanceiroInternoService {
            -debitosPorFilial: Map~String, Double~
            +debitarContaFilial(filial: String, valor: double) boolean
            +totalDebitado(filial: String) double
        }
        class GuiaRemessaService {
            -guiasEmitidas: List~GuiaRemessa~
            +gerarGuia(filial: String, descricao: String, valor: double) GuiaRemessa
            +getGuiasEmitidas() List~GuiaRemessa~
        }
        class GuiaRemessa {
            <<record>>
            +filial: String
            +descricao: String
            +valorTotal: double
            +formatar() String
        }
    }

    namespace Rateio_Strategy {
        class PoliticaRateio {
            <<interface - Strategy>>
            +calcularDistribuicao(estoque: int, demandas: Map~String, Integer~) Map~String, Integer~
        }
        class RateioProporcional {
            +calcularDistribuicao(estoque: int, demandas: Map~String, Integer~) Map~String, Integer~
        }
        class RateioPorPrioridade {
            +calcularDistribuicao(estoque: int, demandas: Map~String, Integer~) Map~String, Integer~
        }
        class RateioIgualitario {
            +calcularDistribuicao(estoque: int, demandas: Map~String, Integer~) Map~String, Integer~
        }
    }

    namespace Expedicao_Singleton_Observer {
        class StatusCiclo {
            <<enumeration>>
            ABERTO
            ENCERRADO
            DISTRIBUIDO
            +podeDistribuir() boolean
        }
        class SituacaoSolicitacao {
            <<enumeration>>
            PENDENTE
            ATENDIDA
            PARCIAL
            NAO_ATENDIDA
        }
        class CentralExpedicaoMatriz {
            <<Singleton - Subject>>
            -observadores: List~ObservadorExpedicao~
            -CentralExpedicaoMatriz()
            +getInstance()$ CentralExpedicaoMatriz
            +registrar(o: ObservadorExpedicao) void
            +remover(o: ObservadorExpedicao) void
            +notificarEncerramento(cicloId: int) void
            +notificarDistribuicao(cicloId: int, insumo: String, atendimentos: Map~String, Integer~) void
        }
        class ObservadorExpedicao {
            <<interface - Observer>>
            +aoEncerrarCiclo(cicloId: int) void
            +aoDistribuirCiclo(cicloId: int, insumo: String, atendimentos: Map~String, Integer~) void
        }
        class NotificadorPainelCentral {
            -historico: List~String~
            +getHistorico() List~String~
        }
        class NotificadorGerenteFilial {
            -nomeGerente: String
            -codigoPadaria: String
            -mensagens: List~String~
            +getMensagens() List~String~
        }
    }

    namespace Persistencia {
        class RepositorioReposicao {
            <<interface - Repository>>
            +inicializarBanco() void
            +resetarDadosDemonstracao() void
            +resetarDadosInterface() void
            +consultarSaldoCentral(insumo: String) int
            +listarInsumos() List~String~
            +cadastrarEstoque(insumo: String, qtd: int) void
            +baixarSaldoCentral(insumo: String, qtd: int) boolean
            +criarCiclo(cicloId: int) void
            +encerrarCiclo(cicloId: int) void
            +consultarEstadoCiclo(cicloId: int) StatusCiclo
            +registrarSolicitacao(cicloId: int, insumo: String, unidade: String, qtd: int) void
            +consultarSolicitacoes(cicloId: int, insumo: String) Map~String, Integer~
            +consultarSituacoesSolicitacoes(cicloId: int, insumo: String) Map~String, SituacaoSolicitacao~
            +registrarDistribuicaoAtomica(cicloId: int, insumo: String, total: int, atendimentos: Map~String, Integer~) void
            +consultarAtendimentos(cicloId: int, insumo: String) Map~String, Integer~
        }
        class RepositorioReposicaoSQLite {
            -urlConexao: String
            -conectar() Connection
            -garantirColunaSituacao(conn: Connection) void
        }
    }

    TelaLogin "1" --> "1" ReposicaoPadariaFacade : usa
    TelaLogin ..> JanelaPrincipal : abre
    JanelaPrincipal "1" --> "1" ReposicaoPadariaFacade : usa
    JanelaPrincipal "1" --> "1" PerfilAcesso : sessão
    JanelaPrincipal ..> VisaoGerente : consulta visão filial
    VisaoGerente ..> ReposicaoPadariaFacade : consulta

    PerfilAcesso <|.. PerfilContadorCentral
    PerfilAcesso <|.. PerfilGerenteFilial
    ReposicaoPadariaFacade ..> PerfilAcesso : valida autorização

    ReposicaoPadariaFacade "1" *-- "1" ConfirmacaoDistribuicaoService
    ReposicaoPadariaFacade "1" *-- "1" EstoqueMatrizService
    ReposicaoPadariaFacade "1" o-- "1" FinanceiroInternoService
    ReposicaoPadariaFacade "1" o-- "1" GuiaRemessaService
    ReposicaoPadariaFacade "1" --> "1" RepositorioReposicao
    ReposicaoPadariaFacade "1" --> "1" CentralExpedicaoMatriz : notifica
    GuiaRemessaService "1" o-- "0..*" GuiaRemessa : emite

    ConfirmacaoDistribuicaoService "1" --> "1" RepositorioReposicao
    ConfirmacaoDistribuicaoService "1" --> "1" PoliticaRateio : delega rateio
    EstoqueMatrizService "1" --> "1" RepositorioReposicao

    PoliticaRateio <|.. RateioProporcional
    PoliticaRateio <|.. RateioPorPrioridade
    PoliticaRateio <|.. RateioIgualitario

    CentralExpedicaoMatriz "1" o-- "0..*" ObservadorExpedicao : notifica
    ObservadorExpedicao <|.. NotificadorPainelCentral
    ObservadorExpedicao <|.. NotificadorGerenteFilial
    ObservadorExpedicao <|.. JanelaPrincipal

    RepositorioReposicao <|.. RepositorioReposicaoSQLite
    RepositorioReposicao ..> StatusCiclo : gerencia
    RepositorioReposicao ..> SituacaoSolicitacao : persiste
```

### Visão 2 — Catálogo (Composite), Frete (Factory Method) e Integração (Adapter / Null Object)

```mermaid
classDiagram
    direction LR

    class ReposicaoPadariaFacade {
        <<Facade>>
        -fornecedorInsumo: FornecedorInsumo
        -alertaSonoro: AlertaSonoro
        +reabastecerViaFornecedor(perfil: PerfilAcesso, insumo: String, qtd: int) boolean
        +confirmarDistribuicaoEExpedir(perfil: PerfilAcesso, cicloId: int, insumo: String, item: ItemReposicao, frete: FreteFactory, demandas: Map~String, Integer~) Map~String, Integer~
    }

    namespace Catalogo_Composite {
        class ItemReposicao {
            <<interface - Component>>
            +calcularCusto() double
        }
        class Insumo {
            <<Leaf>>
            -nome: String
            -custo: double
            +getNome() String
            +calcularCusto() double
        }
        class KitReposicao {
            <<Composite>>
            -nome: String
            -itens: List~ItemReposicao~
            +adicionar(item: ItemReposicao) void
            +remover(item: ItemReposicao) void
            +getItens() List~ItemReposicao~
            +calcularCusto() double
        }
    }

    namespace Frete_FactoryMethod {
        class FreteFactory {
            <<abstract - Creator>>
            +criarFrete()* CalculoFrete
        }
        class FrotaPropriaFactory {
            +criarFrete() CalculoFrete
        }
        class FreteRefrigeradoFactory {
            +criarFrete() CalculoFrete
        }
        class RetiradaMatrizFactory {
            +criarFrete() CalculoFrete
        }
        class CalculoFrete {
            <<interface - Product>>
            +calcular() double
        }
        class FrotaPropria {
            +calcular() double
        }
        class FreteRefrigerado {
            +calcular() double
        }
        class RetiradaMatriz {
            +calcular() double
        }
        class PedidoReposicao {
            -valorBase: double
            -calculoFrete: CalculoFrete
            +setCalculoFrete(calculoFrete: CalculoFrete) void
            +calcularTotal() double
        }
    }

    namespace Integracao_Adapter_NullObject {
        class FornecedorInsumo {
            <<interface - Target>>
            +solicitarInsumo(insumo: String, quantidade: int) boolean
        }
        class MoinhoLegadoAdapter {
            <<Adapter>>
            -apiMoinhoLegado: ApiMoinhoLegado
            +solicitarInsumo(insumo: String, quantidade: int) boolean
        }
        class ApiMoinhoLegado {
            <<Adaptee>>
            +enviarPedidoFarinha(tipoFarinha: String, quantidadeSacos: double) String
        }
        class AlertaSonoro {
            <<interface - NullObject>>
            +emitirAlerta(mensagem: String) void
        }
        class AlertaSireneReal {
            +emitirAlerta(mensagem: String) void
        }
        class AlertaSonoroNulo {
            <<Null Object>>
            +emitirAlerta(mensagem: String) void
        }
    }

    ItemReposicao <|.. Insumo
    ItemReposicao <|.. KitReposicao
    KitReposicao "1" o-- "0..*" ItemReposicao : compõe

    FreteFactory <|-- FrotaPropriaFactory
    FreteFactory <|-- FreteRefrigeradoFactory
    FreteFactory <|-- RetiradaMatrizFactory
    CalculoFrete <|.. FrotaPropria
    CalculoFrete <|.. FreteRefrigerado
    CalculoFrete <|.. RetiradaMatriz
    FrotaPropriaFactory ..> FrotaPropria : cria
    FreteRefrigeradoFactory ..> FreteRefrigerado : cria
    RetiradaMatrizFactory ..> RetiradaMatriz : cria
    PedidoReposicao "1" --> "1" CalculoFrete : calcula

    FornecedorInsumo <|.. MoinhoLegadoAdapter
    MoinhoLegadoAdapter "1" --> "1" ApiMoinhoLegado : adapta

    AlertaSonoro <|.. AlertaSireneReal
    AlertaSonoro <|.. AlertaSonoroNulo

    ReposicaoPadariaFacade ..> ItemReposicao : calcula custo
    ReposicaoPadariaFacade ..> FreteFactory : cria frete
    ReposicaoPadariaFacade ..> PedidoReposicao : totaliza pedido
    ReposicaoPadariaFacade "1" --> "1" FornecedorInsumo : reabastece
    ReposicaoPadariaFacade "1" --> "1" AlertaSonoro : alerta expedição
```

---

## 10. Matriz de Rastreabilidade

| Caso de Uso / Regra | Implementação (Classe, Método e Caminho) | Teste Automatizado e Evidência de Demonstração |
| :--- | :--- | :--- |
| **UC01 / RN01**<br>Autorização por perfil (Contador × Gerente) | `PerfilContadorCentral`, `PerfilGerenteFilial` (`src/contapao/acesso/`) e validações em `ReposicaoPadariaFacade` (`src/contapao/fachada/ReposicaoPadariaFacade.java`) | `PerfilAcessoTest`, `ReposicaoPadariaFacadeTest.gerenteBloqueadoEmOperacoesDaMatriz`, `solicitacaoBloqueadaParaOutraPadariaContadorOuNulo`, `VisaoGerenteTest.cicloAbertoFiltraPropriaPadaria` — Demo: Cenário 2 (acesso negado). |
| **UC02 e UC03 / RN02**<br>Ciclo de vida (`ABERTO` → `ENCERRADO` → `DISTRIBUIDO`) e solicitação `> 0` | `StatusCiclo` (`src/contapao/expedicao/StatusCiclo.java`), `RepositorioReposicaoSQLite.encerrarCiclo` / `registrarSolicitacao` (`src/contapao/persistencia/RepositorioReposicaoSQLite.java`), `ConfirmacaoDistribuicaoService.calcularEValidar` (`src/contapao/servico/ConfirmacaoDistribuicaoService.java`) | `ExpedicaoTest.statusCiclo`, `RepositorioReposicaoSQLiteTest.solicitacaoValidacoes`, `cicloCriarEncerrarEConsultar`, `ConfirmacaoDistribuicaoServiceTest` (transição proibida em ciclo `ABERTO`) — Demo: Cenário 2. |
| **UC04 / RN03**<br>Impedir atendimento negativo, maior que o pedido ou acima do saldo central | `ConfirmacaoDistribuicaoService.validarInvariantes` (`src/contapao/servico/ConfirmacaoDistribuicaoService.java`), `EstoqueMatrizService.validarDisponibilidade` (`src/contapao/servico/EstoqueMatrizService.java`) | `ConfirmacaoDistribuicaoServiceTest` (política maliciosa que excede estoque ou pedido; fronteiras de estoque `0` e exatamente igual à demanda), `ServicosTest` — Demo: Cenário 1. |
| **UC04 / RN04**<br>Critérios de rateio sob escassez e arredondamento explícito | `PoliticaRateio`, `RateioProporcional`, `RateioPorPrioridade`, `RateioIgualitario` (`src/contapao/rateio/`) | `PoliticasRateioTest` (proporcional com resíduo, prioridade sequencial, igualitário e fronteiras de estoque zero/exato), `ReposicaoPadariaFacadeTest.contadorDistribuiECadastraEstoque` — Demo: Cenário 1 + troca de política na GUI. |
| **UC04 / RN05**<br>Impedir distribuição duplicada do mesmo `(ciclo, insumo)` e suportar multi-insumo | `ConfirmacaoDistribuicaoService.calcularEValidar` (`src/contapao/servico/ConfirmacaoDistribuicaoService.java`) e `RepositorioReposicaoSQLite.registrarDistribuicaoAtomica` (`src/contapao/persistencia/RepositorioReposicaoSQLite.java`) | `RepositorioReposicaoSQLiteTest.bancoRecusaSegundaDistribuicao`, `multiInsumosNoMesmoCiclo`, `ConfirmacaoDistribuicaoServiceTest` (segunda confirmação bloqueada) — Demo: Cenário 3. |
| **UC04 / RN06**<br>Atomicidade entre estoque, atendimentos, `situacao` das solicitações e estado do ciclo | `RepositorioReposicaoSQLite.registrarDistribuicaoAtomica` (`src/contapao/persistencia/RepositorioReposicaoSQLite.java`) e `ReposicaoPadariaFacade.confirmarDistribuicaoEExpedir` (`src/contapao/fachada/ReposicaoPadariaFacade.java`) | `RepositorioReposicaoSQLiteTest.rollbackQuandoSaldoNaoCobre`, `rollbackQuandoInsertFalha`, `atualizaSituacaoDasSolicitacoesNaTransacao`, `ReposicaoPadariaFacadeTest.distribuiEExpedeDebitoInvalidoMantemBancoIntacto`, `persistenciaReal` — Demo: Cenários 1 e 4. |

---

## 11. Testes Automatizados e Relatório de Validação

### Execução e Cobertura Funcional
- **Requisitos atendidos nos cenários JUnit 5:**
  - Mais de 12 cenários distintos distribuídos entre `PerfilAcessoTest`, `KitReposicaoTest`, `ExpedicaoTest`, `FreteTest`, `IntegracaoTest`, `PoliticasRateioTest`, `ConfirmacaoDistribuicaoServiceTest`, `ServicosTest`, `RepositorioReposicaoSQLiteTest`, `ReposicaoPadariaFacadeTest` e `VisaoGerenteTest`.
  - Cobertura de todas as 6 regras de negócio (caminhos válidos e violações).
  - Valores de fronteira exercitados (ex.: solicitação `0` e `-1`, estoque central `0`, estoque exatamente igual à soma das demandas, `atendido == solicitado` vs. `solicitado + 1`, baixa exata de `100` de `100` seguida de tentativa de baixar `1`).
  - Testes explícitos de autorização negada (`SecurityException`) e transições de estado proibidas (`IllegalStateException`).
  - Falhas esperadas e de infraestrutura tratadas com mensagens claras (banco inacessível, observador defeituoso registrado em log sem interromper os demais, rollback automático em exceção SQL).


1. **Defeito Intencional 1 — Regra de estoque/limite (RN03):**
   - **Arquivo e trecho alterado:** em `src/contapao/servico/ConfirmacaoDistribuicaoService.java` (`validarInvariantes`), inverter `if (total > estoque)` para `if (total < 0)`.
   - **Teste que detectou a falha:** `ConfirmacaoDistribuicaoServiceTest` (teste de invariante de estoque excedido).
   - **Resultado:** o teste falhou porque permitiu distribuir quantidade superior ao estoque disponível sem lançar `IllegalStateException`. Após restaurar `if (total > estoque)`, toda a suíte voltou a passar (`BUILD SUCCESS`).

2. **Defeito Intencional 2 — Prevenção de distribuição duplicada (RN05):**
   - **Arquivo e trecho alterado:** em `src/contapao/persistencia/RepositorioReposicaoSQLite.java` (`registrarDistribuicaoAtomica`), remover a verificação `SELECT 1 FROM distribuicao WHERE ciclo_id = ? AND insumo = ? LIMIT 1;`.
   - **Teste que detectou a falha:** `RepositorioReposicaoSQLiteTest.multiInsumosNoMesmoCiclo` (e `bancoRecusaSegundaDistribuicao`).
   - **Resultado:** a segunda distribuição do mesmo insumo no ciclo ainda aberto para outros insumos passou a violar a regra esperada pelo teste (ou a chave primária sem mensagem de negócio). Após restaurar a guarda, todos os testes voltaram a passar (`BUILD SUCCESS`).

### Revisão Crítica de Solução (Antes × Depois)
- **Problema identificado na versão anterior:**
  1. As classes `TelaLogin`, `JanelaPrincipal` e `VisaoGerente` recebiam e acessavam `RepositorioReposicao` diretamente, quebrando o isolamento entre apresentação e persistência e deixando a filtragem por padaria na camada visual.
  2. A tabela `solicitacao` não armazenava a situação do atendimento (`PENDENTE` / `ATENDIDA` / `PARCIAL` / `NAO_ATENDIDA`), e o ciclo mudava para `DISTRIBUIDO` no primeiro insumo distribuído, impedindo distribuir um segundo insumo no mesmo ciclo.
  3. `CentralExpedicaoMatriz` possuía blocos `catch (RuntimeException ignored) {}` vazios, ocultando falhas de observadores.
- **Melhoria aplicada na versão final:**
  1. Todas as consultas e operações da interface passaram exclusivamente para `ReposicaoPadariaFacade`, com filtragem e autorização centralizadas em `PerfilAcesso` (verificado em `VisaoGerenteTest` e `ReposicaoPadariaFacadeTest`).
  2. Foi criado `SituacaoSolicitacao`, persistido e atualizado na mesma transação atômica de `registrarDistribuicaoAtomica`, e o ciclo só vira `DISTRIBUIDO` quando não há mais insumos solicitados pendentes (verificado em `atualizaSituacaoDasSolicitacoesNaTransacao` e `multiInsumosNoMesmoCiclo`).
  3. Os blocos `catch` vazios foram substituídos por registro de diagnóstico da falha preservando a continuidade dos demais observadores.

---

## 12. Declaração e Registros de Uso de Inteligência Artificial

- **Ferramentas utilizadas:** Gemini, Claude.
- **Atividades apoiadas:** revisão arquitetural frente às orientações da disciplina, identificação de violações de camadas, apoio à refatoração transacional em SQLite, ampliação de casos de teste JUnit e revisão de diagramas/documentação. Todo o código e os testes foram revisados, executados e validados localmente pela equipe.

### Três Interações Relevantes
1. **Desacoplamento entre View e Persistência:** durante a revisão contra a seção 4 das orientações, identificou-se que `TelaLogin`, `JanelaPrincipal` e `VisaoGerente` acessavam `RepositorioReposicao` diretamente. A decisão foi mover consultas filtradas, reset e cadastro de estoque para `ReposicaoPadariaFacade`, eliminando qualquer import de `contapao.persistencia` em `src/contapao/view/`.
2. **Consistência de Situação das Solicitações e Multi-insumo no SQLite:** ao revisar o desafio do Grupo 09, detectou-se que a situação das solicitações não era persistida na transação e que a primeira distribuição travava o ciclo inteiro. Foi adicionado `SituacaoSolicitacao`, migração condicional (`garantirColunaSituacao`) para evitar quebra em bancos existentes (`no such column: situacao`) e controle de pendências por `(ciclo_id, insumo)`.
3. **Pré-validação Atômica na Expedição e Revisão Crítica:** identificou-se que uma falha no cálculo de custo/frete em `confirmarDistribuicaoEExpedir` poderia ocorrer após o commit no SQLite. Introduziu-se `simular(...)` antes da gravação e notificação, além da revisão crítica das limitações conhecidas (serviços auxiliares em memória e uso de `double`).

---

## 13. Como Executar, Limitações Conhecidas e Slides

### Como Executar
1. Clonar o repositório:
   ```bash
   git clone [https://github.com/jvmfort/ContaPao.git](https://github.com/jvmfort/ContaPao.git)
   cd ContaPao
   ```
2. Executar a interface gráfica Swing: rodar a classe `contapao.app.MainGui` (na IDE ou via Maven).
3. Executar a demonstração completa em console (8 padrões): rodar a classe `contapao.app.Main`.

### Limitações Conhecidas
- **Serviços auxiliares em memória:** os quatro casos de uso principais (estoque central, ciclo, solicitações com situação e distribuição) possuem persistência real em SQLite com transação atômica. O histórico de guias emitidas (`GuiaRemessaService`) e o acumulador de débitos internos por filial (`FinanceiroInternoService`) permanecem apenas em memória durante a sessão e não integram o `rollback` do banco.
- **Representação monetária:** os cálculos de rateio de quantidades utilizam aritmética inteira exata (`int`/`long`), enquanto custos unitários, fretes e débitos internos utilizam `double` em vez de `BigDecimal`.
- **Autenticação didática:** as credenciais de login são mantidas em memória apenas para diferenciar os perfis exigidos pelo escopo acadêmico, sem criptografia ou gestão de contas externas.
