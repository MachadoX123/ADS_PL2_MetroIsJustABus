# Validação — Ocupação e capacidade

## Âmbito

Incrementos RF-033 a RF-037. As evidências seguintes são registadas por tarefa e cenário, com os comandos executados e os resultados observados.

| Cenário | Tarefa | Identificador do teste | Resultado |
| --- | --- | --- | --- |
| CAP-S1, CAP-S7 | CAP-T2 | `updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule` | Passou |
| CAP-S2 | CAP-T2 | `updateCapacity_inactiveScheduleAndRepeatedValue_updatesOnce` | Passou |
| CAP-S3 | CAP-T2 | `updateCapacity_missingInvalidOrPassengerSession_keepsStoredValue` | Passou |
| CAP-S4 | CAP-T2 | `updateCapacity_invalidBody_returnsBadRequestWithoutWriting` | Passou, 10 entradas |
| CAP-S4 | CAP-T2 | `updateCapacity_invalidUuid_returnsBadRequestWithoutWriting` | Passou |
| CAP-S5 | CAP-T2 | `updateCapacity_wrongLineScheduleOrTrip_returnsNotFoundWithoutWriting` | Passou |
| CAP-S6 | CAP-T3 | `saveCapacity_staffSubmitsCapacity_preventsDuplicateAndRefreshesSchedule` | Passou |
| CAP-S6 | CAP-T3 | `saveCapacity_invalidInputOrRejectedRequest_preservesDisplayedCapacity` | Passou |
| CAP-S7 | CAP-T3 | `render_nonStaff_hidesCapacityEditor` | Passou para visitante e passageiro |
| CAP-S1, CAP-S6, CAP-S7 | CAP-T4 | `editCapacity_staffAndPassengerOnRealStack_enforcesRoleAndPersistsAfterReload` | Passou no Chromium contra PostgreSQL e Nginx |
| OCC-S1 | CAP-T6 | `getOccupancy_distinctAcceptedValidations_increasesFromZeroToTwo` | Passou em PostgreSQL |
| OCC-S2 | CAP-T6 | `resolveOrCreateOccurrence_tripCrossingMidnight_keepsTheExplicitDepartureDate` | Passou em PostgreSQL |
| OCC-S3 | CAP-T6 | `recordAcceptedValidation_replayOrConflictingOccurrence_preservesBothCounts` | Passou em PostgreSQL |
| OCC-S4 | CAP-T6 | `resolveOrRecordOrRead_unknownIds_rejectsWithoutCreatingRecords` | Passou em PostgreSQL |
| OCC-S5 | CAP-T6 | `resolveAndRecord_concurrentRequests_deduplicatesOccurrencesAndValidations` | Passou em PostgreSQL |
| OCC-S6 | CAP-T6 | `migration_freshPostgres_appliesV17AndValidatesHistory` | Passou em PostgreSQL |
| OCC-S6 | CAP-T6 | `migration_upgradeFromV15_preservesCapacityAndPlannedStopTimes` | Passou em PostgreSQL |
| OCC-S7 | CAP-T6 | `getOccupancy_capacityChangeOrParentDeletion_preservesRecordedValidation` | Passou em PostgreSQL |
| EVT-S1, EVT-S3 | CAP-T8 | `consume_distinctValidationsAndDuplicate_countsEachValidationOnce` | Passou |
| EVT-S2 | CAP-T8 | `stageAcceptedValidation_callerRollsBackOrIsMissingTransaction_preservesAtomicity` | Passou |
| EVT-S2 | CAP-T8 | `stageAcceptedValidation_repetitionOrDifferentOccurrence_keepsFirstEvent` | Passou |
| EVT-S2 | CAP-T8 | `publishPending_unroutableMessage_retainsItUntilRoutedAndConfirmed` | Passou |
| EVT-S2 | CAP-T8 | `publishPending_brokerUnavailable_deliversAfterRecovery` | Passou |
| EVT-S4 | CAP-T8 | `consume_transientFailure_retriesAndCommits` | Passou |
| EVT-S4 | CAP-T8 | `consume_malformedUnsupportedOrConflictingEvents_deadLettersWithoutCounting` | Passou |
| EVT-S4, EVT-S5 | CAP-T8 | `consume_persistentFailure_deadLettersAndAcceptsReplayAfterRecovery` | Passou |
| EVT-S5 | CAP-T8 | `consume_listenerUnavailable_keepsEventUntilListenerRestarts` | Passou |
| EVT-S1 | CAP-T8 | `rf035-occupancy-from-outbox.sh` | Passou no Compose |
| FULL-S1 | CAP-T10 | `getOccupancyStatus_atConfiguredLimit_reportsFull` | Passou em PostgreSQL |
| FULL-S1 | CAP-T10 | `getOccupancyStatus_belowAndAboveCapacity_reportsTheCurrentState` | Passou em PostgreSQL |
| FULL-S2 | CAP-T10 | `getOccupancyStatus_unconfiguredCapacityWithValidations_doesNotReportFull` | Passou em PostgreSQL |
| FULL-S3 | CAP-T10 | `getOccupancyStatus_capacityRaisedAndLowered_recalculatesWithoutChangingOccupancy` | Passou em PostgreSQL |
| FULL-S4 | CAP-T10 | `getOccupancyStatus_sameTripOnDifferentDates_reportsFullIndependently` | Passou em PostgreSQL |
| FULL-S5 | CAP-T10 | `getOccupancyStatus_unknownOccurrence_returnsNotFound` | Passou em PostgreSQL |
| FULL-S6 | CAP-T10 | `consume_whenOccurrenceBecomesFull_recordsFurtherDistinctValidations` | Passou em RabbitMQ e PostgreSQL |
| VIS-S1 | CAP-T12 | `readPublic_currentOrFutureFullOccurrence_returnsOnlyAvailability` | Passou com PostgreSQL e JWT |
| VIS-S2 | CAP-T12 | `readStaff_pastDate_returnsExactCountAndRequiresStaffRole` | Passou com PostgreSQL e JWT |
| VIS-S3 | CAP-T12 | `readStaff_missingOccurrenceOrCapacity_distinguishesUnavailableFromZeroWithoutWrites` | Passou com PostgreSQL |
| VIS-S4 | CAP-T12 | `readPublic_invalidDateOrId_returnsValidationError` | Passou com o relógio fixado perto da meia-noite em Lisboa |
| VIS-S4 | CAP-T12 | `readPublic_missingOrInactiveLine_returnsNotFoundAndInactiveSchedulesAreExcluded` | Passou com PostgreSQL |
| VIS-S5 | CAP-T13 | `readOccupancy_publicChangesDateAndRefreshes_showsOnlyAvailability` | Passou em Vitest |
| VIS-S5 | CAP-T13 | `readOccupancy_staffSignsOutOnPastDate_resetsToPublicDateAndHidesExactCount` | Passou em Vitest |
| VIS-S5 | CAP-T13 | `readOccupancy_failedRequest_keepsSchedulesVisibleAndAllowsRetry` | Passou em Vitest |
| VIS-S5 | CAP-T13 | `readOccupancy_activeDisruption_displaysOperationalStateAndAvailability` | Passou em Vitest |
| VIS-S6 | CAP-T13 | `saveCapacity_staffSubmitsCapacity_preventsDuplicateAndRefreshesSchedule` | Passou em Vitest |
| VIS-S6 | CAP-T13 | `consultOccupancy_eventAndCapacityEditOnRealStack_refreshesPublicAvailabilityAndStaffCount` | Passou em Chromium com Compose |
| VIS-S7 | CAP-T15 | `render_staffOverviewResolved_displaysOperationalSections` | Passou em Vitest |
| VIS-S7 | CAP-T15 | `consultOccupancy_eventAndCapacityEditOnRealStack_refreshesPublicAvailabilityAndStaffCount` | Passou em Chromium com Compose |
| OCC-S2 | CAP-T14 | `resolve_repeatedStaffRequest_returnsResolverUuidAndDepartureDate` | Passou com PostgreSQL e JWT |
| Segurança | CAP-T14 | `resolve_anonymousRequest_rejectsBeforeCallingResolver`, `resolve_passengerRequest_rejectsBeforeCallingResolver` | Passaram com PostgreSQL |
| Entradas | CAP-T14 | `resolve_invalidIdentityOrServiceDate_returnsBadRequest`, `resolve_unknownTrip_returnsResolverError` | Passaram com PostgreSQL e JWT |
| EVT-S1 a EVT-S3, FULL-S6, TVL-10 | CAP-T14 | `tvl10_validation_occupancy.py` | Passou com o PR #15 no Compose |

