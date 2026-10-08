# MetroIsJustABus — Documento de Requisitos (Milestone 1)

## 0. Introdução

### 0.1 Âmbito
O MetroIsJustABus gere uma rede urbana de autocarros (linhas, paragens, horários, viagens), a venda e validação de bilhetes, a monitorização da ocupação das viagens e a notificação de passageiros. O sistema é **distribuído e multi-componente** (RP-001). Este documento cobre apenas requisitos; não contém decisões de implementação.

### 0.2 Fontes
- Enunciado: `ADS_proj_pratico/REQUESITOS_PROJETO.md` (secções referidas como *Technical Description*, *Application and Architecture*, *Communication and Integration*, *Testing and Verification*, *CI/CDE/CD*, *Deployment and Infrastructure*, *AI-Assisted and Agentic Engineering*).
- Decisões validadas (Passo 1): ver Secção 5 (AS-xx).

### 0.3 Convenções
| Item | Convenção |
|---|---|
| IDs | `RF-xxx` funcionais, `RNF-xxx` não-funcionais, `RP-xxx` restrições de projeto/processo, `AS-xx` assunções |
| Prioridade (MoSCoW) | **M** Must · **S** Should · **C** Could · **W** Won't (fora do âmbito) |
| Fonte / Citação | Citação literal em inglês do enunciado + secção. Quando o requisito resulta de uma decisão (AS), a coluna "AS" indica-a e a fonte cita o enunciado que lhe dá origem. |
| Ator | **Passageiro**, **Staff** (pessoal operacional), **Sistema**, **Validador** (dispositivo/simulador) |

### 0.4 Glossário
| Termo | Definição |
|---|---|
| Linha | Sequência ordenada de paragens. |
| Horário (template) | Definição dos horários de uma linha, variável por dia da semana/condições operacionais. |
| Viagem planeada | Viagem definida por um horário, com horas esperadas por paragem e capacidade total. |
| Ocorrência diária | Instância de uma viagem planeada numa data concreta; é a unidade de disrupção, validação e ocupação. |
| Disrupção | Atraso, cancelamento, desvio ou outra perturbação, com âmbito linha/paragem/viagem/período. |
| Bilhete | Título de transporte de um dos tipos do catálogo, associado a uma conta. |
| Validação | Ato de utilização de um bilhete, aceite ou rejeitada. |
| Ocupação | Nº de validações aceites numa ocorrência diária. |
| Outbox / DLQ | Padrão de publicação fiável de eventos / fila de mensagens mortas. |

---

## 1. Requisitos Funcionais

### 1.1 Rede e horários

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-001 | O sistema deve permitir consultar as linhas da rede. | Passageiro | M | AS-B | "Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips." (*Technical Description*) |
| RF-002 | O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem. | Passageiro | M | AS-B | idem |
| RF-003 | Cada linha deve definir uma sequência ordenada de paragens, apresentada pela ordem correta. | Sistema | M | AS-B | "A line defines an ordered sequence of stops." (*Technical Description*) |
| RF-004 | O sistema deve permitir consultar os horários e as viagens planeadas de cada linha, com as horas esperadas em cada paragem. | Passageiro | M | AS-B | "schedules, which define the trips planned for each line and the expected times at which those trips serve each stop" (*Technical Description*) |
| RF-005 | Os horários devem poder variar por dia da semana ou outras condições operacionais. | Sistema | M | AS-B | "Schedules may vary according to the day of the week or other operational conditions." (*Technical Description*) |
| RF-006 | O modelo de horários deve seguir a hierarquia Horário (template) → Viagem planeada → Ocorrência diária (instância com data). | Sistema | M | AS-B3 | "scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted" (*Technical Description*) |

### 1.2 Disrupções

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-007 | O staff deve poder registar disrupções dos tipos atraso, cancelamento, desvio e outras. | Staff | M | AS-C1 | "scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted" (*Technical Description*) |
| RF-008 | Uma disrupção deve poder afetar uma linha completa, paragens individuais, viagens particulares ou períodos de operação. | Staff | M | AS-C1 | "Disruptions may affect a complete line, individual stops, particular trips, or periods of operation." (*Technical Description*) |
| RF-009 | O staff deve poder atualizar e resolver/terminar disrupções. | Staff | M | AS-C | "registering and managing disruptions" (*Technical Description*) |
| RF-010 | Os atrasos e disrupções são introduzidos manualmente pelo staff; o sistema não depende de GPS nem de posição em tempo real. | Sistema | M | AS-C1 | "Information about disruptions should be reflected in the information provided to passengers." (*Technical Description*) |
| RF-011 | As disrupções ativas devem refletir-se na informação de linhas, paragens, horários e viagens mostrada ao passageiro. | Passageiro | M | AS-C | "Information presented to passengers should consider known changes to normal operation." (*Technical Description*) |

