# Melhorias do site (28/11/2026)

## Feito
- [x] VLibras só para quem liga "Libras (VLibras)" no painel de Acessibilidade (antes rodava em todas as páginas, inclusive a do Pix).
- [x] Leaflet (mapa) só baixa nas telas com mapa (rastreio e pedir serviço); a página inicial ficou mais leve.
- [x] Produção: JS e CSS com `?v=` ficam no cache do navegador por 1 hora; arquivo inexistente em /js e /css dá 404.
- [x] Pix vencido calculado pela hora do servidor (feito em 27/11, com teste).

## Pendente
- [x] **`'unsafe-inline'` fora do script-src** (29/11): 578 atributos de evento migrados para `js/core/acoes.js`, em 5 fases; teste `sem-inline` varre todo o código. Falta publicar o nginx de produção.
- [x] **Asaas de ponta a ponta no sandbox** (30/11): cobrança Pix, webhook, pagamento, Pix vencido gerando outro e desistência com devolução. Corrigidos: cobrança removida no Asaas ficava pendente (c768c63) e devolução marcada como feita antes de o estorno sair (6931e89).
- [ ] Asaas (você): ajustar a autorização de ações críticas para as chamadas pela API; sem isso, cada devolução espera alguém autorizar no painel.
- [ ] Devolução: alarme para estorno em andamento há muito tempo; aviso ao cliente quando a devolução de obra, recorrente e plano sai; texto "assim que o banco liberar" também vale para "esperando autorização"; o status CANCELLED na resposta do Asaas gera um alerta por rodada.
- [ ] **Leitor de tela real (NVDA)** em pedir serviço e pagar. Precisa de uma pessoa usando.
- [x] **Acessibilidade do painel de equipe/admin** (28/11): 0 violações axe e sem rolagem lateral nos 4 papéis.
- [ ] **Craft Anything "apenas examinar" no TaskGO** para o TCC. Bloqueio: a ferramenta pede aprovação do usuário para abrir o site (Configurações do Craft Anything ou aprovar quando perguntar).
- [ ] Fontes: 3 arquivos woff2 do Google (~130 KB) carregam antes do texto aparecer; avaliar hospedar localmente com `font-display:swap` e só os pesos usados.