## Evidência de execução histórica

- **Baseline PL6** — Core em Java 21 com `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify`, 134 testes aprovados. O contentor permitiu executar o Mockito após uma falha de inicialização no sandbox. No frontend com Node 20, `npm run lint`, `npm run test:unit` (54 testes) e `npm run build` passaram.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository '-Dtest=PlannedTripCapacityIntegrationTest#updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule' test` antes do código de produção. O teste esperava HTTP 200 e observou HTTP 404, pela ausência da operação.
- **Core após implementação** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify` em contentor Java 21. 149 testes passaram, sem falhas, erros ou skips. Os casos RF-033 atravessam o filtro JWT, a API MVC e a persistência em H2.
- **Verificação final** — O mesmo `mvn verify` voltou a passar com 149 testes. No frontend com Node 20, `npm run lint`, `npm run test:unit` (58 testes) e `npm run build` passaram.
- **Regressão no Chromium** — `npm run test:e2e -- --workers=2` contra a stack Compose descartável devolveu 23 aprovações. Os cenários opcionais RF-033 e de falha de Notifications foram omitidos na suite por defeito.
- **RF-033 no Chromium e PostgreSQL** — `npm run test:e2e -- planned-trip-capacity.spec.ts` com `RF033_E2E=1`, `RF033_STAFF_EMAIL` e `RF033_STAFF_PASSWORD` devolveu 1 aprovação. Na stack isolada, o staff foi registado pelo fluxo normal e recebeu o papel necessário na base de teste. A viagem foi inserida com [a fixture do cenário](../../../../DEV/frontend/e2e/fixtures/planned-trip-capacity.sql). O valor passou de 0 para 48 na interface, persistiu após recarregar e foi confirmado diretamente em `planned_trips` pelo ID da fixture.

