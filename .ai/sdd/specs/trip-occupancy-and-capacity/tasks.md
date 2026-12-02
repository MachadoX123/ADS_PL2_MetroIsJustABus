# Tarefas — Ocupação e capacidade

| Tarefa | Tipo e área | Rastreabilidade | Depende de | Conclusão verificável |
| --- | --- | --- | --- | --- |
| CAP-T1 | PL6, especificação | RF-033, CAP-S1 a CAP-S7 | Issue e branch | Revisão de requisitos, desenho e cenários. Baseline do Core e do frontend executada. |
| CAP-T2 | PL7, Core e testes | CAP-S1 a CAP-S5, CAP-S7 | CAP-T1 | Primeiro teste falha pela ausência da operação. Após implementação, Maven verify passa com testes de persistência, entradas, autenticação e consulta pública. |
| CAP-T3 | PL7, frontend | CAP-S6, CAP-S7 | CAP-T2 | Formulário e mutation integrados. Lint, Vitest e build passam. |
| CAP-T4 | PL7, sistema | CAP-S1, CAP-S6, CAP-S7 | CAP-T3 | Playwright habitual e cenário dedicado passam. A capacidade guardada é confirmada no PostgreSQL isolado. |
| CAP-T5 | PL6, especificação | RF-034, OCC-S1 a OCC-S7 | CAP-T4 | Fixar semântica da ocorrência e da contagem, rever o desenho e confirmar a baseline do Core. |
| CAP-T6 | PL7, Core e PostgreSQL | RF-034, OCC-S1 a OCC-S7 | CAP-T5 | Registar a falha inicial do cenário 0 → 1 e obter sucesso no Maven verify com PostgreSQL descartável. |
| CAP-T7 | PL6, especificação | RF-035, EVT-S1 a EVT-S5 | CAP-T6 publicado | Fixar contrato e políticas de recuperação. Confirmar a baseline de Core e Ticketing. |
| CAP-T8 | PL7, Ticketing e Core | RF-035, EVT-S1 a EVT-S5 | CAP-T7 | Observar a falha inicial e validar outbox, consumidor, RabbitMQ, PostgreSQL e recuperação. |
| CAP-T9 | PL6, especificação | RF-036, FULL-S1 a FULL-S6 | CAP-T8 publicado | Fixar a regra de cheio, os efeitos das alterações de capacidade e a baseline do Core. |
| CAP-T10 | PL7, Core | RF-036, FULL-S1 a FULL-S6 | CAP-T9 | Observar a falha inicial. Validar a leitura por ocorrência em PostgreSQL e a receção acima da capacidade com RabbitMQ. |
| CAP-T11 | PL6, especificação | RF-037, VIS-S1 a VIS-S6 | CAP-T10 publicado | Acordar a visibilidade pública e de staff e confirmar a baseline das áreas afetadas. |
| CAP-T12 | PL7, Core | VIS-S1 a VIS-S4 | CAP-T11 | Observar a falha inicial e validar API, PostgreSQL e permissões. |
| CAP-T13 | PL7, frontend e sistema | VIS-S5 e VIS-S6 | CAP-T12 | Validar o ecrã com lint, Vitest, build e Playwright no Compose isolado. |
| CAP-T14 | PL7, integração entre Core e Ticketing | OCC-S2, EVT-S1 a EVT-S3, FULL-S6, TVL-10 | CAP-T13, PR #15 | Resolver a ocorrência pela API interna e verificar a aceitação real até à consulta da ocupação em Compose. |
| CAP-T15 | PL7, navegação e rastreabilidade | RF-014, RF-033, RF-037, VIS-S7 | CAP-T13, dashboard de staff | Ativar o cartão, testar o percurso da dashboard ao horário e associar o RF-014 à consulta pública. |

Antes de cada commit, executar as verificações aplicáveis e `git diff --cached --check`. Registar em `validation.md` o comando e os identificadores dos testes observados.

### CAP-T2 — Testes do Core

- CAP-S1 e CAP-S7 — `updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule`
- CAP-S2 — `updateCapacity_inactiveScheduleAndRepeatedValue_updatesOnce`
- CAP-S3 — `updateCapacity_missingInvalidOrPassengerSession_keepsStoredValue`
- CAP-S4 — `updateCapacity_invalidBody_returnsBadRequestWithoutWriting`, `updateCapacity_invalidUuid_returnsBadRequestWithoutWriting`
- CAP-S5 — `updateCapacity_wrongLineScheduleOrTrip_returnsNotFoundWithoutWriting`

### CAP-T3 e CAP-T4 — Testes da interface e do sistema

- CAP-S6 — `saveCapacity_staffSubmitsCapacity_preventsDuplicateAndRefreshesSchedule` e `saveCapacity_invalidInputOrRejectedRequest_preservesDisplayedCapacity`
- CAP-S7 — `render_nonStaff_hidesCapacityEditor`
- CAP-S1, CAP-S6 e CAP-S7 — `editCapacity_staffAndPassengerOnRealStack_enforcesRoleAndPersistsAfterReload`

