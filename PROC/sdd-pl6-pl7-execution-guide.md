# Guião de Execução Prática — Specification-Driven Development (PL6 & PL7)

**Unidade Curricular:** Engenharia de Software Automatizada (MEI — Universidade de Coimbra)  
**Ano Letivo:** 2026–2027  
**Objetivo:** Guia operacional passo a passo para uniformizar a execução das fichas **PL6** (Especificação Verificável) e **PL7** (Implementação Incremental Assistida por IA), evitando omissões, antecipando templates e garantindo rastreabilidade integral.

---

## 📌 Regras de Ouro Transversais (Antes de Começar)

1. **Registo de IA Desacoplado por Funcionalidade (Anti-Conflito no Git):**
   - Para evitar conflitos de *merge* e *rebase* entre membros da equipa a trabalhar em paralelo, as interações de IA dividem-se em dois destinos (definidos em `.ai/ai-log-template.md` e `.ai/steering/conventions.md`):
     - **Interações da Funcionalidade:** Registadas em `.ai/sdd/specs/<feature-name>/ai-interaction-log.md`.
     - **Interações Globais do Repositório:** Registadas em `.ai/ai-interaction-log.md`.
   - Cada mensagem que envias à IA e cada resposta relevante devolvida **deve ser imediatamente registada** seguindo as 5 colunas obrigatórias:  
     `| Timestamp | Parte do SDLC | LLM e Agente Usados | Prompt Fornecido pelo Utilizador | Prompt Devolvido pelo Agente |`
2. **Supervisão Humana Ativa (A IA não decide regras de negócio):**
   - Se o enunciado oficial não detalhar uma regra, toma uma decisão de equipa explícita e documenta-a. Nunca aceites invenções cegas da IA.
3. **Ambiente de Testes (Docker Desktop):**
   - Se não tiveres o `mvn` (Maven), Java 21 ou Node.js configurados no teu PATH local do Windows, corre os testes através dos contentores Docker efémeros (ver comandos na secção final).
4. **Sincronização Imediata contra 'Spec Drift' (Manter a Spec Viva):**
   - Se durante a implementação (PL7) tomares uma decisão arquitetural ou de segurança diferente do rascunho inicial (ex: substituir CUID por UUID nativo, impor limite máximo de 128 na password), **atualiza no mesmo instante o `design.md` e o `tasks.md`**. Não deixes a especificação desatualizada para o fim! Isto garante que a spec é uma fonte de verdade viva (*living documentation*).
5. **Formato Oficial de Commits (Abordagem A — Identificação da Branch):**
   - Para total rastreabilidade no histórico do Git (`git log --oneline`), todos os commits devem identificar a branch no assunto através de tag:
     `<tipo>(<âmbito>): [<nome-da-branch>] <descrição>`  
     Exemplo: `feat(frontend): [1-feat-account-creation] implement registration view and form component (TASK-ACC-09)`. Podem ser adicionadas tags secundárias de fase a seguir à branch (ex: `[1-feat-account-creation][PL7]`).

---

## 🗺️ Mapa de Ficheiros a Produzir

```text
ADS_PL2_MetroIsJustABus/
├── .ai/
│   ├── ai-interaction-log.md       <-- Registo global/transversal do projeto
│   ├── ai-log-template.md          <-- Diretrizes e template oficial de registo de IA
│   └── sdd/specs/<feature-name>/   <-- Artefactos da Funcionalidade
│       ├── ai-interaction-log.md   <-- Registo específico desta funcionalidade (anti-conflito Git)
│       ├── requirements.md         <-- PL6 Parte 2 (Requisitos e Cenários Gherkin)
│       ├── design.md               <-- PL6 Parte 3 (Desenho Técnico e Diagramas)
│       ├── tasks.md                <-- PL6 Parte 4 (Decomposição de Tarefas)
│       ├── review.md               <-- PL6 Parte 5 (Revisão Crítica e Rastreabilidade)
│       └── validation.md           <-- PL7 Partes 1 a 5 (Evidências de Execução)
```