### RF-034 — Core e PostgreSQL

- **Baseline PL6** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify` no contentor Java 21. Os 149 testes existentes passaram.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository '-Dtest=TripOccupancyIntegrationTest#getOccupancy_distinctAcceptedValidations_increasesFromZeroToTwo' test`. O PostgreSQL arrancou e o Flyway aplicou V1 a V12. A resolução da ocorrência falhou com `UnsupportedOperationException` na operação ainda por implementar.
- **Verificação PL7** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository verify` com Java 21 no host. Os 157 testes passaram, incluindo 8 testes do RF-034 em PostgreSQL 16 descartável, com zero falhas, erros ou skips. O Testcontainers 1.21.4 usou o Docker Engine local com `TESTCONTAINERS_RYUK_DISABLED=true`. A ligação a eventos do Ticketing será validada no RF-035.

### RF-035 — Outbox e RabbitMQ

- **Publicação e baseline** — O push levou a branch remota a `1fb170a` e o local e o remoto ficaram sincronizados antes de editar a especificação. `mvn -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository verify` passou com 157 testes no Core e 156 no Ticketing.
- **Teste inicial** — A stack descartável `mjb-rf035-red` usou as aplicações do RF-034. Depois de criar apenas a tabela de teste da outbox, `RF035_TIMEOUT_SECONDS=5 bash tests/integration/rf035-occupancy-from-outbox.sh mjb-rf035-red /tmp/mjb-rf035.ZVCFNx/compose.isolated.yml` esperou por ocupação 1 e observou 0. O snapshot anterior ainda não executava o worker nem o listener.
- **Verificação PL7** — `mvn -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository verify` em Java 21 com PostgreSQL 16 e RabbitMQ 4 descartáveis. O Core passou 162 testes e o Ticketing passou 160, ambos sem falhas, erros ou skips. O teste de migração do catálogo passou com V4, preservou os dados pré-existentes e confirmou que a outbox começa vazia.
- **Integração Compose** — `bash tests/integration/rf035-occupancy-from-outbox.sh mjb-rf035-green /tmp/mjb-rf035.ZVCFNx/compose.isolated.yml` confirmou a transição 0 → 1 e o preenchimento de `published_at` no Ticketing. A fixture injeta um registo persistido na outbox. O teste Maven do Ticketing cobre separadamente a operação transacional de registo e o seu rollback.

Para repetir o cenário do Compose, usar o [override descartável](../../../../tests/integration/rf035.compose.yml) a partir da raiz. O script requer volumes novos para os IDs fixos da fixture.

```bash
docker compose -p mjb-rf035-repro -f docker-compose.yml -f tests/integration/rf035.compose.yml up --build -d --wait core ticketing
bash tests/integration/rf035-occupancy-from-outbox.sh mjb-rf035-repro tests/integration/rf035.compose.yml
docker compose -p mjb-rf035-repro -f docker-compose.yml -f tests/integration/rf035.compose.yml down --volumes
```

### RF-036 — Estado de cheio

- **Baseline PL6** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository verify` com Java 21 e Testcontainers. Os 162 testes do Core passaram antes do commit documental.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository '-Dtest=TripOccupancyIntegrationTest#getOccupancyStatus_atConfiguredLimit_reportsFull' test`. O cenário com capacidade e ocupação iguais a 1 chegou à leitura ainda por implementar e falhou com `UnsupportedOperationException`.
- **Verificação PL7** — O mesmo comando de `verify` passou com 169 testes, sem falhas, erros ou skips. Em PostgreSQL 16, a sinalização acompanhou aumentos e reduções de capacidade sem alterar a ocupação. Em RabbitMQ 4, a capacidade 1 sinalizou cheio na primeira validação e a ocupação final chegou a 2 após a repetição da primeira e a receção de uma segunda validação distinta.

### RF-037 — Consulta por data e perfil

- **Publicação e baseline** — O push avançou a branch remota de `6578d10` para `74cf8cb` antes das alterações RF-037. A baseline passou com 169 testes do Core, 58 Vitest, lint e build.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository '-Dtest=TripOccupancyQueryIntegrationTest#readPublic_currentOrFutureFullOccurrence_returnsOnlyAvailability' test` na cópia anterior à implementação. O teste esperou HTTP 200 e recebeu HTTP 404.
- **Verificação PL7** — `mvn -o -B -ntp -Dmaven.repo.local=/tmp/mjb-setup.gu1XHU/m2/repository verify` em Java 21 passou com 174 testes, incluindo cinco verificações da API com PostgreSQL 16 e JWT. No frontend, `npm run lint`, `npm run test:unit` (61 testes) e `npm run build` passaram com Node 20.
- **Regressão Chromium** — `npm run test:e2e -- --workers=2` passou com 23 cenários e três cenários opt-in omitidos. O cenário dedicado do RF-033 passou separadamente, com capacidade 48 confirmada em PostgreSQL.
- **RF-037 no Compose** — `bash tests/integration/rf037-occupancy-on-schedules.sh mjb-rf037-final /tmp/mjb-rf037.J243lM/compose.isolated.yml` passou em Chromium. A fixture escreveu um evento na outbox. Após o consumo em RabbitMQ e a atualização manual, o ecrã passou de um lugar disponível para cheio. O staff consultou a contagem histórica e gravou capacidade 3. O passageiro viu dois lugares disponíveis. O PostgreSQL confirmou capacidade 3, uma validação para a ocorrência atual e `published_at` preenchido no Ticketing. A integração da aceitação real de bilhetes com a outbox mantém-se pendente.