### 1.3 Consulta pelo passageiro

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-012 | A web app deve permitir ao passageiro (com ou sem conta) consultar rede, linhas, paragens, horários e viagens. | Passageiro | M | AS-A | "A passenger-facing web application;" (*Application and Architecture*) |
| RF-013 | A consulta deve mostrar o estado atual (normal, atrasada, cancelada, desviada) das ocorrências afetadas. | Passageiro | M | AS-C | "Information presented to passengers should consider known changes to normal operation." (*Technical Description*) |
| RF-014 | A consulta deve mostrar, quando apropriado, a ocupação/capacidade disponível de uma ocorrência diária. | Passageiro | S | AS-E2/E3 | "Capacity information should be available to operational staff and, where appropriate, to passengers." (*Technical Description*) |

### 1.4 Contas e autenticação

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-015 | O passageiro deve poder criar uma conta. | Passageiro | M | AS-A | "Passengers may create accounts and subscribe to information relevant to them." (*Technical Description*) |
| RF-016 | O sistema deve autenticar utilizadores (passageiros e staff). | Sistema | M | AS-A2 | idem |
| RF-017 | O acesso deve ser controlado por papéis (RBAC): passageiro vs. staff; as funcionalidades de staff ficam numa secção protegida da mesma web app, sem app de backoffice separada. | Sistema | M | AS-A2 | "Operational staff require mechanisms for maintaining network and schedule information" (*Technical Description*) |

### 1.5 Bilhetes e compra

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-018 | O sistema deve suportar quatro tipos de bilhete: viagem única, 10 viagens, passe diário (24 h) e passe mensal. | Sistema | M | AS-D2/D3 | "Ticket types may differ in their price, period of validity, conditions of use, or number of permitted journeys." (*Technical Description*) |
| RF-019 | O catálogo de tipos de bilhete e respetivos preços (fixos por tipo) deve ser gerido pelo staff. | Staff | M | AS-D2/D3 | "managing ticket-related information" (*Technical Description*) |
| RF-020 | O passageiro autenticado deve poder adquirir bilhetes. | Passageiro | M | AS-D | "Passengers should be able to acquire tickets and consult the tickets associated with their account." (*Technical Description*) |
| RF-021 | O pagamento é simulado por um gateway fictício com falhas configuráveis (para testes de falha). | Sistema | M | AS-D1 | "handle communication failures without causing unintended effects, such as issuing the same ticket" (*Technical Description*) |
| RF-022 | Uma compra repetida por falha/reenvio de comunicação não pode emitir o mesmo bilhete mais do que uma vez. | Sistema | M | AS-G4/G5 | "such as issuing the same ticket, recording the same validation, or sending the same notification multiple times" (*Technical Description*) |
| RF-023 | Se o pagamento ou a emissão falharem, a operação deve ser compensada (saga), sem bilhete emitido sem pagamento nem pagamento sem bilhete. | Sistema | M | AS-G4/G5 | "Appropriate mechanisms for maintaining consistency when an operation involves multiple components." (*Communication and Integration*) |
| RF-024 | O passageiro deve poder consultar os bilhetes da sua conta, com tipo, estado, viagens restantes e validade. | Passageiro | M | AS-D | "consult the tickets associated with their account" (*Technical Description*) |
| RF-025 | Cada bilhete tem um dos estados COMPRADO, ATIVO, ESGOTADO, EXPIRADO, CANCELADO. | Sistema | M | AS-D5 | "Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used." (*Technical Description*) |
| RF-026 | Viagem única e 10 viagens ficam ativas até ao uso, com prazo máximo de validade; os passes têm validade contada desde a 1.ª validação. | Sistema | M | AS-D4 | "period of validity" (*Technical Description*) |

