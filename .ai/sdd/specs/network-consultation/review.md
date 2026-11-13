# Specification Validation & Review: Network Line and Stop Consultation

**Feature Name:** Network Line and Stop Consultation  
**Directory:** `.ai/sdd/specs/network-consultation/review.md`  
**SDLC Phase:** PL6 — Part 5: Specification Validation and AI Review  
**Status:** Initial Review (Draft for Team Review)

---

## 1. Tabela de Conclusões Substantivas

| Conclusão | Identificado por (IA/Humano) | Decisão (accept/reject/defer) | Justificação |
|---|---|---|---|
| **Falta de esquema de base de dados para horários.** Os horários (schedules) e viagens planeadas (planned_trips) referenciados em RF-004, RF-005, RF-006 e REQ-NET-08, REQ-NET-09, REQ-NET-10 não estão definidos no design.md §2.1, impedindo a implementação dos endpoints correspondentes. | IA Assistant | **Accept** | É necessário adicionar as tabelas `schedules` e `planned_trips` ao schema do Flyway e atualizar o modelo de entidades em design.md §2.2 e §2.3 para permitir a consulta de horários como especificado em RF-004. |
| **Inconsistência entre requisitos e design: falta de endpoints de horários.** Os requisitos REQ-NET-08, REQ-NET-09 e REQ-NET-10 exigem endpoints para consulta de horários, mas design.md §3 não define os contratos REST para `/api/v1/lines/{lineId}/schedules` ou `/api/v1/lines/{lineId}/trips`. | IA Assistant | **Accept** | Adicionar os contratos REST completos em design.md §3, incluindo exemplos de request/response para os endpoints de horários, alinhados com RF-004 e REQ-NET-08. |
| **Cenários Gherkin incompletos para horários.** A especificação inclui 6 cenários para linhas e paragens, mas falta cobertura para os requisitos de horários (REQ-NET-08, REQ-NET-09, REQ-NET-10). | IA Assistant | **Accept** | Adicionar pelo menos 3 cenários Gherkin em requirements.md §6 para validar a consulta de horários por linha, viagens planeadas com horários esperados, e filtragem por dia da semana. |
| **Endpoint the horarios de linhas** considerado como fora de scope | Humano | **Rejeitado** | Faz parte dos requisitos

---

## 2. Matriz de Rastreabilidade Completa

