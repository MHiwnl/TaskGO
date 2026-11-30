package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/* Foto do pedido: a equipe só vê com motivo de moderação (o mesmo da conversa) ou em pagamento com problema aberto. */
class FotoPedidoServiceTest {
    private FotoPedidoRepository fotos;
    private PedidoContratadoRepository pedidos;
    private UsuarioRepository usuarios;
    private DenunciaRepository denuncias;
    private FotoPedidoService svc;
    private Pedido pedido;
    private final UsernamePasswordAuthenticationToken ana = token(1L, "ana@taskgo.com", "cliente");
    private final UsernamePasswordAuthenticationToken moderador = token(7L, "mod@taskgo.com", "moderador");
    private final UsernamePasswordAuthenticationToken suporte = token(6L, "sup@taskgo.com", "suporte");
    private final UsernamePasswordAuthenticationToken financeiro = token(8L, "fin@taskgo.com", "financeiro");

    private static TaskgoPrincipal principal(UsernamePasswordAuthenticationToken t) { return (TaskgoPrincipal) t.getPrincipal(); }

    private static UsernamePasswordAuthenticationToken token(Long id, String email, String tipo) {
        return new UsernamePasswordAuthenticationToken(new TaskgoPrincipal(id, email, "Pessoa " + id, tipo, null), null, List.of());
    }

    @BeforeEach void setup() {
        fotos = mock(FotoPedidoRepository.class); pedidos = mock(PedidoContratadoRepository.class);
        usuarios = mock(UsuarioRepository.class); denuncias = mock(DenunciaRepository.class);
        ModeracaoService moderacao = new ModeracaoService(usuarios, "adm@taskgo.com");
        moderacao.setDenuncias(denuncias); moderacao.setRecursos(mock(RecursoRepository.class));
        svc = new FotoPedidoService(fotos, pedidos, usuarios);
        svc.setModeracao(moderacao);
        pedido = new Pedido(); pedido.setId("p1"); pedido.setClientEmail("ana@taskgo.com"); pedido.setProEmail("pro@taskgo.com");
        when(pedidos.findById("p1")).thenReturn(Optional.of(pedido));
        when(fotos.findById("f1")).thenReturn(Optional.of(new FotoPedido("f1", "p1", 1L, "pedido", "image/jpeg", 10, 10, new byte[]{1}, 1000L)));
    }

    @Test void financeiroSemMotivoNaoVeFotoDoPedido() {
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> svc.abrir("f1", principal(financeiro))).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> svc.doPedido("p1", principal(financeiro))).getStatusCode().value());
    }

    @Test void suporteSemMotivoNaoVeFotoDoPedido() {
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> svc.abrir("f1", principal(suporte))).getStatusCode().value());
    }

    @Test void moderadorSoVeComMotivoDeModeracao() {
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> svc.abrir("f1", principal(moderador))).getStatusCode().value());
        when(denuncias.existsByPedidoIdAndStatus("p1", "em_analise")).thenReturn(true);
        assertNotNull(svc.abrir("f1", principal(moderador)));
    }

    @Test void pagamentosVeSoComProblemaDePagamentoAberto() {
        pedido.getExtra().put("liberacao", "liberado");
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> svc.abrir("f1", principal(financeiro))).getStatusCode().value());
        pedido.getExtra().put("liberacao", "problema");
        assertNotNull(svc.abrir("f1", principal(financeiro)));
        assertNotNull(svc.doPedido("p1", principal(financeiro)));
    }

    @Test void participanteContinuaVendo() {
        assertNotNull(svc.abrir("f1", principal(ana)));
    }
}