### 1.6 Validação de bilhetes

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-027 | O sistema deve validar um bilhete no momento de uso e determinar se é válido para a utilização pretendida. | Validador | M | AS-D6 | "MetroIsJustABus must determine whether a ticket is valid for the attempted use and record successful validations." (*Technical Description*) |
| RF-028 | Uma validação é aceite se o bilhete não estiver expirado/cancelado/esgotado, estiver dentro da janela de validade, restarem viagens e não existir validação anterior na mesma ocorrência diária. | Sistema | M | AS-D6 | "Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used." (*Technical Description*) |
| RF-029 | Cada validação aceite deve ser registada (bilhete, ocorrência diária, instante, resultado) e as rejeitadas devem indicar o motivo. | Sistema | M | AS-D6 | "record successful validations" (*Technical Description*) |
| RF-030 | Uma validação reenviada não pode ser registada duas vezes. | Sistema | M | AS-G4/G5 | "recording the same validation" (*Technical Description*) |
| RF-031 | Uma validação aceite deve atualizar o estado do bilhete (consumir viagem, ativar passe, esgotar). | Sistema | M | AS-D4/D5 | "Ticket validity may depend on ... previous validations" (*Technical Description*) |
| RF-032 | Deve existir um simulador de validador que invoque a API de validação. | Validador | M | AS-D | "Tickets must be validated when they are used." (*Technical Description*) |

### 1.7 Ocupação e capacidade

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-033 | O staff define a capacidade total de cada viagem planeada; não existe entidade veículo. | Staff | M | AS-E1 | "monitoring the occupancy of scheduled trips and their available capacity" (*Technical Description*) |
| RF-034 | A ocupação de uma ocorrência diária é o nº de validações aceites e só aumenta. | Sistema | M | AS-E2/E3 | "Passenger activity, including ticket validations, may affect the occupancy information associated with a trip." (*Technical Description*) |
| RF-035 | A ocupação é atualizada a partir de eventos de validação (consistência eventual). | Sistema | M | AS-E2/E3 | idem |
| RF-036 | Quando a ocupação atinge a capacidade, a viagem é sinalizada como cheia, sem bloquear validações. | Sistema | M | AS-E2/E3 | idem |
| RF-037 | A capacidade/ocupação deve estar disponível ao staff e, quando apropriado, ao passageiro. | Staff, Passageiro | M | AS-E | "Capacity information should be available to operational staff and, where appropriate, to passengers." (*Technical Description*) |

### 1.8 Subscrições e notificações

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-038 | O passageiro pode subscrever uma linha, uma paragem ou uma viagem planeada recorrente. | Passageiro | M | AS-F3 | "a passenger may be interested in a particular line, stop, or scheduled trip" (*Technical Description*) |
| RF-039 | Subscrição de uma ocorrência diária pontual. | Passageiro | C | AS-F3 | idem |
| RF-040 | O passageiro pode criar, listar e cancelar as suas subscrições. | Passageiro | M | AS-F | "Passengers should be able to control their subscriptions and notification preferences." (*Technical Description*) |
| RF-041 | O passageiro pode definir preferências de notificação (canais e tipos de evento). | Passageiro | M | AS-F | idem |
| RF-042 | Ao ocorrer uma alteração relevante, o sistema determina os passageiros afetados e notifica-os. | Sistema | M | AS-F | "MetroIsJustABus should determine which passengers are affected and notify them." (*Technical Description*) |
| RF-043 | Os eventos notificáveis são criação, atualização e resolução de disrupções e alterações de horário que afetem o alvo subscrito. | Sistema | M | AS-F4 | "Changes made by operational staff may affect information already being used by passengers and may result in notifications being generated." (*Technical Description*) |
| RF-044 | Notificações por ocupação ALTA/CHEIA. | Sistema | C | AS-F4 | idem |
| RF-045 | Canais: in-app (obrigatório) e email simulado (SMTP de teste); sem push/SMS. | Sistema | M | AS-F5 | "A notification capability implemented across an independent application boundary;" (*Application and Architecture*) |
| RF-046 | O passageiro pode consultar as notificações recebidas in-app. | Passageiro | M | AS-F5 | "Passengers should be able to control their subscriptions and notification preferences." (*Technical Description*) |
| RF-047 | A entrega é at-least-once com deduplicação por (evento, passageiro, canal); retries limitados e dead-letter. | Sistema | M | AS-F7 | "sending the same notification multiple times" (*Technical Description*) |

