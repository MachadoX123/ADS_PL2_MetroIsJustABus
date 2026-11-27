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

## Evidência de execução

- **Baseline PL6** — Core em Java 21 com `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify`, 134 testes aprovados. O contentor permitiu executar o Mockito após uma falha de inicialização no sandbox. No frontend com Node 20, `npm run lint`, `npm run test:unit` (54 testes) e `npm run build` passaram.
- **Teste inicial** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository '-Dtest=PlannedTripCapacityIntegrationTest#updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule' test` antes do código de produção. O teste esperava HTTP 200 e observou HTTP 404, pela ausência da operação.
- **Core após implementação** — `mvn -o -B -ntp -Dmaven.repo.local=/m2/repository verify` em contentor Java 21. 149 testes passaram, sem falhas, erros ou skips. Os casos RF-033 atravessam o filtro JWT, a API MVC e a persistência em H2.
