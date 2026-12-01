# Privacidade / LGPD: foto de cliente, acesso a pedido e estimativa pública

Pedido: "Oq vc acha q o site precisa agora?" → item 1 → "Comece" (01/12/2026).
Pentest local antes (`seguranca`): relatório em `docs/PENTEST-2026-12-01-fotos.md` (fora do git).

## 1. Foto de perfil de cliente enumerável por profissional — ALTA
- `GET /api/fotos/{usuarioId}`: qualquer profissional (sem verificação) baixava a foto de qualquer cliente por id sequencial. Confirmado ao vivo.
- [x] Regra única `VisibilidadePedido`: foto do cliente só para ele, a equipe, quem tem pedido dele atribuído (cancelado não conta) ou quem vê um pedido aberto dele.

## 2. Aceite de pedido de outra categoria — ALTA
- `POST /aceitar` não conferia a categoria: o profissional virava `proEmail` e ganhava "relação" com o cliente (furaria o item 1).
- [x] Aceite exige a categoria (403, igual à proposta).

## 3. Detalhe de qualquer pedido aberto pelo id — MÉDIA
- `GET /api/pedidos/contratados/{id}` devolvia nome e id do cliente de qualquer pedido aberto, até depois de recusado.
- [x] Usa a mesma regra (categoria, verificação, convite do Chamar agora, recusados).

## 4. Fotos do pedido abertas para a categoria inteira — BAIXA/MÉDIA
- [x] `FotoPedidoService.podeVerDoPedido` usa a mesma regra.

## 5. `POST /api/pedidos/estimar` público grava sem limite
- [x] Anônimo e profissional devolvem sem gravar; cliente logado grava com o e-mail da sessão. `PedidoControllerTest` 4/4.

## 6. Contato do cliente com o aceite pendente e após cancelar — MÉDIA (reteste)
- O profissional recebia o `clientEmail` antes de o cliente confirmar e depois do cancelamento (o telefone e o endereço já eram escondidos no pendente).
- [x] `PedidoRespostaAdvice`: profissional do pedido sem `clientEmail` no pendente; no cancelado também sem telefone, endereço e ponto. Equipe e cliente não mudam.
- [x] Chat do profissional agrupa pelo `clientId` (a conversa não se divide quando o e-mail some).

## Validação
- [x] Suíte do backend 315/315; frontend 52/52; sintaxe JS ok
- [x] API recompilada (imagem a22f935261bc) e subiu sem erro
- [x] Reteste ao vivo do `seguranca`: itens 1–5 fechados
- [x] Revisor (1ª rodada): sem bloqueantes
- [x] Revisor no trecho novo: sem bloqueante (chave do chat: nenhum pedido sem `clientId`; a linha existe desde o 1º commit)
- [x] Reteste 2 ao vivo do `seguranca`: e-mail some no pendente e no cancelado; foto 404 no cancelado e no concluído
- [x] Notas do pedido limpas de e-mail/telefone no aceite pendente (mesma limpeza da oportunidade)
- [x] Suíte final: backend 315/315, frontend 52/52; API na imagem 7ed2e2f8e2c1

## Decisões tomadas (conferir)
- A relação que libera a foto do cliente vale só com pedido ATIVO: concluído e cancelado não contam (no histórico aparecem as iniciais). Dá para trocar por uma janela de dias depois de concluir.
- Área de atendimento e "online" ficam fora da regra de segurança: o próprio profissional controla os dois (e a área libera tudo sem ponto). Continuam filtrando a lista do /disponiveis.
- Ajudante da ajuda rápida (conta de cliente) convidado passa a ver a foto de quem pediu (a tela do convite já a mostrava, quebrada).
- Equipe (administrador, moderador, financeiro, suporte) segue vendo foto de perfil.

- Pedido CONCLUÍDO mantém o contato do cliente para o profissional (garantia, retorno); só a foto some. Dá para trocar por uma janela de dias.
- O id numérico do cliente segue na resposta do pedido (não é contato).

## Fora daqui (riscos aceitos ou para depois)
- Proposta sem área/convite/recusados (BAIXA): não cria relação.
- Cliente logado ainda pode criar estimativas em loop (BAIXA): falta limite por conta/IP.
- Aceitar de outra categoria dá 403 e pedido inexistente dá 404 (BAIXA): as outras checagens do aceite já revelam se o pedido existe.
- Profissional verificado pode trocar de categoria e passar a ver os pedidos abertos dela: por desenho; a barreira é a verificação de identidade.
- Qualquer papel da equipe vê foto de perfil de cliente sem motivo registrado.
- Obra aberta: qualquer profissional vê teto e início desejado (`ObraService.java:90`), sem contato.
- Commit/publicação só com pedido do usuário.
