# Melhorias do site (28/11/2026)

## Feito
- [x] VLibras só para quem liga "Libras (VLibras)" no painel de Acessibilidade (antes rodava em todas as páginas, inclusive a do Pix).
- [x] Leaflet (mapa) só baixa nas telas com mapa (rastreio e pedir serviço); a página inicial ficou mais leve.
- [x] Produção: JS e CSS com `?v=` ficam no cache do navegador por 1 ano (o `?v=` muda a cada publicação).
- [x] Pix vencido calculado pela hora do servidor (feito em 27/11, com teste).

## Pendente
- [ ] **Tirar `'unsafe-inline'` do script-src da CSP.** Bloqueio: 578 atributos `on*=` em ~60 arquivos JS, muitos com valores montados por concatenação. Plano: (1) delegação única por `data-acao`/`data-arg` em `js/core/`, (2) migrar arquivo por arquivo começando por pagamento.js, entrar.js e contratar.js, (3) teste que falha se surgir `on[a-z]+=` novo, (4) só então tirar `'unsafe-inline'` dos dois nginx. Mudança estrutural: passar pelo arquiteto antes.
- [ ] **Asaas de ponta a ponta no sandbox.** Bloqueio: a chave no `.env` é de produção (o sandbox responde `invalid_environment`). Precisa de uma chave do sandbox (conta em sandbox.asaas.com). Testar: cobrança, webhook, devolução e cancelamento de Pix vencido (se o Asaas recusar, "Gerar outro" fica preso no 409).
- [ ] **Leitor de tela real (NVDA)** em pedir serviço e pagar. Precisa de uma pessoa usando.
- [ ] **Acessibilidade do painel de equipe/admin** (fora do escopo da primeira fase).
- [ ] **Craft Anything "apenas examinar" no TaskGO** para o TCC. Bloqueio: a ferramenta pede aprovação do usuário para abrir o site (Configurações do Craft Anything ou aprovar quando perguntar).
- [ ] Fontes: 3 arquivos woff2 do Google (~130 KB) carregam antes do texto aparecer; avaliar hospedar localmente com `font-display:swap` e só os pesos usados.