### 1.9 Gestão operacional (staff)

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-048 | O staff gere linhas, paragens e a sequência de paragens de cada linha. | Staff | M | AS-A2 | "maintaining network and schedule information" (*Technical Description*) |
| RF-049 | O staff gere horários, viagens planeadas e respetivas capacidades. | Staff | M | AS-B3 | idem |
| RF-050 | O staff gere o catálogo de bilhetes. | Staff | M | AS-D2/D3 | "managing ticket-related information" (*Technical Description*) |
| RF-051 | O staff regista e gere disrupções (ver 1.2). | Staff | M | AS-C1 | "registering and managing disruptions" (*Technical Description*) |
| RF-052 | O staff consulta informação de utilização de bilhetes e atividade de validação (filtrável por período, linha, viagem, tipo). | Staff | M | AS-H | "Operational staff should be able to obtain information about ticket usage and validation activity." (*Technical Description*) |
| RF-053 | As alterações do staff propagam-se à informação já usada pelos passageiros e podem gerar notificações. | Sistema | M | AS-F4 | "Changes made by operational staff may affect information already being used by passengers" (*Technical Description*) |

### 1.10 Histórico

| ID | Requisito | Ator | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RF-054 | O sistema distingue informação estável (rede) de informação com ciclo de vida (horários, viagens, disrupções, bilhetes, validações, subscrições, notificações). | Sistema | M | AS-H | "Some information represents relatively stable aspects of the transport network, while schedules, trips, disruptions, tickets, validations, subscriptions, and notifications change over time." (*Technical Description*) |
| RF-055 | O sistema mantém histórico de disrupções, validações, bilhetes e notificações, sem apagar dados passados por alterações posteriores. | Sistema | M | AS-H | "Historical information may be relevant for understanding previous system activity and operation." (*Technical Description*) |
| RF-056 | O staff pode consultar o histórico de atividade (disrupções, validações). | Staff | S | AS-H | idem |

---

## 2. Requisitos Não-Funcionais

| ID | Categoria | Requisito | Prio | AS | Fonte / Citação |
|---|---|---|---|---|---|
| RNF-001 | Escala | Dimensionamento piloto: ~1000 passageiros, ~100 utilizadores concorrentes, 20 linhas, 300 paragens, ~20 validações/s no pico. | M | AS-G1 | "Teams are responsible for provisioning and configuring the infrastructure required to develop, deploy, and operate MetroIsJustABus." (*Deployment and Infrastructure*) |
| RNF-002 | Desempenho | Consultas de rede/horários e validações devem responder em tempo adequado à escala piloto (limiares a definir na fase ARCH/PROD). | S | AS-G2 | "The system should also support monitoring the occupancy" (*Technical Description*) |
| RNF-003 | Disponibilidade | Disponibilidade alvo de 99% em produção. | M | AS-G3 | "Temporary failures of individual parts of MetroIsJustABus should not unnecessarily make the entire system unavailable." (*Technical Description*) |
| RNF-004 | Isolamento de falhas | A falha do serviço de Notificações não pode afetar consulta de rede/horários nem compra de bilhetes. | M | AS-G3 | "a failure of the notification functionality should not prevent passengers from consulting lines, stops, and schedules" (*Technical Description*) |
| RNF-005 | Resiliência | Se o Core falhar, o validador rejeita validações e os eventos pendentes são reenviados após recuperação (outbox/fila). | M | AS-G3 | "Handling of communication failures, timeouts, and temporary component unavailability;" (*Communication and Integration*) |
| RNF-006 | Resiliência | Timeouts, retries e tratamento de indisponibilidade em todas as chamadas entre componentes. | M | AS-G | idem |
| RNF-007 | Idempotência | Escritas críticas (compra, validação) exigem Idempotency-Key; eventos têm ID único com deduplicação no consumidor. | M | AS-G4/G5 | "Appropriate handling of retries and duplicate messages or operations;" (*Communication and Integration*) |
| RNF-008 | Consistência | Operações multi-componente usam saga com compensação e eventos via outbox; sem 2PC; consistência eventual aceite para ocupação e notificações. | M | AS-G4/G5 | "Appropriate mechanisms for maintaining consistency when an operation involves multiple components." (*Communication and Integration*) |
| RNF-009 | Segurança | Autenticação, autorização por papel, passwords armazenadas com hash e comunicação protegida; segredos fora do código. | M | AS-G6 | "Management of configuration, secrets, persistent data, networks, and service dependencies;" (*Deployment and Infrastructure*) |
| RNF-010 | Privacidade/RGPD | Minimização de dados pessoais; dados de passageiros acessíveis só ao próprio e ao staff autorizado. | S | AS-G7 | "Passengers may create accounts" (*Technical Description*) |
| RNF-011 | Observabilidade | Logs estruturados, identificador de correlação entre componentes, métricas e health checks de cada serviço. | S | AS-G8 | "Mechanisms for validating deployments and recovering from unsuccessful deployments." (*Deployment and Infrastructure*) |
| RNF-012 | Usabilidade | Web app clara e utilizável em dispositivos móveis e desktop; acessibilidade básica. | S | AS-G9 | "A passenger-facing web application;" (*Application and Architecture*) |
| RNF-013 | Interoperabilidade | Interfaces explícitas e versionadas (APIs síncronas e eventos assíncronos) com contratos documentados; formatos justificados. | M | AS-G10 | "Explicitly defined interfaces and data exchanged between components;" (*Communication and Integration*) |
| RNF-014 | Manutenibilidade | Componentes independentemente implantáveis, com BD própria por serviço e baixo acoplamento; qualidade verificada por análise estática. | M | AS-A1 | "independently deployable supporting components or services" (*Application and Architecture*) |
| RNF-015 | Persistência | Dados persistentes preservados em reinícios e em novas versões. | M | AS-H | "persistent data" (*Deployment and Infrastructure*) |

