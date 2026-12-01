package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/* Pentest 01/12/2026: qualquer profissional baixava a foto de qualquer cliente pelo id, aceitava pedido de outra
   categoria (ganhando "relação" com o cliente) e abria qualquer pedido aberto pelo id. Regra única: VisibilidadePedido. */
class VisibilidadePedidoTest {
    PedidoContratadoRepository pedidos; UsuarioRepository usuarios; ServicosProfissional servicos; ExigenciaVerificacao exigencia;
    VisibilidadePedido vis; FotoController fotos;
    Usuario cliente, pro, ajudante;

    @BeforeEach void setup() {
        pedidos = mock(PedidoContratadoRepository.class); usuarios = mock(UsuarioRepository.class);
        servicos = mock(ServicosProfissional.class); exigencia = mock(ExigenciaVerificacao.class);
        vis = new VisibilidadePedido(pedidos, usuarios); vis.setServicosPro(servicos); vis.setExigencia(exigencia);
        fotos = new FotoController(usuarios); fotos.setVisibilidade(vis);
        cliente = usuario(1L, "cli@x.com", "cliente");
        cliente.addExtra("taskgoData", Map.of("profile", Map.of("photo", "data:image/png;base64,iVBORw0KGgo=")));
        pro = usuario(2L, "pro@x.com", "profissional");
        ajudante = usuario(3L, "aju@x.com", "cliente");
        when(exigencia.liberado(pro)).thenReturn(true);
        when(servicos.faz(pro, "eletrica")).thenReturn(true);
        when(servicos.faz(pro, "chaveiro")).thenReturn(false);
    }

    static Usuario usuario(long id, String email, String tipo) {
        Usuario u = new Usuario(); u.setId(id); u.setEmail(email); u.setTipo(tipo); u.setNome("N"); return u;
    }
    static UsernamePasswordAuthenticationToken logado(Usuario u) {
        return new UsernamePasswordAuthenticationToken(new TaskgoPrincipal(u.getId(), u.getEmail(), "N", u.getTipo(), null), null, List.of());
    }
    static Pedido aberto(String servico) {
        Pedido p = new Pedido(); p.setId("p1"); p.setService(servico); p.setStatus("aguardando"); p.setClientEmail("cli@x.com"); return p;
    }
    int statusFoto(Usuario quem) {
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        try { return fotos.obter(1L, logado(quem)).getStatusCode().value(); }
        catch (ResponseStatusException e) { return e.getStatusCode().value(); }
    }

