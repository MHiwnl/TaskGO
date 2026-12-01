# Depois da privacidade: provar dinheiro no Postgres, triagem do pentest, sobras e carteira

Pedido: "Oq mais agora?" → "Faça TUDO ISSO" → "Termine" (01/12/2026).

- [x] 0. Commit da privacidade (`12edcf1`)
- [x] 1. C2 e C3 provados com corrida real no Postgres: `CorridaDinheiroPostgresTest` + `scripts/testar-postgres.ps1` (4/4). Mutação: sem as travas o teste falha (8 Pix em vez de 1; deadlock na liberação). As 36 migrações aplicam num Postgres vazio e batem com as entidades. C1 não é corrida; segue coberto pelos testes de unidade de a1d52a9. `docs/TESTES.md` atualizado.
- [x] 2. Triagem M1–M6 / A1–A2 (`seguranca`, provas ao vivo no local, que está em `direto` como a produção):
  - M1 ALTA corrigido: pedido direto concluído sem "recebi" nem "não pagou" em 48 h vira pagamento presumido e a taxa nasce (id fixo `taxa:pedido:<id>`); depois disso "recebi"/"não pagou" dão 409 com orientação. Obra e recorrente ficam fora (já cobram por etapa/vez).
  - M2 ALTA corrigido: cliente não cancela pedido direto em andamento pela API (a tela já não oferecia); cancelar em "chegou" gera a taxa de cancelamento a favor de quem atendeu, como em "não pagou".
  - M3 MÉDIA corrigido: taxa da TaskGO aberta há mais de 7 dias bloqueia aceite e proposta.
  - M5 não mudado: é decisão jurídica (direito de arrependimento). Foi para `atv/queue/pendencias-legais.md`.
  - M4 (sem piso de preço) e M6/A1/A2 (só no modo retido): ficam como conhecidos.
- [x] 3. Sobras de privacidade: cliente logado guarda até 50 estimativas; equipe só vê foto de cliente com área de moderação e denúncia contra ele ou recurso dele em análise.
- [x] 4. Estado vazio de "Pagamentos" do cliente com o `.emptystate` da casa e "Contratar agora" (conferido em 1366 e 390).

## Validação
- Backend 328/328 (+4 do Postgres pulados na suíte H2); Postgres 4/4; frontend 52/52; API recompilada e no ar.
- Revisão feita por mim (os agentes bateram no limite de uso): achou e corrigiu a taxa em dobro de obra/recorrente no job, a auditoria depois da cobrança do cartão e a mensagem do M2 que prometia um cancelamento pelo suporte que não existe.
- [x] `revisor` (depois do limite de uso): achou 3 bloqueantes, todos corrigidos com teste — o `@Modifying` tinha caído do UPDATE do "recebi" (quebraria o recebimento direto); o cancelamento no local não marcava o pedido, e cliente/profissional ficavam sem botão para quitar; o lote do job podia travar com pedidos que ele ignora (filtro foi para o SQL). Também: o job grava a taxa e só depois cobra o cartão (sem cobrança dupla em rollback) e "não pagou" trava a linha. Veredito final: sem bloqueante.
- [x] `seguranca` ao vivo na versão corrigida: M1, M2 e M3 passaram (taxa única, 409 depois de presumido, taxa de cancelamento R$ 10/30/50, bloqueio e baixa, obra/recorrente fora). A brecha de "cheguei" falso com GPS impreciso foi fechada para o cancelamento pelo cliente (sem prova de chegada, sem taxa).
- [x] Produção: 0 pedidos diretos vencidos sem pagamento, então nenhuma taxa retroativa na primeira volta do job.

## Pendências que ficaram (não bloqueiam)
- "Não pagou" em "chegou" com chegada imprecisa ainda gera taxa de cancelamento (caminho antigo); a correção é recusar precisão ruim na chegada ou não cobrar sem prova.
- Orçamento de obra e visita técnica não passam pelo bloqueio de taxa vencida (M3).
- Um pedido cujo presumir sempre falha volta ao topo do lote; com 200 assim o job pararia.

## Decisões (dá para trocar)
- 48 h para informar o pagamento antes de presumir; 7 dias de tolerância da taxa antes de bloquear; 50 estimativas por cliente.
- Taxas de obra/recorrente no modo direto: também só nascem com "recebida" (mesmo problema do M1, achado na triagem). Fica para depois.