---

## 3. Restrições de Projeto / Processo

| ID | Restrição | Fonte / Citação |
|---|---|---|
| RP-001 | Sistema distribuído multi-componente; um único backend monolítico não satisfaz o requisito. | "A single backend application providing all system functionality through a REST API does not satisfy the distributed system requirement." (*Application and Architecture*) |
| RP-002 | Mínimo: web app de passageiro, backend core, um ou mais serviços de suporte independentes, notificações em fronteira independente e APIs/mensagens/eventos entre componentes. | "A core backend responsible for the main MetroIsJustABus information and functionality;" (*Application and Architecture*) |
| RP-003 | A decomposição é decisão da equipa e deve ser justificada: mínimo de 3 unidades (Core, Bilhética/Validação, Notificações). | "Teams must define and justify the responsibilities and boundaries of the different components" (*Application and Architecture*) [AS-A1] |
| RP-004 | Comunicação síncrona por APIs e assíncrona/por eventos; mecanismos, protocolos e formatos justificados. | "Teams must justify the selection of communication mechanisms, protocols, and data formats." (*Communication and Integration*) |
| RP-005 | Testes unitários automatizados. | "Automated unit tests;" (*Testing and Verification*) |
| RP-006 | Testes de integração automatizados. | "Automated integration tests;" (*Testing and Verification*) |
| RP-007 | Testes de sistema/end-to-end automatizados. | "Automated system/end-to-end tests;" (*Testing and Verification*) |
| RP-008 | Verificação das interfaces e interações entre componentes implantados independentemente. | "Verification of interfaces and interactions between independently deployed components;" (*Testing and Verification*) |
| RP-009 | Análise estática e de qualidade de código automatizadas. | "Automated code quality and static analysis;" (*Testing and Verification*) |
| RP-010 | Testes de cenários de falha e recuperação. | "Tests covering relevant failure and recovery scenarios;" (*Testing and Verification*) |
| RP-011 | Técnicas de verificação adicionais adequadas aos requisitos. | "Additional verification techniques appropriate to the identified functional and non-functional requirements." (*Testing and Verification*) |
| RP-012 | Pipeline CI/CDE/CD com build e testes automáticos. | "Automated building and testing;" (*CI/CDE/CD*) |
| RP-013 | Verificações automáticas de qualidade na pipeline. | "Automated quality checks;" (*CI/CDE/CD*) |
| RP-014 | Artefactos implantáveis versionados. | "Creation of versioned deployable artifacts;" (*CI/CDE/CD*) |
| RP-015 | Validação de integração e de sistema na pipeline. | "Integration and system validation;" (*CI/CDE/CD*) |
| RP-016 | Deploy automático para desenvolvimento e produção. | "Automated deployment to the development and production environments;" (*CI/CDE/CD*) |
| RP-017 | Gates de validação antes de produção. | "Appropriate validation gates before production deployment;" (*CI/CDE/CD*) |
| RP-018 | Rastreabilidade entre versões de código, artefactos e versões implantadas. | "Traceability between source-code versions, generated artifacts, and deployed versions." (*CI/CDE/CD*) |
| RP-019 | Ambientes separados de desenvolvimento e produção. | "At minimum, separate development and production environments must be established." (*Deployment and Infrastructure*) |
| RP-020 | O ambiente de desenvolvimento inclui um runner CI/CD self-hosted e execução de testes de integração e sistema. | "including a self-hosted CI/CD runner and the execution of integration and system tests" (*Deployment and Infrastructure*) |
| RP-021 | Configuração dos ambientes reprodutível e mantida no projeto. | "The setup and configuration of the environments must be reproducible and maintained as part of the project." (*Deployment and Infrastructure*) |
| RP-022 | Containerização de componentes e serviços de suporte. | "Containerization of the application components and supporting services;" (*Deployment and Infrastructure*) |
| RP-023 | Configuração de deployment e infraestrutura versionada. | "Version-controlled deployment and infrastructure configuration;" (*Deployment and Infrastructure*) |
| RP-024 | Deployment automatizado via pipeline. | "Automated deployment through the CI/CDE/CD pipeline;" (*Deployment and Infrastructure*) |
| RP-025 | Estratégia de deployment adequada, selecionada e implementada. | "Selection and implementation of an appropriate deployment strategy;" (*Deployment and Infrastructure*) |
| RP-026 | Gestão de configuração, segredos, dados persistentes, redes e dependências entre serviços. | "Management of configuration, secrets, persistent data, networks, and service dependencies;" (*Deployment and Infrastructure*) |
| RP-027 | Validação de deployments e recuperação (rollback) de deployments falhados. | "Mechanisms for validating deployments and recovering from unsuccessful deployments." (*Deployment and Infrastructure*) |
| RP-028 | Uso de LLMs/agentes ao longo de todo o desenvolvimento, não só geração de código (requisitos, design, implementação, testes, integração, deploy). | "LLMs and AI agents must be used throughout the development of MetroIsJustABus, including activities beyond code generation." (*AI-Assisted and Agentic Engineering*) |
| RP-029 | Mecanismos de contexto/restrições para agentes, validação das saídas e critérios de intervenção humana. | "Teams must establish mechanisms for providing agents with appropriate project context and constraints, validating their outputs, and determining when human intervention is required." (*AI-Assisted and Agentic Engineering*) |
| RP-030 | Produzir evidência do uso de IA: tarefas delegadas, intervenção humana, validação, falhas/retrabalho e efeito no processo. | "The development process must produce sufficient evidence to evaluate the use of LLMs and agents" (*AI-Assisted and Agentic Engineering*) [AS-A4] |

