# Revisão PL6 — RF-033

| Verificação | Resultado |
| --- | --- |
| Âmbito e fonte | O RF-033 e o AS-10 colocam a capacidade na viagem planeada. A issue #12 cobre os cinco requisitos da secção 1.7. |
| Dados anteriores | A definição usa inteiros positivos. A coluna existente aceita os zeros históricos como valor por configurar. |
| Segurança | O matcher do PUT exige staff e precede a regra pública de linhas. A escrita verifica a hierarquia completa. Os cenários verificam permissões e preservação dos dados nas rejeições. |
| Percurso acordado | A edição vive nos horários atuais. A navegação lista horários ativos e a API suporta também viagens de horários inativos. |
| Demonstração | Usar fixtures num ambiente descartável. A consulta pública mantém o contrato atual. |
| Dependências futuras | A ocupação precisa de ocorrências com data e de validações aceites. Os ecrãs de passageiro serão definidos na iteração RF-037. |

## Revisão PL6 — RF-034

| Verificação | Resultado |
| --- | --- |
| Identidade | O par viagem planeada e data de serviço identifica uma execução distinta dos tempos de passagem. A data é fornecida pelo chamador e mantém-se depois da meia-noite. |
| Origem | O Core recebe IDs de validações já aceites. O Ticketing mantém a decisão de validação e a ligação por eventos fica para RF-035. |
| Contagem | A unicidade do ID evita duplicados concorrentes. O índice por ocorrência suporta a contagem e a projeção preserva os registos anteriores. |
| Compatibilidade | A migração acrescenta tabelas. Os dados, contratos e testes de consulta de horários do Core mantêm a estrutura anterior. |

## Revisão PL6 — RF-035

| Verificação | Resultado |
| --- | --- |
| Origem e destino | O Ticketing regista validações já aceites na outbox. O Core resolve a atualização pela identidade da ocorrência e reutiliza a deduplicação do RF-034. |
| Consistência | Confirmação de publicação e transação do consumidor são independentes. Reenvios usam o mesmo ID. |
| Recuperação | O worker preserva pendentes. O consumidor distingue falhas transitórias e permanentes e usa a DLQ após esgotar as tentativas. |
| Limite da entrega | A integração real do fluxo de uso de bilhetes continua dependente dos requisitos de validação. Os testes usam fixtures e serviços reais de infraestrutura. |

## Revisão PL6 — RF-036

| Verificação | Resultado |
| --- | --- |
| Regra de capacidade | O limiar inclui a igualdade. Zero mantém a semântica de capacidade por configurar do RF-033. |
| Unidade da sinalização | Capacidade da viagem planeada e contagem da ocorrência diária. Datas diferentes mantêm contagens próprias. |
| Alterações e reentregas | O cálculo usa a capacidade atual. A escrita de uma validação distinta prossegue acima do limite e uma reentrega mantém a contagem. |
| Fronteira de consulta | Disponibilizar a leitura interna no Core. O staff e o passageiro terão os pontos de consulta definidos no RF-037. |

## Revisão PL6 — RF-037

| Verificação | Resultado |
| --- | --- |
| Âmbito | Reutilizar o ecrã de horários, com as viagens visíveis das linhas e horários ativos. |
| Visibilidade | Visitantes e passageiros consultam hoje e datas futuras. A API limita o acesso à contagem exata e às datas passadas ao staff. |
| Dados indisponíveis | Uma data sem ocorrência não implica ocupação zero. A leitura não cria dados. |
| Atualização | A obtenção dos dados ocorre ao abrir, selecionar data ou atualizar manualmente. A edição de capacidade invalida a leitura. |