O teste dedicado usa o [script de integração](../../../../tests/integration/rf037-occupancy-on-schedules.sh) e um projeto Compose com volumes novos. O script usa as dependências instaladas com `npm ci` em `DEV/frontend` ou no caminho indicado por `RF037_FRONTEND_DIR`.

### Integração com as disrupções da main

- O merge de `800b91a` preservou o aviso de disrupções e os estados operacionais no ecrã de horários. `readOccupancy_activeDisruption_displaysOperationalStateAndAvailability` cobre a apresentação conjunta com a disponibilidade.
- As disrupções ocupam as versões V13 a V15 do Flyway do Core. A migração de ocupação passou a V16. O teste de atualização parte de V15 e verifica a preservação da capacidade e dos tempos de passagem. Os IDs das fixtures do Compose foram atualizados para evitar colisões com os dados iniciais de V15.
- Antes do commit do merge, `mvn verify` passou com 195 testes do Core e 160 do Ticketing. No Core, o teste de edição de capacidade passou em PostgreSQL, onde a consulta do horário usa também as disrupções armazenadas em JSONB. O frontend passou lint, 88 testes Vitest e build.

### Integração com a validação de bilhetes

- **Teste inicial** — `mvn '-Dtest=TripOccurrenceControllerTest#resolve_repeatedStaffRequest_returnsResolverUuidAndDepartureDate' test` falhou antes da implementação. O Core devolveu HTTP 500 ao mapear a ausência do endpoint para o erro genérico.
- **Verificação local** — `mvn verify` passou com 200 testes do Core e 160 do Ticketing. O frontend passou lint, 88 testes Vitest e build. Checkstyle reportou zero violações nos dois serviços. O PMD 3.21.2 reportou as mesmas nove ocorrências do Core e duas do Ticketing observadas em `main` (`800b91a`). A correção da outbox do PR #15 foi aplicada e a migração V4 tem o mesmo conteúdo nos dois PRs.
- **Validação real em Compose** — `python3 -u tests/integration/tvl10_validation_occupancy.py` passou num worktree descartável com o endpoint do Core e o PR #15 em `ede9c2b`. A aceitação pela API de Ticketing esgotou o bilhete e fez a ocupação subir de 0 para 1. A repetição do pedido, a tentativa duplicada e a reentrega do evento preservaram a contagem. Uma segunda validação foi aceite com a viagem cheia durante a indisponibilidade do RabbitMQ. A ocupação chegou a 2 após a recuperação do broker.
- **Cenários dedicados de browser** — Os cenários RF‑033 e RF‑037 passaram em Chromium com Compose após a alteração dos IDs das fixtures.
- **Compatibilidade com disrupções** — O Chromium mostrou no mesmo ecrã o aviso de disrupção ativa, o estado de atraso e dois lugares disponíveis na viagem. Na suite completa, a branch teve 31 aprovações, nove falhas e três cenários opt-in omitidos. A mesma execução em `main` (`800b91a`) teve 31 aprovações, as mesmas nove falhas em `disruption-management.spec.ts` e um cenário opt-in omitido.
- **Fixture da outbox** — `rf035-occupancy-from-outbox.sh` confirmou a passagem de 0 para 1 e a publicação da outbox com os novos IDs.