---

# 🚀 PARTE I — Ficha PL6: Da História de Utilizador à Especificação Verificável

### Passo 1.1 — Seleção e Análise da Funcionalidade (PL6 Parte 1)

- Escolhe **uma funcionalidade delimitada** (_bounded feature_) do enunciado oficial (ex: `account-creation`).
- Identifica os requisitos no `REQ/REQUISITOS.md`, atores, inputs/outputs, dependências e regras em falta.
- _Decisão Chave:_ O que está explicitamente dentro de âmbito para o MVP e o que fica de fora (ex: recuperação de password e OAuth diferidos).

### Passo 1.2 — Criar os Requisitos (`requirements.md` — PL6 Parte 2)

1. Cria a pasta `.ai/sdd/specs/<feature-name>/`.
2. Pede à IA para gerar o ficheiro `requirements.md`:
   > **Prompt Modelo:**  
   > _"Based on the project statement, REQUISITOS.md, and the steering files in .ai/steering/, generate an initial feature specification for [feature-name] in .ai/sdd/specs/[feature-name]/requirements.md. Include: user stories (Connextra format: As a... I want to... So that...), atomic functional requirements with IDs (REQ-XXX-01...), relevant constraints and conventions, and verifiable acceptance scenarios in Gherkin format (Given/When/Then)."_
3. **Revisão Humana Obrigatória:**
   - Verifica se os códigos de erro HTTP (ex: 400, 409) e formatos JSON de erro seguem `.ai/steering/conventions.md`.
   - Garante que os cenários Gherkin têm inputs e outputs mensuráveis (ex: códigos de status, campos do JSON).

### Passo 1.3 — Desenho Técnico Preliminar (`design.md` — PL6 Parte 3)

1. Pede à IA para produzir a proposta técnica em `design.md`:
   > **Prompt Modelo:**  
   > _"Using the reviewed requirements.md in .ai/sdd/specs/[feature-name]/ and the project steering files in .ai/steering/, generate a preliminary technical plan and design in .ai/sdd/specs/[feature-name]/design.md. Address: 1) Main components and their responsibilities, 2) Relevant domain entities and data structures (JPA entities, DTOs, schemas), 3) Interfaces and REST contracts (routes, verbs, JSON payloads), 4) A sequence or component diagram in Mermaid, 5) Important design decisions, alternatives, and assumptions, and 6) Security, consistency, and failure-handling considerations."_
2. **Revisão Humana Obrigatória:**
   - Confirma se o modelo de base de dados e os contratos REST respeitam a arquitetura (ex: Spring Boot 3 no backend Core, PostgreSQL 16, tokens JWT com validade estrita).

### Passo 1.4 — Decomposição de Tarefas (`tasks.md` — PL6 Parte 4)

1. Pede à IA a lista ordenada de tarefas em `tasks.md`:
   > **Prompt Modelo:**  
   > _"Based on requirements.md and design.md in .ai/sdd/specs/[feature-name]/, generate an initial set of actionable implementation and validation tasks in .ai/sdd/specs/[feature-name]/tasks.md. Include: 1) A task dependency graph in Mermaid, 2) Sequentially ordered tasks (TASK-XXX-01...) covering backend, frontend, and E2E validation, with each task specifying: Type, Repository Area, Traceability (requirement and scenario IDs), Dependencies, Actionable Description, and a Verifiable Completion Condition. Explicitly list deferred or out-of-scope items in a separate section."_
2. **Revisão Humana Obrigatória:**
   - Garante que a ordem das dependências é viável (ex: migração de BD -> modelo JPA -> DTOs -> Serviço -> Controller -> Testes de Integração).

### Passo 1.5 — Validação da Especificação e Revisão com IA (`review.md` — PL6 Parte 5)

