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
- **CAP-04** — Dar acesso à edição de capacidade pelo cartão **Trip Capacity & Occupancy** da dashboard de staff, através do percurso de linhas e horários do cenário VIS-S7.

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

## RF-034 — Ocupação de uma ocorrência diária

Como sistema, quero contar as validações aceites distintas de cada ocorrência diária, para conhecer a ocupação acumulada dessa execução.

- **OCC-01** — A ocorrência diária é a execução de uma viagem planeada numa data de serviço. O Core resolve ou cria a ocorrência sob pedido. O chamador fornece a data local de início planeado, que se mantém quando a viagem passa da meia-noite.
- **OCC-02** — Uma ocorrência começa em zero e aumenta uma vez por validação aceite distinta. O Ticketing decide se uma validação é aceite.
- **OCC-03** — Repetições são seguras. As validações de uma data ou viagem não alteram as contagens das outras ocorrências.

| ID | Given | When | Then |
| --- | --- | --- | --- |
| OCC-S1 | Uma ocorrência existente sem validações | Duas validações aceites distintas são registadas | A contagem passa de 0 a 1 e depois a 2. |
| OCC-S2 | A mesma viagem em duas datas explícitas | O Core resolve a ocorrência e regista uma validação na data de início planeado | A mesma data mantém o mesmo UUID, inclusive após a meia-noite. A outra data tem um UUID e uma contagem próprios. |
| OCC-S3 | Uma validação já registada | O mesmo ID chega de novo para a ocorrência original, ou para outra ocorrência | O primeiro caso mantém a contagem. O segundo devolve conflito e preserva ambas as contagens. |
| OCC-S4 | Um identificador de viagem ou de ocorrência inexistente | O Core tenta resolver, registar ou consultar | A operação falha sem criar dados para o identificador. |
| OCC-S5 | Pedidos concorrentes para a mesma viagem e data ou com IDs de validação repetidos | Os pedidos terminam em transações independentes | Existe apenas uma ocorrência para o par e cada validação distinta conta uma vez. |
| OCC-S6 | Uma base limpa ou uma base V15 com dados de horários | O Flyway aplica a migração RF-034 | As novas tabelas ficam disponíveis e os dados de rede anteriores são preservados. |
| OCC-S7 | Uma ocorrência já tem uma validação aceite | A capacidade da viagem muda ou tenta-se eliminar o histórico em cascata | A validação continua registada e a contagem permanece igual. |

## RF-035 — Atualização por eventos de validação

Como sistema, quero que o Core atualize a ocupação após receber uma validação aceite do Ticketing, para que falhas temporárias de comunicação não alterem a contagem final.

- **EVT-01** — O Ticketing regista o evento na outbox na transação do chamador e preserva-o até à entrega confirmada ao RabbitMQ.
- **EVT-02** — O Core regista a validação por ocorrência e confirma a mensagem após a transação. Reentregas não voltam a contar.
- **EVT-03** — Falhas transitórias são repetidas. Mensagens inválidas ou com falhas persistentes ficam disponíveis na DLQ para diagnóstico e reenvio controlado.

| ID | Given | When | Then |
| --- | --- | --- | --- |
| EVT-S1 | Uma ocorrência existente com ocupação zero | Uma validação na outbox é publicada e consumida | A ocupação converge para um. Uma segunda validação distinta leva a contagem a dois. |
| EVT-S2 | Um registo de outbox | A transação é revertida ou o broker não confirma a entrega | O rollback não deixa evento. A indisponibilidade, timeout ou falta de rota mantém o evento pendente para nova tentativa. |
| EVT-S3 | Uma validação já foi aplicada | O evento é novamente entregue com o mesmo ID | A repetição é confirmada e a contagem não muda. |
| EVT-S4 | O Core recebe um evento | Ocorre uma falha transitória ou permanente | Há até três tentativas para uma falha transitória. Uma falha persistente ou permanente encaminha o evento para a DLQ sem alterar a contagem. |
| EVT-S5 | O consumidor está indisponível ou um evento válido está na DLQ | O consumidor volta ou um operador reenvia o evento após corrigir a falha | A mensagem pendente é consumida ou a mensagem reenviada atualiza a ocupação sem duplicar. |

O transporte será validado com fixtures. A aceitação real de bilhetes chamará a outbox quando os requisitos de validação estiverem implementados.

## RF-036 — Ocorrência cheia

Como sistema, quero determinar se uma ocorrência atingiu a capacidade configurada, para disponibilizar essa sinalização sem condicionar o registo de validações aceites.

