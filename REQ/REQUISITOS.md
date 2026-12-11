# MetroIsJustABus — Documento de Requisitos (Milestone 1)

## 0. Introdução

### 0.1 Âmbito
O MetroIsJustABus gere uma rede urbana de autocarros (linhas, paragens, horários, viagens), a venda e validação de bilhetes, a monitorização da ocupação das viagens e a notificação de passageiros. O sistema é **distribuído e multi-componente** (RP-001). Este documento cobre apenas requisitos; não contém decisões de implementação.

### 0.2 Fontes
- Enunciado: `ADS_proj_pratico/REQUESITOS_PROJETO.md` (secções referidas como *Technical Description*, *Application and Architecture*, *Communication and Integration*, *Testing and Verification*, *CI/CDE/CD*, *Deployment and Infrastructure*, *AI-Assisted and Agentic Engineering*).
- Decisões e pressupostos adotados neste documento: ver Secção 5.

### 0.3 Convenções
| Item | Convenção |
|---|---|
| IDs | `RF-xxx` funcionais, `RNF-xxx` não-funcionais, `RP-xxx` restrições de projeto/processo, `AS-nn` pressupostos (numeração sequencial) |
| Prioridade (MoSCoW) | **M** Must · **S** Should · **C** Could · **W** Won't (fora do âmbito) |
| Fonte / Citação | Citação literal em inglês do enunciado + secção. A coluna "AS" identifica as decisões ou pressupostos relacionados. |
| Ator | **Passageiro**, **Staff** (pessoal operacional), **Sistema**, **Validador** (dispositivo/simulador) |
| Estado / Branch | **Implementado** (`<branch>`, merged `main`), **Parcial** (`<branch>`), **Em curso** (`<branch>`), **Pendente** |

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
| Idem | Indica que a fonte ou citação é a mesma da linha imediatamente anterior. |

---

## 1. Requisitos Funcionais