### Conciliação com o RBAC de staff da main

- **Core** — Após o merge de `535f539`, `mvn verify` passou com 204 testes. Os testes de capacidade, consulta de ocupação e resolução de ocorrências confirmaram HTTP 403 com a mensagem específica para passageiros. O teste de `/api/v1/staff/overview` confirmou HTTP 403 com a mensagem geral da main. As verificações de HTTP 401, acesso de staff e consulta pública também passaram.
- **Frontend** — Passaram lint, 92 testes Vitest e build. Os cenários RF-033 e RF-037 passaram em Chromium com Compose após passarem a aguardar pela confirmação da sessão em `/api/v1/auth/me` antes de abrir o horário.
- **Verificação adicional** — O cenário Playwright `visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403` recebeu HTTP 401 em vez de 403, tanto na branch como numa stack independente de `main` em `535f539`. O teste de integração do Core com um JWT de passageiro confirmou o HTTP 403 e a mensagem esperada.

### Acesso pela dashboard de staff

- **Teste inicial** — `npm run test:unit -- StaffDashboard.test.tsx` falhou com a nova asserção de navegação antes de ativar o cartão **Trip Capacity & Occupancy**. O cartão ainda não era um link.
- **Frontend** — `npm run lint`, `npm run test:unit` (92 testes) e `npm run build` passaram em Node 20.
- **Percurso de staff em Compose** — `bash tests/integration/rf037-occupancy-on-schedules.sh mjb-rf037-dashboard13 /tmp/mjb-pr13-dashboard.5gKjg4/compose.isolated.yml` passou em Chromium. O staff seguiu os links da dashboard, linha e horário, viu a contagem exata e gravou a capacidade 3. Os lugares disponíveis passaram a dois. O cenário também verificou a vista do passageiro, associada ao RF-014.

### Verificação da documentação OpenSpec

A revalidação usou a base integrada `fa1f457` da `main`, com os PRs #13 e #15 e a migração V17 do outbox de Notificações. A migração de ocupação permanece identificada como V16. O teste de instalação limpa usa o identificador atual `migration_freshPostgres_appliesV17AndValidatesHistory`.

| Verificação | Comando e resultado |
|---|---|
| Core | `mvn -o -B -Dtest=PlannedTripCapacityIntegrationTest,TripOccupancyIntegrationTest,TripOccurrenceControllerTest,TripOccupancyQueryIntegrationTest,ValidationAcceptedListenerIntegrationTest test` em Java 21 com PostgreSQL e RabbitMQ Testcontainers. Passaram 49 testes. O Surefire encerrou a JVM de testes após ultrapassar o tempo de saída e o Maven concluiu com sucesso. |
| Ticketing | `mvn -o -B -Dtest=ValidationOutboxIntegrationTest test` no mesmo ambiente. Passaram os 4 testes. |
| Frontend | `NODE_OPTIONS=--no-experimental-webstorage npm run test:unit -- LineSchedules.test.tsx StaffDashboard.test.tsx` em Node 26. Passaram os 9 testes. |
| OpenSpec | `openspec validate trip-occupancy-and-capacity --strict` passou. Os 32 cenários da especificação delta correspondem aos identificadores existentes do SDD e à matriz de evidência. |

Os resultados Playwright e TVL-10 acima correspondem às execuções históricas identificadas nesta página. Ao gerar as instruções dos artefactos, o OpenSpec 2.3.0 assinalou três chaves da configuração partilhada fora do esquema `spec-driven`. A validação estrita do novo pacote passou.
