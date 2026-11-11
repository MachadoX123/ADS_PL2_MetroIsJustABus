# Template e Diretrizes de Registo de Interações de IA

Instrução oficial para LLMs e Agentes de IA sobre onde e como registar cada interação no projeto MetroIsJustABus.

---

## 🎯 Regra de Ouro para Agentes de IA

O assistente de IA **DEVE registar automaticamente cada turno de interação** no final da sua resposta, selecionando o ficheiro de destino correto de acordo com o âmbito da tarefa realizada. Sem remover interações que já estejam presentes no ficheiro `.ai/ai-interaction-log.md`.

---

## 📂 Onde Registar (Determinação do Ficheiro de Destino)

Para evitar conflitos de Git em _merges_ e _rebases_ entre _branches_ paralelos, os registos são desacoplados por funcionalidade:

### 1. Interações Específicas de uma Funcionalidade (SDD / PL6 / PL7):

- **Destino:** `.ai/sdd/specs/<feature-name>/ai-interaction-log.md`
- **Âmbito:** Qualquer interação sobre requisitos, análise de domínio, desenho técnico, tarefas, implementação de código, testes unitários, testes de integração ou validação de uma funcionalidade específica (ex.: `account-creation`, `ticketing`, `disruptions`).
- **Benefício:** O histórico fica colocalizado na pasta da especificação e o _branch_ da funcionalidade nunca colide com o trabalho de outros colegas no Git.

### 2. Interações Globais e Transversais do Projeto:

- **Destino:** `.ai/ai-interaction-log.md` (na raiz da pasta `.ai`)
- **Âmbito:** Interações de arranque do projeto, análise geral do enunciado, definição de arquitetura polyglot (`.ai/steering/`), infraestrutura de CI/CD (`.github/workflows/`), convenções globais de equipa e guiões metodológicos em `PROC/`.

---

## 📋 Campos Obrigatórios por Interação (5 Colunas)

1. **Timestamp:** Data e hora no formato `AAAA-MM-DD HH:MM`.
2. **Parte do SDLC:** Ex.: `Requisitos`, `Arquitetura & Design`, `Implementação`, `Testes & Validação`, `Governação & Processo`, `CI/CD & Deployment`.
3. **LLM e Agente Usados:** Nome do modelo e ferramenta (ex.: `Gemini 3.8 Flash (High) / Antigravity`).
4. **Prompt Fornecido pelo Utilizador:** Resumo fiel ou transcrição concisa da instrução fornecida pelo utilizador (máximo 1-2 linhas).
5. **Prompt Devolvido pelo Agente:** Síntese concisa e descritiva do trabalho realizado, decisões tomadas e ficheiros criados/alterados.

---

## 📊 Formato Padrão da Tabela Markdown

```markdown
# Registo de Interações de IA — <Nome do Âmbito / Funcionalidade>

| Timestamp        | Parte do SDLC   | LLM e Agente Usados | Prompt Fornecido pelo Utilizador | Prompt Devolvido pelo Agente              |
| ---------------- | --------------- | ------------------- | -------------------------------- | ----------------------------------------- |
| AAAA-MM-DD HH:MM | [Parte do SDLC] | [Modelo / Agente]   | [Prompt do utilizador]           | [Resposta e ações devolvidas pelo agente] |
```