1. Pede à IA para analisar criticamente a consistência entre os ficheiros:
   > **Prompt Modelo (Revisão da Especificação):**  
   > _"Review the project statement excerpts, PL5 steering files, and the feature artifacts (requirements.md, design.md, and tasks.md) for [feature-name]. Identify: 1) Requirements neither supported by the project statement nor justified as team decisions, 2) Ambiguous, incomplete, or untestable requirements, 3) Missing acceptance scenarios and relevant failure cases, 4) Inconsistencies between specification, design, and tasks, and 5) Design decisions that violate project constraints or introduce unjustified complexity."_
2. Para o **Desafio de Testabilidade** (Passo 4 da Parte 5):
   > **Prompt Modelo (Desafio de Testabilidade):**  
   > _"Derive three verifiable acceptance test scenarios for [REQ-ID] without introducing new business rules. If the expected outcomes cannot be determined from the specification, explicitly flag the missing decision rather than inventing behavior."_
3. Cria o ficheiro `review.md` com as **3 secções obrigatórias**:
   - **Tabela de Conclusões Substantivas:** Mínimo de 2 descobertas reais, indicando se foram identificadas por IA ou Humano, decisão (_accept/reject/defer_) e justificação.
   - **Matriz de Rastreabilidade Completa:** Mapeia `Origem no Enunciado -> ID do Requisito -> Elemento de Design -> ID da Tarefa -> Critério Observável`.
   - **Desafio de Testabilidade:** Os 3 cenários derivados para o requisito selecionado.
4. **Commit da Ficha PL6:**
   ```powershell
   git add .ai/sdd/specs/<feature-name>/
   git commit -m "docs(spec): [<branch-name>][PL6] complete verifiable specification for <feature-name>"
   ```

---

# ⚡ PARTE II — Ficha PL7: Da Especificação à Implementação Incremental com IA

> [!IMPORTANT]
> **O Grande "Fix" do Guião do PL7:**  
> Na ficha oficial do professor, o template do `validation.md` está no fim (Páginas 7 e 8). **Isto é uma armadilha prática!** O `validation.md` deve ser criado e inicializado logo no **Passo 2.1 (Parte 1)** para ir acumulando evidências à medida que se trabalha.

### Passo 2.1 — Revisão de Baseline e Criação do `validation.md` (PL7 Parte 1)

1. Escolhe **1 cenário completo** como alvo mínimo (recomendado: **Cenário 1 — Happy Path**).
2. Verifica se a infraestrutura necessária existe no repositório (ex: Docker Compose, Nginx gateway, pipelines CI/CD).
3. Cria imediatamente o ficheiro `.ai/sdd/specs/<feature-name>/validation.md` usando esta estrutura:

```markdown
# Validation — <feature-name>

## Scope and traceability

Selected complete scenario(s): Scenario 1 — <Breve descrição do cenário>

| Requirement / scenario | Task        | Code location         | Test identifier | Final result |
| ---------------------- | ----------- | --------------------- | --------------- | ------------ |
| REQ-XXX-01, Scenario 1 | TASK-XXX-01 | <caminho/do/ficheiro> | <NomeDoTeste>   | Not run      |
| REQ-XXX-02, REQ-XXX-05 | TASK-XXX-02 | <caminho/do/ficheiro> | <NomeDoTeste>   | Not run      |

---

## Execution evidence

Working directory and prerequisites: <Diretório e pré-requisitos>

- **Initial command:** `<comando de teste antes de implementar>`
  **Result:** <Resultado inicial: ausência de classes / erro esperado>

- **Final command(s):** `<comando final do teste de integração>`
  **Result:** <Resultado final: 100% verde / BUILD SUCCESS>

---

## AI assistance and human decisions

- Tool/model and representative instruction(s): <Modelo em uso>
- Human review and significant decision(s): <Decisões humanas reais tomadas>
- Artifact refinements, if any: <Correções de testes ou specs feitas>

---

## Limitations and reflection

- **Remaining work:** <Cenários negativos restantes, frontend, E2E>
- **Reflection:** <2 a 3 frases sobre como a spec ajudou e onde a intervenção humana foi crítica>
```

