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