    /* ---------- Foto de perfil do cliente ---------- */
    @Test void profissionalSemRelacaoNaoBaixaFotoDeCliente() {
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        assertEquals(404, statusFoto(pro));
    }
    @Test void profissionalComPedidoAtivoAtribuidoVeFoto() {
        when(pedidos.existsByClientEmailIgnoreCaseAndProEmailIgnoreCaseAndStatusNotIn("cli@x.com", "pro@x.com", VisibilidadePedido.ENCERRADOS)).thenReturn(true);
        assertEquals(200, statusFoto(pro));
    }
    @Test void pedidoEncerradoNaoContaComoRelacao() {
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        assertEquals(404, statusFoto(pro));
        /* Concluído e cancelado ficam fora: um atendimento (ou um aceite seguido de cancelamento) não dá acesso para sempre. */
        assertTrue(VisibilidadePedido.ENCERRADOS.containsAll(List.of("concluido", "cancelado")));
        verify(pedidos).existsByClientEmailIgnoreCaseAndProEmailIgnoreCaseAndStatusNotIn("cli@x.com", "pro@x.com", VisibilidadePedido.ENCERRADOS);
    }
    @Test void profissionalDaCategoriaComPedidoAbertoDoClienteVeFoto() {
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        when(pedidos.findByClientEmailIgnoreCaseAndStatusIgnoreCaseAndProEmailIsNull("cli@x.com", "aguardando")).thenReturn(List.of(aberto("eletrica")));
        assertEquals(200, statusFoto(pro));
    }
    @Test void profissionalDeOutraCategoriaNaoVeFotoMesmoComPedidoAberto() {
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        when(pedidos.findByClientEmailIgnoreCaseAndStatusIgnoreCaseAndProEmailIsNull("cli@x.com", "aguardando")).thenReturn(List.of(aberto("chaveiro")));
        assertEquals(404, statusFoto(pro));
    }
    @Test void clienteVeAPropriaFoto() {
        assertEquals(200, statusFoto(cliente));
    }
    /* Pentest 01/12/2026: qualquer papel da equipe baixava a foto de qualquer cliente, sem motivo. */
    @Test void equipeSoVeFotoDeClienteComMotivoDeModeracao() {
        ModeracaoService moderacao = mock(ModeracaoService.class);
        fotos.setModeracao(moderacao);
        Usuario sup = usuario(9L, "sup@x.com", "suporte"), fin = usuario(10L, "fin@x.com", "financeiro");
        assertEquals(404, statusFoto(sup), "sem denúncia nem recurso em análise");
        when(moderacao.motivoParaVerPessoa(1L)).thenReturn(true);
        assertEquals(200, statusFoto(sup), "suporte tem a área de moderação");
        assertEquals(404, statusFoto(fin), "financeiro não tem a área de moderação, mesmo com motivo");
    }
    @Test void outroClienteNaoVe() {
        when(usuarios.findById(3L)).thenReturn(Optional.of(ajudante));
        assertEquals(404, statusFoto(ajudante));
    }
    @Test void semARegraCarregadaNega() {
        FotoController semRegra = new FotoController(usuarios);
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> semRegra.obter(1L, logado(pro))).getStatusCode().value());
    }

    /* ---------- Pedido aberto visível ---------- */
    @Test void naoVerificadoNaoVe() {
        when(exigencia.liberado(pro)).thenReturn(false);
        assertFalse(vis.abertoVisivelPara(pro, aberto("eletrica")));
    }
    @Test void recusadoPeloClienteNaoVe() {
        Pedido p = aberto("eletrica"); p.getExtra().put("recusados", new ArrayList<>(List.of(2L)));
        assertFalse(vis.abertoVisivelPara(pro, p));
    }
    @Test void chamarAgoraSoParaQuemFoiChamado() {
        Pedido p = aberto("eletrica"); p.getExtra().put("modo", "agora");
        assertFalse(vis.abertoVisivelPara(pro, p));
        p.getExtra().put("notificados", new ArrayList<>(List.of(2L)));
        assertTrue(vis.abertoVisivelPara(pro, p));
    }
    @Test void pedidoJaAtribuidoNaoEAberto() {
        Pedido p = aberto("eletrica"); p.setProEmail("outro@x.com");
        assertFalse(vis.abertoVisivelPara(pro, p));
    }
    @Test void ajudaRapidaSoParaOAjudanteChamado() {
        Pedido p = aberto(AjudaRapida.SERVICO);
        assertFalse(vis.abertoVisivelPara(ajudante, p));
        p.getExtra().put("notificados", new ArrayList<>(List.of(3L)));
        assertTrue(vis.abertoVisivelPara(ajudante, p));
    }

    /* ---------- Aceite e detalhe pelo controller ---------- */
    PedidoContratadoController controller(PedidoService service) {
        PedidoContratadoController c = new PedidoContratadoController(service, usuarios, mock(LocalizacaoPedidoService.class),
                mock(ModeracaoService.class), mock(EventosService.class), pedidos);
        c.setServicosPro(servicos); c.setVisibilidade(vis);
        return c;
    }
    @Test void profissionalNaoAceitaPedidoDeOutraCategoria() {
        PedidoService service = mock(PedidoService.class);
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        when(pedidos.findById("p1")).thenReturn(Optional.of(aberto("chaveiro")));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> controller(service).aceitar("p1", logado(pro))).getStatusCode().value());
        verify(service, never()).aceitar(anyString(), anyString());
    }
    @Test void profissionalNaoAbreOportunidadeDeOutraCategoriaPeloId() {
        PedidoService service = mock(PedidoService.class);
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        when(service.encontrarDisponivel("p1")).thenReturn(Optional.of(aberto("chaveiro")));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> controller(service).obter("p1", logado(pro))).getStatusCode().value());
    }
}