---

## 4. Rastreabilidade

Cada RF, RNF e RP tem a coluna "Fonte / Citação" com excerto literal do enunciado e a secção de origem; a coluna "AS" liga ao registo da Secção 5. Matriz resumida enunciado → requisitos:

| Secção do enunciado | Requisitos |
|---|---|
| *Technical Description* | RF-001…RF-056, RNF-002…RNF-005, RNF-010, RNF-015 |
| *Application and Architecture* | RF-012, RNF-014, RP-001…RP-003 |
| *Communication and Integration* | RF-023, RNF-005…RNF-008, RNF-013, RP-004 |
| *Testing and Verification* | RP-005…RP-011 |
| *CI/CDE/CD* | RP-012…RP-018 |
| *Deployment and Infrastructure* | RNF-001, RNF-009, RNF-011, RP-019…RP-027 |
| *AI-Assisted and Agentic Engineering* | RP-028…RP-030 |

---

## 5. Registo de Assunções

### 5.1 Decisões validadas (⭐)

| ID | Origem | Decisão | Justificação |
|---|---|---|---|
| AS-A1 | A1 | Notificações = boundary independente; 3.º serviço = Bilhética/Validação. Mínimo 3 unidades: Core, Bilhética/Validação, Notificações. | Cumpre o mínimo distribuído e isola domínios com ciclos de vida e falhas distintos. |
| AS-A2 | A2 | Staff na mesma web app, secção protegida por RBAC; sem backoffice separado. | Reduz complexidade; enunciado só exige uma web app de passageiro. |
| AS-B3 | B3 | Horário → Viagem planeada → Ocorrência diária. | Permite disrupções, validações e ocupação por data. |
| AS-C1 | C1 | Disrupções registadas manualmente pelo staff; sem GPS/tempo real. | Enunciado não prevê posicionamento. |
| AS-D1 | D1 | Pagamento simulado, falhas configuráveis. | Enunciado não define pagamentos reais; permite testar falhas. |
| AS-D2/D3 | D2/D3 | 4 tipos de bilhete; catálogo gerido pelo staff; preço fixo por tipo. | Cobre as dimensões preço/validade/viagens. |
| AS-D4 | D4 | Única/10 viagens ativos até uso (prazo máximo); passes com validade desde a 1.ª validação. | Dá semântica a "period of validity". |
| AS-D5 | D5 | Estados COMPRADO, ATIVO, ESGOTADO, EXPIRADO, CANCELADO. | "its current state". |
| AS-D6 | D6 | Regras de aceitação de validação (estado, janela, viagens restantes, sem repetição na ocorrência). | "previous validations, and the time". |
| AS-E1 | E1 | Capacidade total por viagem planeada, definida pelo staff; sem entidade veículo. | Enunciado só fala de capacidade da viagem. |
| AS-E2/E3 | E2/E3 | Ocupação = validações aceites na ocorrência; só aumenta; cheia sinaliza sem bloquear. | Ocupação derivada de validações. |
| AS-F3 | F3 | Subscrição de linha, paragem ou viagem planeada recorrente; ocorrência pontual = Could. | Alvos citados no enunciado. |
| AS-F4 | F4 | Eventos: disrupções (criar/atualizar/resolver) e alterações de horário; ocupação = Could. | Mudanças relevantes citadas. |
| AS-F5 | F5 | In-app obrigatório + email simulado; sem push/SMS. | Simplicidade e testabilidade. |
| AS-F7 | F7 | At-least-once + dedup (evento, passageiro, canal); retries limitados + dead-letter. | Evita notificações duplicadas. |
| AS-G1 | G1 | Escala piloto (ver RNF-001). | Dimensionamento realista. |
| AS-G3 | G3 | 99% prod.; isolamento de Notificações; falha do Core → validador rejeita, eventos reenviados. | Isolamento de falhas exigido. |
| AS-G4/G5 | G4/G5 | Idempotency-Key + ID de evento com dedup; saga com compensação, sem 2PC. | Duplicados e consistência. |

