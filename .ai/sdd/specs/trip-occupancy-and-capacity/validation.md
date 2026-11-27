# Validação — Ocupação e capacidade

## Âmbito

Primeiro incremento, RF-033. As evidências seguintes são registadas por tarefa e cenário, com comandos corridos e resultados observados.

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

## Evidência de execução

- **Baseline PL6** — Core em Java 21 com `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify`, 134 testes aprovados. O contentor permitiu executar o Mockito após uma falha de inicialização no sandbox. No frontend com Node 20, `npm run lint`, `npm run test:unit` (54 testes) e `npm run build` passaram.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository '-Dtest=PlannedTripCapacityIntegrationTest#updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule' test` antes do código de produção. O teste esperava HTTP 200 e observou HTTP 404, pela ausência da operação.
- **Core após implementação** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify` em contentor Java 21. 149 testes passaram, sem falhas, erros ou skips. Os casos RF-033 atravessam o filtro JWT, a API MVC e a persistência em H2.
- **Verificação final** — O mesmo `mvn verify` voltou a passar com 149 testes. No frontend com Node 20, `npm run lint`, `npm run test:unit` (58 testes) e `npm run build` passaram.
- **Regressão no Chromium** — `npm run test:e2e -- --workers=2` contra a stack Compose descartável devolveu 23 aprovações. Os cenários opcionais RF-033 e de falha de Notifications foram omitidos na suite por defeito.
- **RF-033 no Chromium e PostgreSQL** — `npm run test:e2e -- planned-trip-capacity.spec.ts` com `RF033_E2E=1`, `RF033_STAFF_EMAIL` e `RF033_STAFF_PASSWORD` devolveu 1 aprovação. Na stack isolada, o staff foi registado pelo fluxo normal e recebeu o papel necessário na base de teste. A viagem foi inserida com [a fixture do cenário](../../../../DEV/frontend/e2e/fixtures/planned-trip-capacity.sql). O valor passou de 0 para 48 na interface, persistiu após recarregar e foi confirmado diretamente em `planned_trips` pelo ID da fixture.