---

### Passo 2.2 — Testes Executáveis e Linha de Base Falhante (PL7 Parte 2)

1. Antes de escrever qualquer código de produção, deriva o teste do cenário escolhido com o **Prompt Oficial do PL7 (Pág. 3)**:
   > **Prompt Oficial (Testes):**  
   > _"Derive executable tests for [requirement/scenario IDs] using the supplied PL6 specification, design, PL5 conventions, and existing test framework. Map each test to its requirement/scenario. Do not invent business rules; flag unclear expected outcomes. Exercise the actual feature behavior, using test doubles only at appropriate dependency boundaries. Propose tests for human review before implementation begins."_
2. Escreve a classe de teste de integração (ex: `AuthIntegrationTest.java`).
3. **Executa o teste** no teu terminal:
   - O teste **DEVE FALHAR** porque o código de produção ainda não existe (esta é a _Initial Failing Baseline_).
4. Regista o comando executado e o erro inicial no `validation.md` sob `- Initial command:`.
5. Dá commit do teste falhante:
   ```powershell
   git add <caminho-do-teste> .ai/sdd/specs/<feature-name>/validation.md .ai/ai-interaction-log.md
   git commit -m "test(core): [<branch-name>][PL7 - Part 2] add failing integration test baseline for Scenario 1"
   ```

---

### Passo 2.3 — Implementação Incremental (PL7 Parte 3 — O Ciclo Iterativo)

> [!WARNING]
> **Esclarecimento Crucial:**  
> Os pontos 1 a 5 da Parte 3 do guião não são uma lista de tarefas! São o **ciclo iterativo de trabalho (prompt loop)** a repetir para cada tarefa técnica do `tasks.md` (ex: Tarefa 1 -> Tarefa 2 -> Tarefa 3...).

**Para cada tarefa do plano (`TASK-XXX-01`, `TASK-XXX-02`, ...):**

```mermaid
flowchart LR
    A["1. Identificar Tarefa<br>(de tasks.md)"] --> B["2. Prompt Focado<br>(Template Oficial)"]
    B --> C["3. Revisão Humana<br>(Inspecionar Código)"]
    C --> D["4. Correr Testes<br>(Unitários / Slice)"]
    D --> E["5. Atualizar validation.md<br>& Git Commit"]
```

1. **Identifica** o ID da tarefa e os requisitos associados.
2. **Pede a implementação** com o **Prompt Oficial do PL7 (Páginas 4 e 5)**:
   > **Prompt Oficial (Implementação):**  
   > _"Implement [task ID] for [requirement/scenario IDs] in this repository. Use the supplied PL6 artifacts, PL5 steering, existing interfaces, and reviewed tests. Keep this change small and within the selected scope. Flag missing decisions rather than inventing business rules. Do not alter acceptance criteria or tests merely to make the code pass. Explain the changes and give the test command; report results only if actually executed, otherwise state that they were not run."_
3. **Revisão Humana Crítica (A tua responsabilidade):**
   - _A IA inventou campos ou regras?_ Rejeita.
   - _Falta proteção de segurança?_ Exemplo: se a password não tiver limite máximo, impõe `@Size(min = 8, max = 128)` para travar ataques de DoS ao BCrypt.
   - _A IA usou tipos genéricos ou bibliotecas pesadas desnecessárias?_ Exemplo: migra CUID em `varchar` para `UUID` nativo do PostgreSQL e Java.
4. **Executa os testes incrementais** da tarefa (unitários ou `@DataJpaTest` / `@WebMvcTest`).
5. **Atualiza o `validation.md`:** Coloca `Pass` na linha da tarefa na tabela e adiciona o excerto de sucesso sob `Incremental verification`.
6. **Commit com Conventional Commits:**
   ```powershell
   git add <ficheiros-alterados> .ai/sdd/specs/<feature-name>/validation.md .ai/ai-interaction-log.md
   git commit -m "feat(core): [<branch-name>][PL7 - Part 3.X] implement <nome-do-componente> (TASK-XXX-YY)"
   ```