### 5.2 Assunções por omissão (não ⭐)

A lista detalhada de propostas do Passo 1 (A3–A8, B1–B2, B4–B8, C2–C6, D7–D11, E4–E5, F1–F2, F6, F8–F9, G2, G6–G10, H1–H3) não estava disponível; os defaults abaixo derivam estritamente do enunciado. Os IDs agrupam-se por letra e devem ser reconciliados com o Passo 1 se houver divergência.

| ID | Origem | Assunção por omissão | Requisitos |
|---|---|---|---|
| AS-A | A3–A8 | Passageiros podem consultar rede/horários sem conta; compra, bilhetes e subscrições exigem conta. | RF-012, RF-015, RF-016 |
| AS-A4 | A4 | O uso de IA integra-se no processo conforme o enunciado; evidências são recolhidas em separado. | RP-028…RP-030 |
| AS-B | B1–B2, B4–B8 | Rede (linhas, paragens) estável; horários variam por dia da semana/condições. | RF-001…RF-005 |
| AS-C | C2–C6 | Disrupções têm âmbito, tipo, período e estado; a informação ao passageiro reflete as ativas. | RF-009, RF-011, RF-013 |
| AS-D | D7–D11 | Compra, consulta e validação seguem o enunciado; sem reembolsos nem transferência de bilhetes (não pedidos). | RF-020, RF-024, RF-032 |
| AS-E | E4–E5 | Ocupação visível ao staff e, quando apropriado, ao passageiro. | RF-014, RF-037 |
| AS-F | F1–F2, F6, F8–F9 | Subscrições/preferências geridas pelo passageiro; afetados determinados pelo Notificações. | RF-040…RF-042, RF-046 |
| AS-G | G2, G6–G10 | Requisitos de desempenho, segurança, privacidade, observabilidade, usabilidade e interoperabilidade mínimos e razoáveis para o piloto. | RNF-002, RNF-006, RNF-009…RNF-013 |
| AS-H | H1–H3 | Staff vê utilização/validações; histórico preservado; dados persistentes. | RF-052, RF-054…RF-056, RNF-015 |

### 5.3 Ambiguidades e inconsistências do enunciado

| ID | Observação | Tratamento |
|---|---|---|
| AS-X1 | "CI/CDE/CD" (título e texto) parece gralha de "CI/CD", mas "CDE" pode significar Continuous Delivery to Environment. | Tratado como pipeline CI/CD completa com entrega a dev e prod (RP-012…RP-018); a confirmar com docentes. |
| AS-X2 | O enunciado exige notificações em "independent application boundary", mas fala também de um "serviço de suporte" genérico. | O serviço de Notificações é o componente de suporte obrigatório; o de Bilhética/Validação é o 3.º (AS-A1). |
| AS-X3 | "Where appropriate" para ocupação visível ao passageiro não é definido. | Mostrar ocupação como Should (RF-014). |
| AS-X4 | Notificações e subscrições: o enunciado não indica o serviço proprietário. | Subscrições pertencem ao serviço de Notificações. |

---