| Origem no Enunciado | ID do Requisito | Elemento de Design | ID da Tarefa | Critério Observável |
|---|---|---|---|---|
| Project Statement (p. 7) Technical Description: "Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips." | **REQ-NET-01** | design.md §1, §2.1 (tabela lines), §2.2 (entidade Line), §3 (GET /api/v1/lines) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-04, TASK-NET-05, TASK-NET-06 | Unauthenticated passenger sends GET /api/v1/lines and receives HTTP 200 with array of LineDto |
| Project Statement (p. 7) Technical Description: "A line defines an ordered sequence of stops." | **REQ-NET-02** | design.md §2.1 (tabela lines), §2.2 (entidade Line), §3 (GET /api/v1/lines/{lineId}) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Unauthenticated passenger sends GET /api/v1/lines/{lineId} and receives HTTP 200 with LineDetailDto containing ordered stops |
| Project Statement (p. 7) Technical Description: "schedules, which define the trips planned for each line and the expected times at which those trips serve each stop" | **REQ-NET-03** | design.md §2.1 (line_stop_sequence), §2.2 (LineStopSequence), §3 (LineDetailDto.stopIds) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Line response includes stopIds array maintaining the correct order as defined by staff |
| REQ/REQUISITOS.md RF-002: O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem | **REQ-NET-04** | design.md §2.1 (tabela stops), §2.2 (entidade Stop), §3 (GET /api/v1/stops) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Unauthenticated passenger sends GET /api/v1/stops and receives HTTP 200 with array of StopDto |
| REQ/REQUISITOS.md RF-002: O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem | **REQ-NET-05** | design.md §2.1 (tabela stops), §2.2 (entidade Stop), §3 (GET /api/v1/stops/{stopId}) | TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Unauthenticated passenger sends GET /api/v1/stops/{stopId} and receives HTTP 200 with StopDetailDto containing lineIds |
| REQ/REQUISITOS.md RF-002: O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem | **REQ-NET-06** | design.md §2.1 (line_stop_sequence), §2.2 (LineStopSequence), §3 (StopDto.lineIds) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Stop response includes lineIds array listing all lines that serve the stop |
| REQ/REQUISITOS.md RF-003: Cada linha deve definir uma sequência ordenada de paragens | **REQ-NET-07** | design.md §2.1 (line_stop_sequence.sequence_order), §2.2 (LineStopSequence.sequenceOrder), §3 (ordered stops) | TASK-NET-01, TASK-NET-02, TASK-NET-03, TASK-NET-05, TASK-NET-06 | Database maintains and API returns stops in the exact order defined by staff via sequence_order column |
| REQ/REQUISITOS.md RF-004: O sistema deve permitir consultar os horários e as viagens planeadas de cada linha, com as horas esperadas em cada paragem | **REQ-NET-08** | design.md §3 (needs schedules endpoint) | TASK-NET-11, TASK-NET-12, TASK-NET-13, TASK-NET-14, TASK-NET-15, TASK-NET-16 | System provides GET /api/v1/lines/{lineId}/schedules returning HTTP 200 with ScheduleDto array |
| REQ/REQUISITOS.md RF-004: O sistema deve permitir consultar os horários e as viagens planeadas de cada linha, com as horas esperadas em cada paragem | **REQ-NET-09** | design.md §3 (needs planned trips endpoint) | TASK-NET-11, TASK-NET-12, TASK-NET-13, TASK-NET-14, TASK-NET-15, TASK-NET-16 | System provides endpoint returning planned trips with expected times at each stop |
| REQ/REQUISITOS.md RF-005: Os horários devem poder variar por dia da semana ou outras condições operacionais | **REQ-NET-10** | design.md §2.1 (needs schedules.day_of_week), §3 (filter by day/condition) | TASK-NET-11, TASK-NET-12, TASK-NET-13, TASK-NET-14, TASK-NET-15, TASK-NET-16 | Schedules can be filtered by day of week and operational conditions |

---

## 3. Desafio de Testabilidade

**Requisito Selecionado:** **REQ-NET-05** (The system shall provide an endpoint to retrieve a specific stop by its identifier)

**Cenário 1: Recuperação de paragem existente com sucesso**
```gherkin
Cenário: Recuperar paragem existente pelo identificador
  Dado que uma paragem existe com id "550e8400-e29b-41d4-a716-446655440000"
  Quando um visitante envia um pedido GET para "/api/v1/stops/550e8400-e29b-41d4-a716-446655440000"
  Então o código de estado da resposta é 200
  E o corpo da resposta contém um objeto stop com id "550e8400-e29b-41d4-a716-446655440000"
```

**Cenário 2: Paragem não existente retorna 404**
```gherkin
Cenário: Recuperar paragem não existente pelo identificador
  Dado que não existe nenhuma paragem com id "00000000-0000-0000-0000-000000000000"
  Quando um visitante envia um pedido GET para "/api/v1/stops/00000000-0000-0000-0000-000000000000"
  Então o código de estado da resposta é 404
  E o corpo da resposta contém o código de erro "STOP_NOT_FOUND"
```

**Cenário 3: Paragem recuperada contém todos os campos obrigatórios**
```gherkin
Cenário: Paragem recuperada inclui todos os dados obrigatórios
  Dado que uma paragem existe com id "550e8400-e29b-41d4-a716-446655440000", nome "Estação Central", localização e servida pelas linhas ["linha-1"]
  Quando um visitante envia um pedido GET para "/api/v1/stops/550e8400-e29b-41d4-a716-446655440000"
  Então o código de estado da resposta é 200
  E o corpo da resposta contém os campos "id", "name", "location" e "lineIds"
```