---

### Passo 2.4 — Execução Integrada e Diagnóstico de Falhas (PL7 Parte 4)

1. Quando todas as tarefas de suporte estiverem implementadas, executa o **teste de integração completo** criado no Passo 2.2 (`AuthIntegrationTest`).
2. **Diagnóstico Oficial de Falhas (Antes de corrigir, classifica o erro!):**

| Causa                     | O que significa?                                                      | Resposta Obrigatória                                                                                                                                    |
| ------------------------- | --------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`Code fault`**          | O código contradiz a especificação                                    | Corrige o código de produção e corre o teste novamente.                                                                                                 |
| **`Test fault`**          | O teste tem uma asserção desajustada (ex: `.isNotBlank()` num `UUID`) | Justifica e corrige o teste contra a especificação (ex: `.isNotNull()`). **Documenta a correção em `Artifact refinements, if any` no `validation.md`!** |
| **`Specification fault`** | O requisito é ambíguo ou contraditório                                | Esclarece com o enunciado, regista a decisão da equipa e atualiza a spec.                                                                               |
| **`Environment fault`**   | Erro de dependências, porta ocupada ou BD desligada                   | Corrige a configuração do Docker ou ambiente.                                                                                                           |

> [!CAUTION]
> **Nunca enfraqueças um teste** ou apagues asserções válidas apenas para o teste passar! Qualquer ajuste tem de ter fundamentação técnica.

3. Quando o teste passar (`BUILD SUCCESS`), copia o comando exato e o excerto do output para a secção `- Final command(s):` do `validation.md`.
4. Atualiza a linha da tarefa final de integração na tabela para **`Pass`**.

---

### Passo 2.5 — Evidência Concisa e Reflexão Final (PL7 Parte 5)

1. **Verifica o `validation.md`:**
   - [ ] Todas as tarefas do âmbito têm `Pass`.
   - [ ] A secção `Execution evidence` contém os comandos reais e excertos de output.
   - [ ] A secção `AI assistance and human decisions` contém **pelo menos 1 a 3 decisões humanas genuínas** (ex: migração para UUID, limites de DoS na password, resolução do Test Fault).
   - [ ] A secção `Limitations and reflection` detalha o trabalho restante (Cenários 2 a 4, Frontend, E2E) e 2 a 3 frases refletindo sobre a utilidade dos artefactos e a importância da supervisão humana.
2. **Commit Final da Ficha PL7:**
   ```powershell
   git add .ai/sdd/specs/<feature-name>/validation.md .ai/ai-interaction-log.md
   git commit -m "test(core): [<branch-name>][PL7 - Part 4 & 5] execute AuthIntegrationTest and finalize validation.md (TASK-ACC-07)"
   ```

---

## 🛠️ Comandos Práticos (Cheat Sheet para a Equipa)

### Como Correr Testes Maven sem Maven Instalado (via Docker):

```powershell
# Correr um teste específico (ex: AuthServiceTest)
docker run --rm -v "${PWD}/DEV/services/core:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test "-Dtest=AuthServiceTest"

# Correr múltiplos testes em simultâneo
docker run --rm -v "${PWD}/DEV/services/core:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test "-Dtest=UserRepositoryTest,JwtTokenProviderTest,PasswordEncoderTest"

# Correr a suite completa do serviço
docker run --rm -v "${PWD}/DEV/services/core:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test
```

### Linha de Registo para o `.ai/ai-interaction-log.md`:

```markdown
| AAAA-MM-DD HH:MM | <Fase SDLC> | Gemini 3.8 Flash (High) / Antigravity | <Prompt resumido fornecido> | <Ação / resposta resumida devolvida> |
```