## 6. Decomposição do Sistema (proposta inicial, a justificar na fase ARCH)

### 6.1 Diagrama

```mermaid
flowchart LR
    P[Passageiro] --> WEB[Web App\npassageiro + secção staff RBAC]
    S[Staff] --> WEB
    WEB -->|REST| CORE[Core Service\nrede, horários, disrupções,\ncontas/auth, ocupação]
    WEB -->|REST| TKT[Ticketing/Validation Service\ncompra, bilhetes, validações]
    WEB -->|REST| NOTIF[Notification Service\nsubscrições, preferências, entrega]
    VAL[Simulador de validador] -->|REST| TKT
    TKT -->|REST| PAY[Simulador de pagamento]
    TKT -->|validar identidade/token| CORE
    CORE -->|eventos via outbox| BROKER[(Message Broker)]
    TKT -->|eventos via outbox| BROKER
    BROKER --> NOTIF
    BROKER -->|ValidationAccepted| CORE
    NOTIF --> SMTP[SMTP de teste]
    CORE --- DB1[(BD Core)]
    TKT --- DB2[(BD Ticketing)]
    NOTIF --- DB3[(BD Notificações)]
    OBS[Observabilidade] -.-> CORE
    OBS -.-> TKT
    OBS -.-> NOTIF
```

### 6.2 Responsabilidades

| Componente | Responsabilidades | Requisitos principais |
|---|---|---|
| Web App | UI passageiro (consulta, conta, bilhetes, subscrições, notificações) e secção staff protegida por RBAC. | RF-012…RF-017, RF-024, RF-040, RF-046, RF-048…RF-052 |
| Core Service | Rede, horários, viagens, ocorrências, disrupções, contas/auth, capacidade e ocupação; publica eventos de disrupção/horário. | RF-001…RF-011, RF-015…RF-017, RF-033…RF-037, RF-043, RF-048…RF-051, RF-053 |
| Ticketing/Validation Service | Catálogo, compra (saga), bilhetes, regras de validação, registo de validações; publica eventos de validação; relatórios de uso. | RF-018…RF-032, RF-052, RF-055 |
| Notification Service | Subscrições, preferências, determinação de afetados, entrega in-app/email, dedup, retries, DLQ. | RF-038…RF-047 |
| Message Broker | Transporte assíncrono de eventos, entrega at-least-once. | RF-035, RF-042, RNF-005, RNF-007 |
| BD por serviço | Persistência isolada; histórico. | RNF-014, RNF-015, RF-054…RF-056 |
| Simulador de pagamento | Gateway fictício com falhas configuráveis. | RF-021 |
| Simulador de validador | Gera pedidos de validação. | RF-032 |
| SMTP de teste | Receção de emails simulados. | RF-045 |
| Observabilidade | Logs, métricas, health checks. | RNF-011 |

### 6.3 Interações

| Tipo | Interação | Requisitos |
|---|---|---|
| Síncrona | Web App → Core/Ticketing/Notification (REST); Validador → Ticketing; Ticketing → Pagamento; Ticketing → Core (identidade/ocorrência). | RF-012, RF-020, RF-027 |
| Assíncrona | `DisruptionCreated/Updated/Resolved`, `ScheduleChanged` (Core → Notificações); `TicketPurchased`, `ValidationAccepted` (Ticketing → Core/Notificações); `OccupancyChanged` (Could). | RF-035, RF-043, RF-044 |
| Consistência | Outbox em cada publicador; Idempotency-Key nas escritas; dedup no consumidor; saga de compra com compensação. | RNF-007, RNF-008 |

### 6.4 Matriz Requisito → Componente

| Grupo | Web App | Core | Ticketing | Notificações |
|---|:-:|:-:|:-:|:-:|
| Rede e horários (1.1) | ● | ● | | |
| Disrupções (1.2) | ● | ● | | |
| Consulta (1.3) | ● | ● | | |
| Contas/auth (1.4) | ● | ● | ○ | ○ |
| Bilhetes e compra (1.5) | ● | ○ | ● | |
| Validação (1.6) | | ○ | ● | |
| Ocupação (1.7) | ● | ● | ○ | |
| Subscrições/notificações (1.8) | ● | ○ | ○ | ● |
| Gestão staff (1.9) | ● | ● | ● | |
| Histórico (1.10) | ○ | ● | ● | ● |
| RNF-004, 005 isolamento/resiliência | | ● | ● | ● |
| RNF-007, 008 idempotência/consistência | | ● | ● | ● |

● responsável · ○ participa