### 1.1 Rede e horários

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-001 | O sistema deve permitir consultar as linhas da rede. | Passageiro | M | AS-21 | "Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips." (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-002 | O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem. | Passageiro | M | AS-21 | idem | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-003 | Cada linha deve definir uma sequência ordenada de paragens, apresentada pela ordem correta. | Sistema | M | AS-21 | "A line defines an ordered sequence of stops." (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-004 | O sistema deve permitir consultar os horários e as viagens planeadas de cada linha, com as horas esperadas em cada paragem. | Passageiro | M | AS-21 | "schedules, which define the trips planned for each line and the expected times at which those trips serve each stop" (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-005 | Os horários devem poder variar por dia da semana ou outras condições operacionais. | Sistema | M | AS-21 | "Schedules may vary according to the day of the week or other operational conditions." (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-006 | O modelo de horários deve seguir a hierarquia Horário (template) → Viagem planeada → Ocorrência diária (instância com data). | Sistema | M | AS-03 | "scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted" (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |

### 1.2 Disrupções

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-007 | O staff deve poder registar disrupções dos tipos atraso, cancelamento, desvio e outras. | Staff | M | AS-04 | "scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted" (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |
| RF-008 | Uma disrupção deve poder afetar uma linha completa, paragens individuais, viagens particulares ou períodos de operação. | Staff | M | AS-04 | "Disruptions may affect a complete line, individual stops, particular trips, or periods of operation." (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |
| RF-009 | O staff deve poder atualizar e resolver/terminar disrupções. | Staff | M | AS-22 | "registering and managing disruptions" (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |
| RF-010 | Os atrasos e disrupções são introduzidos manualmente pelo staff; o sistema não depende de GPS nem de posição em tempo real. | Sistema | M | AS-04 | "Information about disruptions should be reflected in the information provided to passengers." (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |
| RF-011 | As disrupções ativas devem refletir-se na informação de linhas, paragens, horários e viagens mostrada ao passageiro. | Passageiro | M | AS-22 | "Information presented to passengers should consider known changes to normal operation." (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |

### 1.3 Consulta pelo passageiro

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-012 | A web app deve permitir ao passageiro (com ou sem conta) consultar rede, linhas, paragens, horários e viagens. | Passageiro | M | AS-19 | "A passenger-facing web application;" (*Application and Architecture*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, merged `main`) |
| RF-013 | A consulta deve mostrar o estado atual (normal, atrasada, cancelada, desviada) das ocorrências afetadas. | Passageiro | M | AS-22 | "Information presented to passengers should consider known changes to normal operation." (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`) |
| RF-014 | A consulta deve mostrar, quando apropriado, a ocupação/capacidade disponível de uma ocorrência diária. | Passageiro | S | AS-11 | "Capacity information should be available to operational staff and, where appropriate, to passengers." (*Technical Description*) | **Implementado** (`12-feat-trip-occupancy-and-capacity`, merged `main`) |

### 1.4 Contas e autenticação

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-015 | O passageiro deve poder criar uma conta. | Passageiro | M | AS-19 | "Passengers may create accounts and subscribe to information relevant to them." (*Technical Description*) | **Implementado** (`1-feat-account-creation`, merged `main`) |
| RF-016 | O sistema deve autenticar utilizadores (passageiros e staff). | Sistema | M | AS-02 | idem | **Implementado** (`1-feat-account-creation` & `5-feat-login-logout`, merged `main`) |
| RF-017 | O acesso deve ser controlado por papéis (RBAC): passageiro vs. staff; as funcionalidades de staff ficam numa secção protegida da mesma web app, sem app de backoffice separada. | Sistema | M | AS-02 | "Operational staff require mechanisms for maintaining network and schedule information" (*Technical Description*) | **Implementado** (`1-feat-account-creation`, `5-feat-login-logout` & `16-feat-staff-login-and-register`, merged `main`) |
| RF-057 | O utilizador (passageiro e staff) deve poder iniciar sessão (login) na aplicação web introduzindo as suas credenciais (email e palavra-passe). | Passageiro, Staff | M | AS-19, AS-31 | Decisão de equipa (gestão do ciclo de vida da sessão e persistência de acesso) [AS-31] | **Implementado** (`5-feat-login-logout`, merged `main`) |
| RF-058 | O utilizador autenticado deve poder terminar a sua sessão (logout) na aplicação web em qualquer momento, revogando o acesso ativo e limpando o estado de sessão. | Passageiro, Staff | M | AS-19, AS-31 | Decisão de equipa (gestão do ciclo de vida da sessão e segurança) [AS-31] | **Implementado** (`5-feat-login-logout`, merged `main`) |

### 1.5 Bilhetes e compra

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-018 | O sistema deve suportar quatro tipos de bilhete: viagem única, 10 viagens, passe diário (24 h) e passe mensal. | Sistema | M | AS-06 | "Ticket types may differ in their price, period of validity, conditions of use, or number of permitted journeys." (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-019 | O catálogo de tipos de bilhete e respetivos preços (fixos por tipo) deve ser gerido pelo staff. | Staff | M | AS-06 | "managing ticket-related information" (*Technical Description*) | **Implementado** (`20-feat-staff-operations`, merged `main` no PR #21) |
| RF-020 | O passageiro autenticado deve poder adquirir bilhetes. | Passageiro | M | AS-23 | "Passengers should be able to acquire tickets and consult the tickets associated with their account." (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-021 | O pagamento é simulado por um gateway fictício com falhas configuráveis (para testes de falha). | Sistema | M | AS-05 | "handle communication failures without causing unintended effects, such as issuing the same ticket" (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-022 | Uma compra repetida por falha/reenvio de comunicação não pode emitir o mesmo bilhete mais do que uma vez. | Sistema | M | AS-18 | "such as issuing the same ticket, recording the same validation, or sending the same notification multiple times" (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-023 | Se o pagamento ou a emissão falharem, a operação deve ser compensada (saga), sem bilhete emitido sem pagamento nem pagamento sem bilhete. | Sistema | M | AS-18 | "Appropriate mechanisms for maintaining consistency when an operation involves multiple components." (*Communication and Integration*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-024 | O passageiro deve poder consultar os bilhetes da sua conta, com tipo, estado, viagens restantes e validade. | Passageiro | M | AS-23 | "consult the tickets associated with their account" (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, merged `main`) |
| RF-025 | Cada bilhete tem um dos estados COMPRADO, ATIVO, ESGOTADO, EXPIRADO, CANCELADO. | Sistema | M | AS-08 | "Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used." (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase` & `14-feat-ticket-validation`, merged `main`) |
| RF-026 | Viagem única e 10 viagens ficam ativas até ao uso, com prazo máximo de validade; os passes têm validade contada desde a 1.ª validação. | Sistema | M | AS-07 | "period of validity" (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase` & `14-feat-ticket-validation`, merged `main`) |

### 1.6 Validação de bilhetes

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-027 | O sistema deve validar um bilhete no momento de uso e determinar se é válido para a utilização pretendida. | Validador | M | AS-09 | "MetroIsJustABus must determine whether a ticket is valid for the attempted use and record successful validations." (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |
| RF-028 | Uma validação é aceite se o bilhete não estiver expirado/cancelado/esgotado, estiver dentro da janela de validade, restarem viagens e não existir validação anterior na mesma ocorrência diária. | Sistema | M | AS-09 | "Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used." (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |
| RF-029 | Cada validação aceite deve ser registada (bilhete, ocorrência diária, instante, resultado) e as rejeitadas devem indicar o motivo. | Sistema | M | AS-09 | "record successful validations" (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |
| RF-030 | Uma validação reenviada não pode ser registada duas vezes. | Sistema | M | AS-18 | "recording the same validation" (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |
| RF-031 | Uma validação aceite deve atualizar o estado do bilhete (consumir viagem, ativar passe, esgotar). | Sistema | M | AS-07, AS-08 | "Ticket validity may depend on ... previous validations" (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |
| RF-032 | Deve existir um simulador de validador que invoque a API de validação. | Validador | M | AS-23 | "Tickets must be validated when they are used." (*Technical Description*) | **Implementado** (`14-feat-ticket-validation`, merged `main`) |

### 1.7 Ocupação e capacidade

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-033 | O staff define a capacidade total de cada viagem planeada; não existe entidade veículo. | Staff | M | AS-10 | "monitoring the occupancy of scheduled trips and their available capacity" (*Technical Description*) | **Implementado** (`12-feat-trip-occupancy-and-capacity`, merged `main`) |
| RF-034 | A ocupação de uma ocorrência diária é o nº de validações aceites e só aumenta. | Sistema | M | AS-11 | "Passenger activity, including ticket validations, may affect the occupancy information associated with a trip." (*Technical Description*) | **Implementado** (`12-feat-trip-occupancy-and-capacity` & `14-feat-ticket-validation`, merged `main`) |
| RF-035 | A ocupação é atualizada a partir de eventos de validação (consistência eventual). | Sistema | M | AS-11 | idem | **Implementado** (`12-feat-trip-occupancy-and-capacity` & `14-feat-ticket-validation`, merged `main`) |
| RF-036 | Quando a ocupação atinge a capacidade, a viagem é sinalizada como cheia, sem bloquear validações. | Sistema | M | AS-11 | idem | **Implementado** (`12-feat-trip-occupancy-and-capacity`, merged `main`) |
| RF-037 | A capacidade/ocupação deve estar disponível ao staff e, quando apropriado, ao passageiro. | Staff, Passageiro | M | AS-24 | "Capacity information should be available to operational staff and, where appropriate, to passengers." (*Technical Description*) | **Implementado** (`12-feat-trip-occupancy-and-capacity`, merged `main`) |

### 1.8 Subscrições e notificações

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-038 | O passageiro pode subscrever uma linha, uma paragem ou uma viagem planeada recorrente. | Passageiro | M | AS-12 | "a passenger may be interested in a particular line, stop, or scheduled trip" (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-039 | Subscrição de uma ocorrência diária pontual. | Passageiro | C | AS-12 | idem | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-040 | O passageiro pode criar, listar e cancelar as suas subscrições. | Passageiro | M | AS-25 | "Passengers should be able to control their subscriptions and notification preferences." (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-041 | O passageiro pode definir preferências de notificação (canais e tipos de evento). | Passageiro | M | AS-25 | idem | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-042 | Ao ocorrer uma alteração relevante, o sistema determina os passageiros afetados e notifica-os. | Sistema | M | AS-25 | "MetroIsJustABus should determine which passengers are affected and notify them." (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-043 | Os eventos notificáveis são criação, atualização e resolução de disrupções e alterações de horário que afetem o alvo subscrito. | Sistema | M | AS-13 | "Changes made by operational staff may affect information already being used by passengers and may result in notifications being generated." (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-044 | Notificações por ocupação ALTA/CHEIA. | Sistema | C | AS-13 | idem | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-045 | Canais: in-app (obrigatório) e email simulado (SMTP de teste); sem push/SMS. | Sistema | M | AS-14 | "A notification capability implemented across an independent application boundary;" (*Application and Architecture*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-046 | O passageiro pode consultar as notificações recebidas in-app. | Passageiro | M | AS-14 | "Passengers should be able to control their subscriptions and notification preferences." (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |
| RF-047 | A entrega é at-least-once com deduplicação por (evento, passageiro, canal); retries limitados e dead-letter. | Sistema | M | AS-15 | "sending the same notification multiple times" (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`) |

### 1.9 Gestão operacional (staff)

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-048 | O staff gere linhas, paragens e a sequência de paragens de cada linha. | Staff | M | AS-02 | "maintaining network and schedule information" (*Technical Description*) | **Implementado** (`20-feat-staff-operations`, merged `main` no PR #21) |
| RF-049 | O staff gere horários, viagens planeadas e respetivas capacidades. | Staff | M | AS-03 | idem | **Implementado** (`12-feat-trip-occupancy-and-capacity` no PR #13 & `20-feat-staff-operations` no PR #21, merged `main`) |
| RF-050 | O staff gere o catálogo de bilhetes. | Staff | M | AS-06 | "managing ticket-related information" (*Technical Description*) | **Implementado** (`20-feat-staff-operations`, merged `main` no PR #21) |
| RF-051 | O staff regista e gere disrupções (ver 1.2). | Staff | M | AS-04 | "registering and managing disruptions" (*Technical Description*) | **Implementado** (`11-feat-disruption-management`, merged `main`; edição/melhorias em `20-feat-staff-operations`) |
| RF-052 | O staff consulta informação de utilização de bilhetes e atividade de validação (filtrável por período, linha, viagem, tipo). | Staff | M | AS-27 | "Operational staff should be able to obtain information about ticket usage and validation activity." (*Technical Description*) | **Implementado** (`20-feat-staff-operations`, merged `main` no PR #21) |
| RF-053 | As alterações do staff propagam-se à informação já usada pelos passageiros e podem gerar notificações. | Sistema | M | AS-13 | "Changes made by operational staff may affect information already being used by passengers" (*Technical Description*) | **Implementado** (`19-feat-notifications-and-subscriptions`, merged `main`; integração das operações do staff no PR #21) |

### 1.10 Histórico

| ID | Requisito | Ator | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RF-054 | O sistema distingue informação estável (rede) de informação com ciclo de vida (horários, viagens, disrupções, bilhetes, validações, subscrições, notificações). | Sistema | M | AS-27 | "Some information represents relatively stable aspects of the transport network, while schedules, trips, disruptions, tickets, validations, subscriptions, and notifications change over time." (*Technical Description*) | **Implementado** (`main` — entidades de rede separadas das entidades operacionais e transacionais) |
| RF-055 | O sistema mantém histórico de disrupções, validações, bilhetes e notificações, sem apagar dados passados por alterações posteriores. | Sistema | M | AS-27 | "Historical information may be relevant for understanding previous system activity and operation." (*Technical Description*) | **Implementado** (`25-feat-history-preservation` — histórico imutável de disrupções, snapshots de bilhetes, bloqueio de eliminação/mutação em `core`, `ticketing` e `notifications`) |
| RF-056 | O staff pode consultar o histórico de atividade (disrupções, validações). | Staff | S | AS-27 | idem | **Implementado** (`25-feat-history-preservation` — consulta staff RBAC de histórico de disrupções e validações em `core`, `ticketing` e UI `/staff/history`) |

---

## 2. Requisitos Não-Funcionais

| ID | Categoria | Requisito | Prio | AS | Fonte / Citação | Estado / Branch |
|---|---|---|---|---|---|---|
| RNF-001 | Escala | Dimensionamento piloto: ~1000 passageiros, ~100 utilizadores concorrentes, 20 linhas, 300 paragens, ~20 validações/s no pico. | M | AS-16 | "Teams are responsible for provisioning and configuring the infrastructure required to develop, deploy, and operate MetroIsJustABus." (*Deployment and Infrastructure*) | Pendente |
| RNF-002 | Desempenho | Consultas de rede/horários e validações devem responder em tempo adequado à escala piloto (limiares a definir na fase ARCH/PROD). | S | AS-26 | "The system should also support monitoring the occupancy" (*Technical Description*) | Pendente |
| RNF-003 | Disponibilidade | Disponibilidade alvo de 99% em produção. | M | AS-17 | "Temporary failures of individual parts of MetroIsJustABus should not unnecessarily make the entire system unavailable." (*Technical Description*) | Pendente |
| RNF-004 | Isolamento de falhas | A falha do serviço de Notificações não pode afetar consulta de rede/horários nem compra de bilhetes. | M | AS-17 | "a failure of the notification functionality should not prevent passengers from consulting lines, stops, and schedules" (*Technical Description*) | **Implementado** (`3-feat-network-line-and-stop-consultation`, `4-feat-ticket-purchase` & `19-feat-notifications-and-subscriptions`, merged `main`) |
| RNF-005 | Resiliência | Se o Core falhar, o validador rejeita validações e os eventos pendentes são reenviados após recuperação (outbox/fila). | M | AS-17 | "Handling of communication failures, timeouts, and temporary component unavailability;" (*Communication and Integration*) | **Implementado** (`14-feat-ticket-validation` & `19-feat-notifications-and-subscriptions`, merged `main`) |
| RNF-006 | Resiliência | Timeouts, retries e tratamento de indisponibilidade em todas as chamadas entre componentes. | M | AS-26 | idem | **Implementado** (`4-feat-ticket-purchase`, `14-feat-ticket-validation` & `19-feat-notifications-and-subscriptions`, merged `main`) |
| RNF-007 | Idempotência | Escritas críticas (compra, validação) exigem Idempotency-Key; eventos têm ID único com deduplicação no consumidor. | M | AS-18 | "Appropriate handling of retries and duplicate messages or operations;" (*Communication and Integration*) | **Implementado** (`4-feat-ticket-purchase`, `14-feat-ticket-validation` & `19-feat-notifications-and-subscriptions`, merged `main`) |
| RNF-008 | Consistência | Operações multi-componente usam saga com compensação e eventos via outbox; sem 2PC; consistência eventual aceite para ocupação e notificações. | M | AS-18 | "Appropriate mechanisms for maintaining consistency when an operation involves multiple components." (*Communication and Integration*) | **Implementado** (`4-feat-ticket-purchase`, `12-feat-trip-occupancy-and-capacity`, `14-feat-ticket-validation` & `19-feat-notifications-and-subscriptions`, merged `main`) |
| RNF-009 | Segurança | Autenticação, autorização por papel, passwords armazenadas com hash e comunicação protegida; segredos fora do código. | M | AS-26 | "Management of configuration, secrets, persistent data, networks, and service dependencies;" (*Deployment and Infrastructure*) | **Implementado** (`1-feat-account-creation`, `5-feat-login-logout` & `4-feat-ticket-purchase`, merged `main` — BCrypt cost 12, JWT 24h, revogação `/auth/me`, RBAC) |
| RNF-010 | Privacidade/RGPD | Minimização de dados pessoais; dados de passageiros acessíveis só ao próprio e ao staff autorizado. | S | AS-26 | "Passengers may create accounts" (*Technical Description*) | **Implementado** (`4-feat-ticket-purchase`, `5-feat-login-logout`, `16-feat-staff-login-and-register`, `19-feat-notifications-and-subscriptions`, `20-feat-staff-operations` & `25-feat-history-preservation`, merged `main`) |
| RNF-011 | Observabilidade | Logs estruturados, identificador de correlação entre componentes, métricas e health checks de cada serviço. | S | AS-26 | "Mechanisms for validating deployments and recovering from unsuccessful deployments." (*Deployment and Infrastructure*) | **Parcial** (`main` — health checks e `X-Correlation-ID` ativos; métricas e logs completos pendentes) |
| RNF-012 | Usabilidade | Web app clara e utilizável em dispositivos móveis e desktop; acessibilidade básica. | S | AS-26 | "A passenger-facing web application;" (*Application and Architecture*) | **Implementado** (`1-feat-account-creation`, `3-feat-network-line-and-stop-consultation`, `5-feat-login-logout`, `4-feat-ticket-purchase`, merged `main`) |
| RNF-013 | Interoperabilidade | Interfaces explícitas e versionadas (APIs síncronas e eventos assíncronos) com contratos documentados; formatos justificados. | M | AS-26 | "Explicitly defined interfaces and data exchanged between components;" (*Communication and Integration*) | **Implementado** (`main` — APIs REST `/api/v1/*` e contratos de eventos assíncronos via RabbitMQ) |
| RNF-014 | Manutenibilidade | Componentes independentemente implantáveis, com BD própria por serviço e baixo acoplamento; qualidade verificada por análise estática. | M | AS-01 | "independently deployable supporting components or services" (*Application and Architecture*) | **Implementado** (`4-feat-ticket-purchase` & `19-feat-notifications-and-subscriptions`, merged `main` — `core_db`, `ticketing_db` e `notifications_db` isoladas, Checkstyle/PMD/ESLint) |
| RNF-015 | Persistência | Dados persistentes preservados em reinícios e em novas versões. | M | AS-27 | "persistent data" (*Deployment and Infrastructure*) | **Implementado** (`1-feat-account-creation`, `3-feat-network-line-and-stop-consultation`, `4-feat-ticket-purchase` & `19-feat-notifications-and-subscriptions`, merged `main` — PostgreSQL `core_db`, `ticketing_db` e `notifications_db` com Flyway) |

---

## 3. Restrições de Projeto / Processo

| ID | Restrição | Fonte / Citação |
|---|---|---|
| RP-001 | Sistema distribuído multi-componente; um único backend monolítico não satisfaz o requisito. | "A single backend application providing all system functionality through a REST API does not satisfy the distributed system requirement." (*Application and Architecture*) |
| RP-002 | Mínimo: web app de passageiro, backend core, um ou mais serviços de suporte independentes, notificações em fronteira independente e APIs/mensagens/eventos entre componentes. | "A core backend responsible for the main MetroIsJustABus information and functionality;" (*Application and Architecture*) |
| RP-003 | A decomposição é decisão da equipa e deve ser justificada: mínimo de 3 unidades (Core, Bilhética/Validação, Notificações). | "Teams must define and justify the responsibilities and boundaries of the different components" (*Application and Architecture*) [AS-01] |
| RP-004 | Comunicação síncrona por APIs e assíncrona/por eventos; mecanismos, protocolos e formatos justificados. | "Teams must justify the selection of communication mechanisms, protocols, and data formats." (*Communication and Integration*) |
| RP-005 | Testes unitários automatizados. | "Automated unit tests;" (*Testing and Verification*) |
| RP-006 | Testes de integração automatizados. | "Automated integration tests;" (*Testing and Verification*) |
| RP-007 | Testes de sistema/end-to-end automatizados. | "Automated system/end-to-end tests;" (*Testing and Verification*) |
| RP-008 | Verificação das interfaces e interações entre componentes implantados independentemente. | "Verification of interfaces and interactions between independently deployed components;" (*Testing and Verification*) |
| RP-009 | Análise estática e de qualidade de código automatizadas. | "Automated code quality and static analysis;" (*Testing and Verification*) |
| RP-010 | Testes de cenários de falha e recuperação. | "Tests covering relevant failure and recovery scenarios;" (*Testing and Verification*) |
| RP-011 | Técnicas de verificação adicionais adequadas aos requisitos. | "Additional verification techniques appropriate to the identified functional and non-functional requirements." (*Testing and Verification*) |
| RP-012 | Pipeline CI/CDE/CD (Continuous Integration, Continuous Development e Continuous Deployment) com build e testes automáticos. | "Automated building and testing;" (*CI/CDE/CD*) |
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
| RP-030 | Produzir evidência do uso de IA: tarefas delegadas, intervenção humana, validação, falhas/retrabalho e efeito no processo. | "The development process must produce sufficient evidence to evaluate the use of LLMs and agents" (*AI-Assisted and Agentic Engineering*) [AS-20] |

---

## 4. Rastreabilidade

Cada RF, RNF e RP tem a coluna "Fonte / Citação" com excerto literal do enunciado e a secção de origem; a coluna "AS" liga ao registo da Secção 5. Matriz resumida enunciado → requisitos:

| Secção do enunciado | Requisitos |
|---|---|
| *Technical Description* | RF-001…RF-058, RNF-002…RNF-005, RNF-010, RNF-015 |
| *Application and Architecture* | RF-012, RNF-014, RP-001…RP-003 |
| *Communication and Integration* | RF-023, RNF-005…RNF-008, RNF-013, RP-004 |
| *Testing and Verification* | RP-005…RP-011 |
| *CI/CDE/CD* | RP-012…RP-018 |
| *Deployment and Infrastructure* | RNF-001, RNF-009, RNF-011, RP-019…RP-027 |
| *AI-Assisted and Agentic Engineering* | RP-028…RP-030 |

---

## 5. Decisões e pressupostos

Os IDs `AS-01` a `AS-31` são sequenciais e usados no documento para identificar decisões, pressupostos adotados e ambiguidades por esclarecer. As decisões confirmadas distinguem-se dos pressupostos inferidos e das interpretações provisórias.

### 5.1 Decisões confirmadas

| ID | Decisão | Justificação |
|---|---|---|
| AS-01 | Notificações é uma fronteira independente; o terceiro serviço é Bilhética/Validação. Mínimo de três unidades: Core, Bilhética/Validação e Notificações. | Cumpre o mínimo distribuído e isola domínios com ciclos de vida e falhas distintos. |
| AS-02 | Staff usa a mesma web app, numa secção protegida por RBAC; não existe uma aplicação de backoffice separada. | Reduz complexidade; o enunciado exige uma web app de passageiro. |
| AS-03 | O modelo segue a hierarquia Horário → Viagem planeada → Ocorrência diária. | Permite associar disrupções, validações e ocupação a uma data. |
| AS-04 | As disrupções são registadas manualmente pelo staff; não há dependência de GPS nem de localização em tempo real. | O enunciado não prevê posicionamento. |
| AS-05 | O pagamento é simulado por um gateway fictício com falhas configuráveis. | Permite testar falhas sem integrar pagamentos reais, que não são especificados. |
| AS-06 | Existem quatro tipos de bilhete; o staff gere o catálogo e cada tipo tem preço fixo. | Cobre as dimensões de preço, validade e número de viagens indicadas no enunciado. |
| AS-07 | Bilhetes de viagem única e de 10 viagens ficam ativos até ao uso, com prazo máximo; passes contam a validade desde a primeira validação. | Dá semântica ao período de validade. |
| AS-08 | Os estados dos bilhetes são COMPRADO, ATIVO, ESGOTADO, EXPIRADO e CANCELADO. | Define o estado usado nas regras de validade. |
| AS-09 | A validação é aceite se o bilhete estiver válido, dentro da janela aplicável, tiver viagens disponíveis e não tiver sido usado anteriormente na mesma ocorrência diária. | Concretiza as regras de estado, tempo e validações anteriores. |
| AS-10 | O staff define a capacidade total de cada viagem planeada; não existe uma entidade veículo. | O enunciado refere a capacidade da viagem, não a frota. |
| AS-11 | A ocupação é o número de validações aceites numa ocorrência diária; só aumenta e, ao atingir a capacidade, assinala a viagem como cheia sem bloquear validações. | A ocupação deriva das validações. |
| AS-12 | As subscrições podem visar uma linha, uma paragem ou uma viagem planeada recorrente; subscrever uma ocorrência pontual é opcional (Could). | Usa os alvos indicados no enunciado e limita a funcionalidade opcional. |
| AS-13 | Os eventos notificáveis incluem criação, atualização e resolução de disrupções e alterações de horário; notificações de ocupação são opcionais (Could). | Abrange alterações relevantes sem tornar obrigatórias notificações de ocupação. |
| AS-14 | Os canais são in-app (obrigatório) e email simulado; não são incluídos push nem SMS. | Mantém a entrega simples e testável. |
| AS-15 | A entrega de notificações é at-least-once, com deduplicação por evento, passageiro e canal, tentativas limitadas e dead-letter. | Evita notificações perdidas ou duplicadas sem ocultar falhas permanentes. |
| AS-16 | A escala de referência do piloto é ~1000 passageiros, ~100 utilizadores concorrentes, 20 linhas, 300 paragens e ~20 validações/s no pico. | Fornece uma base de dimensionamento. |
| AS-17 | A disponibilidade alvo em produção é 99%; falhas de Notificações não afetam consulta/compra e, se o Core falhar, o validador rejeita pedidos e os eventos pendentes são reenviados após recuperação. | Concretiza os objetivos de disponibilidade e isolamento de falhas. |
| AS-18 | Escritas críticas usam Idempotency-Key; eventos têm ID único e deduplicação no consumidor; operações distribuídas usam saga com compensação, sem 2PC. | Evita duplicações e define como manter consistência entre componentes. |
| AS-31 | O sistema disponibiliza fluxos explícitos de início de sessão (login) e encerramento de sessão (logout) para passageiro e staff na web app. | Embora o enunciado não mencione login/logout literalmente, a gestão de sessão é necessária para consultar bilhetes associados à conta e aceder à área restrita de staff. |
| AS-32 | No registo de conta, a resposta a email duplicado (HTTP 409) é formulada de modo a mitigar enumeração de utilizadores (OWASP), orientando para início de sessão; as mensagens de erro são consumidas dinamicamente pelo frontend (SSOT). | Equilibra usabilidade e segurança (OWASP Authentication Cheat Sheet) sem expor confirmação categórica da base de dados, garantindo desacoplamento na UI. |

### 5.2 Pressupostos adotados

| ID | Pressuposto | Requisitos relacionados |
|---|---|---|
| AS-19 | A consulta da rede e dos horários não exige conta; compra, consulta de bilhetes e subscrições exigem autenticação. | RF-012, RF-015, RF-016, RF-057, RF-058 |
| AS-20 | O uso de IA acompanha as atividades do projeto previstas no enunciado; a recolha de evidências é tratada separadamente. | RP-028…RP-030 |
| AS-21 | A rede (linhas e paragens) é relativamente estável; os horários podem variar por dia da semana ou condições operacionais. | RF-001…RF-005 |
| AS-22 | As disrupções têm âmbito, tipo, período e estado; as que estão ativas refletem-se na informação apresentada ao passageiro. | RF-009, RF-011, RF-013 |
| AS-23 | Não são incluídos reembolsos nem transferência de bilhetes, por não serem pedidos no enunciado. | RF-020, RF-024, RF-032 |
| AS-24 | A ocupação é visível ao staff e, quando apropriado, ao passageiro. | RF-014, RF-037 |
| AS-25 | O passageiro gere as próprias subscrições e preferências; o serviço de Notificações determina quem é afetado por cada evento. | RF-040…RF-042, RF-046 |
| AS-26 | Os requisitos mínimos de desempenho, segurança, privacidade, observabilidade, usabilidade e interoperabilidade são dimensionados para o piloto. | RNF-002, RNF-006, RNF-009…RNF-013 |
| AS-27 | O staff consulta utilização e validações; o histórico é preservado e os dados são persistentes. | RF-052, RF-054…RF-056, RNF-015 |

### 5.3 Ambiguidades e interpretações provisórias

| ID | Observação | Tratamento |
|---|---|---|
| AS-28 | O enunciado exige notificações numa "independent application boundary", mas também refere um serviço de suporte genérico. | Notificações é o serviço de suporte obrigatório; Bilhética/Validação é o terceiro serviço. |
| AS-29 | O enunciado não define o significado de "where appropriate" para mostrar ocupação ao passageiro. | A apresentação ao passageiro é Should (RF-014). |
| AS-30 | O enunciado não define que serviço é responsável pelas subscrições. | As subscrições pertencem ao serviço de Notificações. |

---

## 6. Decomposição do Sistema (proposta inicial, a justificar na fase ARCH)

### 6.1 Diagrama

```mermaid
flowchart LR
    subgraph USERS["Utilizadores e simuladores"]
        direction TB
        P["Passageiro"]
        S["Staff"]
        VAL["Simulador de validador"]
    end

    subgraph APP["Aplicação"]
        WEB["Web App<br/>Passageiro + secção Staff (RBAC)"]
    end

    subgraph SERVICES["Serviços de negócio — implantáveis independentemente"]
        direction TB
        CORE["Core<br/>Rede, horários, disrupções,<br/>contas/autenticação e ocupação"]
        TKT["Ticketing<br/>Compra, bilhetes e validações"]
        NOTIF["Notificações<br/>Subscrições, preferências e entrega"]
    end

    subgraph SUPPORT["Mensagens, dados e integrações"]
        direction TB
        BROKER[("Message Broker")]
        DB1[("BD Core")]
        DB2[("BD Ticketing")]
        DB3[("BD Notificações")]
        PAY["Simulador de pagamento"]
        SMTP["SMTP de teste"]
        OBS["Observabilidade"]
    end

    P --> WEB
    S --> WEB
    WEB -->|REST| CORE
    WEB -->|REST| TKT
    WEB -->|REST| NOTIF
    VAL -->|REST| TKT
    TKT -->|Identidade e viagem| CORE
    TKT -->|Pagamento| PAY
    CORE -->|Eventos via outbox| BROKER
    TKT -->|Eventos via outbox| BROKER
    BROKER -->|Disrupções e horários| NOTIF
    BROKER -->|ValidationAccepted| CORE
    NOTIF -->|Email| SMTP
    CORE --> DB1
    TKT --> DB2
    NOTIF --> DB3
    OBS -.-> CORE
    OBS -.-> TKT
    OBS -.-> NOTIF

    classDef web fill:#dbeafe,stroke:#2563eb,stroke-width:3px,color:#111827
    classDef core fill:#dcfce7,stroke:#16a34a,stroke-width:3px,color:#111827
    classDef ticketing fill:#fef3c7,stroke:#d97706,stroke-width:3px,color:#111827
    classDef notifications fill:#f3e8ff,stroke:#9333ea,stroke-width:3px,color:#111827
    classDef supporting fill:#f3f4f6,stroke:#6b7280,color:#111827

    class WEB web
    class CORE core
    class TKT ticketing
    class NOTIF notifications
    class P,S,VAL,BROKER,DB1,DB2,DB3,PAY,SMTP,OBS supporting
```

**Legenda:** Web App (azul) · Core (verde) · Ticketing (amarelo) · Notificações (roxo). Os restantes elementos são atores, integrações ou infraestrutura de suporte.

### 6.2 Responsabilidades

| Componente | Responsabilidades | Requisitos principais |
|---|---|---|
| Web App | UI passageiro (consulta, conta, bilhetes, subscrições, notificações) e secção staff protegida por RBAC. | RF-012…RF-017, RF-024, RF-040, RF-046, RF-048…RF-052, RF-057, RF-058 |
| Core Service | Rede, horários, viagens, ocorrências, disrupções, contas/auth, capacidade e ocupação; publica eventos de disrupção/horário. | RF-001…RF-011, RF-015…RF-017, RF-033…RF-037, RF-043, RF-048…RF-051, RF-053, RF-057, RF-058 |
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
| Isolamento de falhas (2-004) | | ● | ● | ● |
| Resiliência (2-005) | | ● | ● | ● |
| Resiliência (2-006) | | ● | ● | ● |
| Idempotência (2-007) | | ● | ● | ● |
| Consistência (2-008) | | ● | ● | ● |

● responsável · ○ participa