### CAP-T6 — Testes do RF-034 em PostgreSQL

- OCC-S1 — `getOccupancy_distinctAcceptedValidations_increasesFromZeroToTwo`
- OCC-S2 — `resolveOrCreateOccurrence_tripCrossingMidnight_keepsTheExplicitDepartureDate`
- OCC-S3 — `recordAcceptedValidation_replayOrConflictingOccurrence_preservesBothCounts`
- OCC-S4 — `resolveOrRecordOrRead_unknownIds_rejectsWithoutCreatingRecords`
- OCC-S5 — `resolveAndRecord_concurrentRequests_deduplicatesOccurrencesAndValidations`
- OCC-S6 — `migration_freshPostgres_appliesV16AndValidatesHistory`, `migration_upgradeFromV15_preservesCapacityAndPlannedStopTimes`
- OCC-S7 — `getOccupancy_capacityChangeOrParentDeletion_preservesRecordedValidation`

### CAP-T8 — Testes do RF-035

- EVT-S1 e EVT-S3 — `consume_distinctValidationsAndDuplicate_countsEachValidationOnce`
- EVT-S2 — `stageAcceptedValidation_callerRollsBackOrIsMissingTransaction_preservesAtomicity`, `stageAcceptedValidation_repetitionOrDifferentOccurrence_keepsFirstEvent`, `publishPending_unroutableMessage_retainsItUntilRoutedAndConfirmed`, `publishPending_brokerUnavailable_deliversAfterRecovery`
- EVT-S4 — `consume_transientFailure_retriesAndCommits`, `consume_malformedUnsupportedOrConflictingEvents_deadLettersWithoutCounting`
- EVT-S4 e EVT-S5 — `consume_persistentFailure_deadLettersAndAcceptsReplayAfterRecovery`
- EVT-S5 — `consume_listenerUnavailable_keepsEventUntilListenerRestarts`
- EVT-S1 — `rf035-occupancy-from-outbox.sh` com Ticketing, RabbitMQ, Core e PostgreSQL no Compose.

### CAP-T10 — Testes do RF-036

- FULL-S1 — `getOccupancyStatus_atConfiguredLimit_reportsFull`, `getOccupancyStatus_belowAndAboveCapacity_reportsTheCurrentState`
- FULL-S2 — `getOccupancyStatus_unconfiguredCapacityWithValidations_doesNotReportFull`
- FULL-S3 — `getOccupancyStatus_capacityRaisedAndLowered_recalculatesWithoutChangingOccupancy`
- FULL-S4 — `getOccupancyStatus_sameTripOnDifferentDates_reportsFullIndependently`
- FULL-S5 — `getOccupancyStatus_unknownOccurrence_returnsNotFound`
- FULL-S6 — `consume_whenOccurrenceBecomesFull_recordsFurtherDistinctValidations`

### CAP-T12 — Testes da API RF-037

- VIS-S1 — `readPublic_currentOrFutureFullOccurrence_returnsOnlyAvailability`
- VIS-S2 — `readStaff_pastDate_returnsExactCountAndRequiresStaffRole`
- VIS-S3 — `readStaff_missingOccurrenceOrCapacity_distinguishesUnavailableFromZeroWithoutWrites`
- VIS-S4 — `readPublic_invalidDateOrId_returnsValidationError`, `readPublic_missingOrInactiveLine_returnsNotFoundAndInactiveSchedulesAreExcluded`

### CAP-T13 — Testes da interface e do sistema RF-037

- VIS-S5 — `readOccupancy_publicChangesDateAndRefreshes_showsOnlyAvailability`, `readOccupancy_staffSignsOutOnPastDate_resetsToPublicDateAndHidesExactCount`, `readOccupancy_failedRequest_keepsSchedulesVisibleAndAllowsRetry`, `readOccupancy_activeDisruption_displaysOperationalStateAndAvailability`
- VIS-S6 — `saveCapacity_staffSubmitsCapacity_preventsDuplicateAndRefreshesSchedule`, `consultOccupancy_eventAndCapacityEditOnRealStack_refreshesPublicAvailabilityAndStaffCount`

### CAP-T14 — Resolução de ocorrências e validação real

- OCC-S2 — `resolve_repeatedStaffRequest_returnsResolverUuidAndDepartureDate`
- Segurança — `resolve_anonymousRequest_rejectsBeforeCallingResolver`, `resolve_passengerRequest_rejectsBeforeCallingResolver`
- Entradas — `resolve_invalidIdentityOrServiceDate_returnsBadRequest`, `resolve_unknownTrip_returnsResolverError`
- EVT-S1 a EVT-S3, FULL-S6, TVL-10 — `tvl10_validation_occupancy.py` do PR #15, executado com o código dos dois PRs num worktree descartável.

### CAP-T15 — Acesso pela dashboard de staff

- VIS-S7 — `render_staffOverviewResolved_displaysOperationalSections` verifica o destino do cartão. `consultOccupancy_eventAndCapacityEditOnRealStack_refreshesPublicAvailabilityAndStaffCount` abre o horário a partir da dashboard, consulta a ocupação e grava a capacidade.
