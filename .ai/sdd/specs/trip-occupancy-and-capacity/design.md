# Desenho técnico — RF-033

## Operação

`PUT /api/v1/lines/{lineId}/schedules/{scheduleId}/planned-trips/{plannedTripId}/capacity`

- Entrada JSON `{"capacity":48}`. Aceitar um token JSON inteiro entre 1 e 2147483647. Validar no DTO e confinar a validação de formato ao novo contrato.
- Resposta `200` com `{"plannedTripId":"<uuid>","capacity":48}`.
- Erros no formato `{"error":{"code":"…","message":"…"}}`. Usar `400 VALIDATION_ERROR` para entrada inválida, `401` pelos mecanismos de autenticação atuais, `403 FORBIDDEN` para um papel insuficiente e `404 PLANNED_TRIP_NOT_FOUND` quando a tripla de IDs não existe.

## Fluxo

1. O gateway encaminha o pedido pelo encaminhamento atual de linhas.
2. O filtro JWT resolve o papel da conta na base de dados. O matcher do PUT exige staff antes do matcher público de linhas.
3. O Core valida os UUID e o corpo. O serviço transacional atualiza exclusivamente a capacidade e a data de alteração, filtrando pelo ID da viagem, do horário e da linha. Um pedido com o mesmo valor é um sucesso sem escrita. A API admite horários inativos.
4. No ecrã atual de horários, o staff vê a edição junto à viagem. O cliente valida com Zod, envia o JWT da sessão e invalida as consultas de horários da linha após confirmação. Um erro mantém o valor guardado e apresenta uma mensagem acessível.

O esquema contém `planned_trips.capacity INTEGER NOT NULL DEFAULT 0`. O incremento usa essa coluna e a semântica atual das consultas públicas. O ambiente de testes prepara a conta e a viagem em volumes descartáveis.

## RF-034 — Ocorrência diária e contagem

O Core representa cada ocorrência em `trip_occurrences`, com UUID próprio e chave única sobre `(planned_trip_id, service_date)`. A data é a data local de início planeado. O chamador escolhe a data e a viagem, incluindo as exceções de calendário. Uma validação associa-se ao UUID da ocorrência mesmo quando chega depois da meia-noite.

A migração V16 acrescenta `trip_occurrences` e `trip_occupancy_validations`. Cada registo de ocupação tem como chave primária o UUID da validação aceite, com um índice por ocorrência. As chaves estrangeiras impedem eliminação em cascata. A tabela existente `daily_occurrences` e o respetivo contrato de consulta continuam a representar tempos de passagem planeados por paragem. A migração é aditiva e preserva os dados existentes.

O serviço interno resolve ou cria a ocorrência com uma inserção idempotente. A operação de registo usa a unicidade do ID da validação em PostgreSQL. Uma repetição na mesma ocorrência devolve sucesso sem outra escrita. Um conflito de identidade é rejeitado. A consulta conta os registos aceites por ocorrência e distingue zero de uma ocorrência desconhecida.

O RF-034 usa fixtures de validações aceites para exercitar o serviço. O consumidor de eventos do RF-035 chamará a operação de registo. O veredito sobre a validade do bilhete e os dados do passageiro pertencem ao Ticketing.

## RF-035 — Outbox, RabbitMQ e ocupação

O Ticketing publica JSON persistente no exchange topic `ticketing.validation.events` com a routing key `validation.accepted`. A versão 1 tem `schemaVersion`, `validationId` e `occurrenceId`. O `messageId` AMQP é o UUID da validação. O cabeçalho `X-Correlation-ID` é preservado quando fornecido.

A migração V4 do Ticketing acrescenta `validation_event_outbox`. A operação de registo exige uma transação ativa e usa o UUID da validação como chave única. O worker usa `FOR UPDATE SKIP LOCKED` e espera pela confirmação do RabbitMQ. Uma confirmação negativa, devolução ou timeout reagenda a linha para cinco segundos depois. Uma reentrega usa o mesmo identificador.

O Core declara a fila quorum `core.occupancy.validation-accepted`, o exchange de mensagens mortas `core.occupancy.dlx` e a fila durável `core.occupancy.validation-accepted.dlq`. A fila de consumo usa dead-lettering pelo menos uma vez com `reject-publish`. O consumidor confirma apenas depois de `TripOccupancyService.recordAcceptedValidation` terminar, inclusive com uma repetição sem escrita. Ocorrências desconhecidas, versões inválidas ou conflitos seguem imediatamente para a DLQ. Falhas transitórias têm três tentativas, separadas por 500 ms e 1 s. A recuperação manual publica novamente com os IDs originais e só confirma a mensagem da DLQ após confirmação da nova publicação.

O Compose ativa cada integração com as credenciais RabbitMQ já configuradas. Os testes que não exercitam eventos mantêm os componentes de mensageria desativados. No PR #15, a aceitação de um bilhete grava o evento na outbox na mesma transação que regista a validação e atualiza o bilhete. O Core reutiliza a persistência do RF-034.

O Ticketing resolve a ocorrência com `PUT /api/v1/trip-occurrences/{plannedTripId}/{serviceDate}`, diretamente na rede interna. O Core exige um JWT de staff e devolve HTTP 200 com `occurrenceId`, `plannedTripId` e `serviceDate`. A chave viagem/data torna o pedido idempotente. A data ISO identifica a partida, incluindo validações depois da meia-noite. O Core devolve `VALIDATION_ERROR` para uma entrada inválida e `PLANNED_TRIP_NOT_FOUND` para uma viagem desconhecida.

## RF-036 — Estado de ocupação

O `TripOccupancyService.getOccupancyStatus(occurrenceId)` lê a capacidade atual da viagem planeada e conta as validações aceites da ocorrência na mesma consulta PostgreSQL. O resultado interno `TripOccupancyStatus` inclui o UUID da ocorrência, a capacidade e a ocupação. O método `full()` aplica `capacity > 0 && occupancy >= capacity`.

A consulta `getOccupancy` usa a mesma leitura. Um ID desconhecido devolve `TRIP_OCCURRENCE_NOT_FOUND`. O estado é calculado na leitura e usa o esquema atual. O consumidor do RF-035 grava validações independentemente da sinalização. A publicação de um contrato externo de consulta fica para o RF-037.

## RF-037 — Leitura por data e perfil

- Rota pública `GET /api/v1/lines/{lineId}/trip-occupancy?serviceDate=YYYY-MM-DD`. Rota de staff `GET /api/v1/lines/{lineId}/staff/trip-occupancy?serviceDate=YYYY-MM-DD`, protegida por papel antes do matcher público.
- Ambas devolvem `serviceDate` e `trips`. Cada viagem inclui `plannedTripId`, `capacity`, `availableSeats` e `full`. A vista de staff acrescenta `occupancy`. Os valores indisponíveis usam `null`. A resposta aplica `Cache-Control: no-store`.
- A consulta agrupa viagens ativas por linha e lê ocorrências pela data, reutilizando a regra de cheio do RF-036. Quando há dados suficientes, os lugares são limitados a um mínimo de zero. A consulta nunca materializa ocorrências.
- O cliente usa um seletor de data no ecrã existente, com hoje em Lisboa por defeito. TanStack Query separa as leituras por linha, data e audiência. A edição de capacidade invalida também a leitura e o botão de atualização permite observar a ocupação após o processamento de um evento.