- **FULL-01** — Uma ocorrência está cheia quando a capacidade atual da viagem planeada é positiva e a ocupação é igual ou superior à capacidade. O valor zero representa capacidade por configurar.
- **FULL-02** — A sinalização é calculada na leitura por ocorrência. As alterações de capacidade passam a refletir-se na leitura seguinte.
- **FULL-03** — As validações aceites distintas continuam a aumentar a ocupação acima do limite. Reentregas continuam a contar uma só vez.

| ID | Given | When | Then |
| --- | --- | --- | --- |
| FULL-S1 | Capacidade 2 | A ocupação passa de 1 para 2 e depois 3 | A sinalização passa de falso para verdadeiro no limite e mantém-se acima dele. |
| FULL-S2 | Uma viagem com capacidade por configurar | A ocorrência recebe uma validação aceite | O estado indica capacidade 0, ocupação 1 e sinalização falsa. |
| FULL-S3 | Uma ocorrência cheia | O staff aumenta a capacidade acima da ocupação e depois reduz a capacidade abaixo da ocupação | A sinalização desaparece e volta na leitura seguinte a cada alteração. |
| FULL-S4 | A mesma viagem em duas datas | Uma das ocorrências atinge a capacidade | Só essa ocorrência fica cheia. |
| FULL-S5 | Um ID de ocorrência desconhecido | É consultado o estado de ocupação | O Core devolve `TRIP_OCCURRENCE_NOT_FOUND`. |
| FULL-S6 | Capacidade 1 | Chegam duas validações aceites distintas e a primeira é repetida via RabbitMQ | A primeira sinaliza cheio. A segunda aumenta a ocupação para 2 e a repetição preserva esse total. |

## RF-037 — Consulta da capacidade e ocupação

Como passageiro, quero conhecer os lugares disponíveis para uma data de serviço nos horários. Como staff, quero também conhecer a contagem exata de validações aceites para acompanhar a ocupação.

- **VIS-01** — Na consulta pública, visitantes e passageiros veem a capacidade, os lugares disponíveis e a sinalização de cheio para hoje e datas futuras. Esta consulta também cobre o RF-014. O staff vê também a contagem exata, incluindo nas datas passadas.
- **VIS-02** — A data inicial é hoje em `Europe/Lisbon`. A consulta aplica-se às viagens dos horários ativos já existentes no ecrã de horários de uma linha ativa.
- **VIS-03** — Uma ocorrência existente sem validações tem ocupação zero. Quando a ocorrência ainda não existe para a data, a interface indica ocupação indisponível e mantém a capacidade configurada. A consulta não cria ocorrências.
- **VIS-04** — A página lê ao abrir, ao mudar a data ou ao pedir atualização. A alteração de capacidade refresca a leitura e as falhas da ocupação deixam os horários utilizáveis.

| ID | Given | When | Then |
| --- | --- | --- | --- |
| VIS-S1 | Ocorrência pública de capacidade 1 e ocupação 2 | Um visitante consulta a data de hoje ou futura | Vê capacidade 1, zero lugares disponíveis e estado cheio. A resposta pública não inclui a ocupação exata. |
| VIS-S2 | Ocorrência em data passada | Um staff consulta essa data | Vê a capacidade e a ocupação exata. A consulta pública rejeita a data passada e a rota de staff exige o papel staff. |
| VIS-S3 | Uma viagem sem ocorrência, outra com zero validações e outra com capacidade por configurar | É consultada a data | A ausência de ocorrência é distinta de zero. Capacidade, lugares ou estado indisponíveis são sinalizados e nenhuma ocorrência é escrita. |
| VIS-S4 | Datas próximas da meia-noite em Lisboa ou dados fora do âmbito | A API recebe a data, a linha ou horários ativos e inativos | Usa a data local para a janela pública, rejeita a entrada inválida e inclui só viagens de linhas e horários ativos. |
| VIS-S5 | O ecrã já mostra horários | Muda-se a data ou o papel, atualiza-se manualmente ou falha a consulta de ocupação | A informação corresponde à data e ao perfil atuais e os horários continuam disponíveis. |
| VIS-S6 | Compose descartável com uma ocorrência e capacidade 1 | Chega uma validação aceite pelo RabbitMQ e o utilizador atualiza | A vista pública apresenta zero lugares e cheio. O staff consulta também a contagem e a edição de capacidade do RF-033 atualiza o estado apresentado. |
| VIS-S7 | Staff autenticado na dashboard e viagem com ocupação conhecida | Abre **Trip Capacity & Occupancy**, escolhe a linha e o horário e grava uma nova capacidade | Vê a contagem exata da ocorrência e os lugares disponíveis atualizados após a gravação, cumprindo também o RF-033. |
