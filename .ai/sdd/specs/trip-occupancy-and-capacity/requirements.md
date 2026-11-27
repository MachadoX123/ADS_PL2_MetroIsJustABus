# Ocupação e capacidade de viagens

- **Issue** [#12](https://github.com/MachadoX123/ADS_PL2_MetroIsJustABus/issues/12)
- **Branch** `12-feat-trip-occupancy-and-capacity`
- **Fonte** [enunciado v1.1](../../../../Automated_Software_Development_Project_Complete.v1.1.pdf), §7 Technical Description, e [requisitos da equipa](../../../../REQ/REQUISITOS.md#17-ocupação-e-capacidade).

## Âmbito do grupo

| Requisito | Prioridade | Decisão da equipa | Resultado esperado |
| --- | --- | --- | --- |
| RF-033 | Must | AS-10 | O staff define a capacidade total de uma viagem planeada. A capacidade pertence à viagem. |
| RF-034 | Must | AS-11 | A ocupação de uma ocorrência com data conta validações aceites distintas e só aumenta. |
| RF-035 | Must | AS-11 | Eventos de validação aceite atualizam a ocupação com consistência eventual. |
| RF-036 | Must | AS-11 | A viagem é sinalizada como cheia quando atinge a capacidade e continua a aceitar validações. |
| RF-037 | Must | AS-24 | Staff e passageiros consultam capacidade e ocupação nos contextos adequados a cada papel. |

O enunciado pede suporte para «monitoring the occupancy of scheduled trips and their available capacity». O incremento RF-033 estabelece a capacidade que será usada nos incrementos seguintes.

## RF-033 — Capacidade da viagem planeada

Como membro do staff, quero definir a capacidade total de uma viagem planeada no ecrã de horários, para que o sistema tenha o limite operacional dessa viagem.

- **CAP-01** — Atribuir uma capacidade inteira positiva à viagem identificada por linha, horário e viagem. A API aceita horários ativos e inativos. Os valores zero já guardados representam capacidade por configurar.
- **CAP-02** — Exigir o papel staff na escrita. Os horários e a capacidade que já consta da consulta permanecem acessíveis pelo percurso público existente.
- **CAP-03** — Disponibilizar o formulário ao staff junto das viagens que já aparecem no ecrã de horários. Apresentar o resultado da gravação e atualizar o valor apresentado.

### Cenários de aceitação

| ID | Given | When | Then |
| --- | --- | --- | --- |
| CAP-S1 | Staff autenticado e viagem existente com capacidade zero | Define a capacidade como 48 | A API devolve 200 e a consulta devolve 48 para a mesma viagem. |
| CAP-S2 | Staff autenticado e viagem existente, incluindo horários inativos | Altera a capacidade ou repete o valor atual | O novo valor fica guardado. Ao repetir, a data da última alteração é preservada. |
| CAP-S3 | Viagem com capacidade conhecida | A escrita é pedida sem autenticação, com sessão inválida ou por um passageiro | A API devolve 401 ou 403 consoante o caso e a capacidade fica intacta. |
| CAP-S4 | Staff autenticado | Envia zero, negativo, decimal, texto, booleano, número fora de intervalo, campo ausente, JSON ou UUID inválido | A API devolve 400 com o formato de erro do projeto e a capacidade fica intacta. |
| CAP-S5 | Staff autenticado | Usa uma viagem inexistente ou uma combinação incorreta de linha, horário e viagem | A API devolve 404 com o formato de erro do projeto e as viagens existentes ficam intactas. |
| CAP-S6 | Staff autenticado e viagem visível nos horários | Guarda uma capacidade válida e recarrega a página | O formulário confirma o resultado e o valor guardado continua visível após recarregar. |
| CAP-S7 | Passageiro autenticado ou visitante | Abre a mesma página de horários | A consulta permanece acessível e o formulário de capacidade não aparece. |

## Incrementos seguintes

O RF-034 começa pela identidade da execução com data, devido ao modelo atual de tempos de passagem por paragem. O RF-035 depende de eventos de validação aceite do Ticketing. O RF-036 usa a contagem e a capacidade definidas nos incrementos anteriores. Os contextos de visibilidade ao passageiro serão acordados na especificação do RF-037.
