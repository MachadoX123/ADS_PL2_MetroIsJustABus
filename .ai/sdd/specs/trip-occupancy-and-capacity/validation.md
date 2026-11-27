# Validação — Ocupação e capacidade

## Âmbito

Incrementos RF-033 e RF-034. As evidências seguintes são registadas por tarefa e cenário, com os comandos executados e os resultados observados.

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
| OCC-S6 | CAP-T6 | `migration_freshPostgres_appliesV13AndValidatesHistory` | Passou em PostgreSQL |
| OCC-S6 | CAP-T6 | `migration_upgradeFromV12_preservesCapacityAndPlannedStopTimes` | Passou em PostgreSQL |
| OCC-S7 | CAP-T6 | `getOccupancy_capacityChangeOrParentDeletion_preservesRecordedValidation` | Passou em PostgreSQL |

## Evidência de execução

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
