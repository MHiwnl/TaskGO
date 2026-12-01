package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

/* Triagem do pentest (01/12/2026), modelo direto (o da produção):
   M1 a taxa só nascia com o "recebi" de quem atendeu; M2 cliente cancelava no local sem taxa;
   M3 taxa em aberto não bloqueava nada. */
class DinheiroDiretoTest {
    PendenciaRepository pendencias; PedidoContratadoRepository pedidos; UsuarioRepository usuarios; PagamentoService pagamentos;
    DinheiroService d;
    Usuario pro, cliente;
    static final long HORA = 60L * 60 * 1000, DIA = 24 * HORA;

    @BeforeEach void setup() {
        pendencias = mock(PendenciaRepository.class); pedidos = mock(PedidoContratadoRepository.class);
        usuarios = mock(UsuarioRepository.class); pagamentos = mock(PagamentoService.class);
        when(pagamentos.direto()).thenReturn(true);
        when(pagamentos.taxaDe(any())).thenReturn(new BigDecimal("0.15"));
        d = new DinheiroService(pendencias, pedidos, usuarios, mock(CarteiraRepository.class), mock(TransacaoFinanceiraRepository.class),
                pagamentos, mock(EventosService.class), new BigDecimal("0.20"), BigDecimal.TEN, new BigDecimal("50"));
        pro = new Usuario(); pro.setId(2L); pro.setEmail("pro@x.com"); pro.setTipo("profissional");
        cliente = new Usuario(); cliente.setId(1L); cliente.setEmail("cli@x.com"); cliente.setTipo("cliente");
        when(usuarios.findByEmailIgnoreCase("pro@x.com")).thenReturn(Optional.of(pro));
        when(pendencias.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(pendencias.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    Pedido direto(String status, Long concluidoHa) {
        Pedido p = new Pedido(); p.setId("p1"); p.setClientEmail("cli@x.com"); p.setClientId("1"); p.setProEmail("pro@x.com");
        p.setService("eletrica"); p.setPrice(100.0); p.setStatus(status);
        p.addExtra(DinheiroService.FORMA, DinheiroService.PIX_DIRETO);
        if (concluidoHa != null) p.setCompletedAt(System.currentTimeMillis() - concluidoHa);
        when(pedidos.findByIdForUpdate("p1")).thenReturn(Optional.of(p));
        when(pedidos.findById("p1")).thenReturn(Optional.of(p));
        return p;
    }
    static TaskgoPrincipal quem(Usuario u) { return new TaskgoPrincipal(u.getId(), u.getEmail(), "N", u.getTipo(), null); }

    /* ---------- M1 ---------- */
    @Test void semRegistroEm48HorasOPagamentoEPresumidoEATaxaNasce() {
        Pedido p = direto("concluido", 49 * HORA);
        d.presumir("p1");
        assertEquals(DinheiroService.PRESUMIDO, p.getPaid());
        ArgumentCaptor<Pendencia> taxa = ArgumentCaptor.forClass(Pendencia.class);
        verify(pendencias).saveAndFlush(taxa.capture());
        assertEquals("taxa:pedido:p1", taxa.getValue().getId(), "id fixo pela origem: rodar de novo não cria outra");
        assertEquals(Pendencia.TAXA_DINHEIRO, taxa.getValue().getTipo());
        assertEquals(0, new BigDecimal("15.00").compareTo(taxa.getValue().getValor()));
        assertEquals(2L, taxa.getValue().getUsuarioId());
    }
    /* Revisão: cobrar o cartão na mesma transação que grava a taxa deixava, num rollback, a próxima volta do job cobrar de novo.
       Agora presumir só grava; o job cobra depois, uma vez. */
    @Test void presumirNaoCobraOCartaoEOJobCobraUmaVezDepois() {
        direto("concluido", 49 * HORA);
        pro.addExtra(DinheiroService.CARTAO_TAXA, "cartao-1");
        when(usuarios.findById(2L)).thenReturn(Optional.of(pro));
        when(pagamentos.ativo()).thenReturn(true);
        Cobranca paga = mock(Cobranca.class); when(paga.getStatus()).thenReturn(Cobranca.PAGA);
        when(pagamentos.cobrar(any(), anyLong(), anyString(), anyString(), anyInt(), any(), anyString())).thenReturn(paga);

        assertNotNull(d.presumir("p1"));
        verify(pagamentos, never()).cobrar(any(), anyLong(), anyString(), anyString(), anyInt(), any(), anyString());

        Pedido outro = direto("concluido", 49 * HORA);
        when(pedidos.concluidosSemPagamentoAntes(anyLong())).thenReturn(List.of(outro));
        d.presumirRecebidos();
        verify(pagamentos, times(1)).cobrar(any(), eq(2L), eq("cartao"), eq("cartao-1"), eq(1), any(), eq("pendencia"));
    }
    @Test void dentroDoPrazoNadaAcontece() {
        Pedido p = direto("concluido", 1 * HORA);
        d.presumir("p1");
        assertNull(p.getPaid());
        verify(pendencias, never()).saveAndFlush(any());
    }
    @Test void pagamentoJaRegistradoNaoEPresumido() {
        Pedido p = direto("concluido", 49 * HORA); p.setPaid(DinheiroService.PIX_DIRETO);
        d.presumir("p1");
        assertEquals(DinheiroService.PIX_DIRETO, p.getPaid());
        verify(pendencias, never()).saveAndFlush(any());
    }
    @Test void depoisDePresumidoNaoDaParaRegistrarNemDizerQueNaoPagou() {
        Pedido p = direto("concluido", 49 * HORA); p.setPaid(DinheiroService.PRESUMIDO);
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> d.naoPago("p1", quem(pro))).getStatusCode().value());
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> d.receber("p1", quem(pro), null, false)).getStatusCode().value());
    }
    /* Revisão: obra e recorrente já cobram a taxa por etapa e por vez; presumir cobraria em dobro sobre o total. */
    @Test void obraERecorrenteNaoSaoPresumidos() {
        Pedido obra = direto("concluido", 49 * HORA); obra.addExtra("obra", true);
        assertTrue(ObraService.eh(obra));
        d.presumir("p1");
        assertNull(obra.getPaid());

        Pedido rec = direto("concluido", 49 * HORA); rec.addExtra("recorrente", Map.of("vezes", 4));
        assertTrue(RecorrenteService.eh(rec));
        d.presumir("p1");
        assertNull(rec.getPaid());
        verify(pendencias, never()).saveAndFlush(any());
    }
    @Test void jobSoOlhaPedidosDiretos() {
        Pedido online = direto("concluido", 49 * HORA); online.getExtra().put(DinheiroService.FORMA, DinheiroService.ONLINE);
        when(pedidos.concluidosSemPagamentoAntes(anyLong())).thenReturn(List.of(online));
        d.presumirRecebidos();
        assertNull(online.getPaid());
        verify(pendencias, never()).saveAndFlush(any());
    }

    /* ---------- M2 ---------- */
    @Test void clienteNaoCancelaServicoDiretoEmAndamento() {
        PedidoService service = new PedidoService(pedidos);
        Pedido atual = direto("em_andamento", null); atual.setPaid(null);
        Pedido cancela = new Pedido(); cancela.setStatus("cancelado");
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.atualizar("p1", "cli@x.com", cancela)).getStatusCode().value());
        verify(pedidos, never()).save(any());
    }
    @Test void clienteCancelaNoLocalEFicaATaxaDeCancelamentoParaQuemAtendeu() {
        Pedido p = direto("cancelado", null);
        when(pendencias.findByPedidoIdAndTipo("p1", Pendencia.TAXA_CANCELAMENTO)).thenReturn(Optional.empty(), Optional.of(mock(Pendencia.class)));
        d.clienteCancelouNoLocal(p);
        ArgumentCaptor<Pendencia> pend = ArgumentCaptor.forClass(Pendencia.class);
        verify(pendencias).save(pend.capture());
        assertEquals(Pendencia.TAXA_CANCELAMENTO, pend.getValue().getTipo());
        assertEquals(1L, pend.getValue().getUsuarioId(), "devida pelo cliente");
        assertEquals(2L, pend.getValue().getCredorId(), "a favor de quem atendeu");
        assertEquals(0, new BigDecimal("20.00").compareTo(pend.getValue().getValor()), "20% de R$ 100, entre R$ 10 e R$ 50");
        /* Revisão: sem a marcação, nem o cliente via como pagar nem quem atendeu via "O cliente me pagou". */
        assertEquals("nao_pago", p.getPaid());
        assertEquals(Pendencia.TAXA_CANCELAMENTO, ((Map<?, ?>) p.getExtra().get("naoPago")).get("tipo"));
        verify(pedidos).save(p);
        d.clienteCancelouNoLocal(p);
        verify(pendencias, times(1)).save(any());
    }
    /* Reteste do seguranca: "cheguei" falso com precisão inflada e o cliente, sem ninguém na porta, cancela. Sem prova, sem taxa. */
    @Test void chegadaSemConfirmacaoDoGpsNaoGeraTaxaDeCancelamento() {
        Pedido p = direto("cancelado", null); p.addExtra("chegadaImprecisa", true);
        d.clienteCancelouNoLocal(p);
        verify(pendencias, never()).save(any());
        assertNull(p.getPaid());
    }
    @Test void pedidoOnlineNaoGeraTaxaDeCancelamentoAqui() {
        Pedido p = direto("cancelado", null); p.getExtra().put(DinheiroService.FORMA, DinheiroService.ONLINE);
        d.clienteCancelouNoLocal(p);
        verify(pendencias, never()).save(any());
    }

    /* ---------- M3 ---------- */
    @Test void taxaVencidaHaMaisDeUmaSemanaBloqueiaAceiteEProposta() {
        Pendencia velha = new Pendencia("t1", 2L, null, "p0", Pendencia.TAXA_DINHEIRO, new BigDecimal("22.50"), System.currentTimeMillis() - 8 * DIA);
        when(pendencias.findByUsuarioIdAndStatusOrderByCriadaEmAsc(2L, Pendencia.ABERTA)).thenReturn(new ArrayList<>(List.of(velha)));
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> d.exigirTaxasEmDia(2L)).getStatusCode().value());
    }
    @Test void taxaRecenteNaoBloqueia() {
        Pendencia nova = new Pendencia("t2", 2L, null, "p0", Pendencia.TAXA_DINHEIRO, new BigDecimal("22.50"), System.currentTimeMillis() - DIA);
        Pendencia doCliente = new Pendencia("t3", 2L, 9L, "p0", Pendencia.SERVICO_NAO_PAGO, new BigDecimal("80.00"), System.currentTimeMillis() - 30 * DIA);
        when(pendencias.findByUsuarioIdAndStatusOrderByCriadaEmAsc(2L, Pendencia.ABERTA)).thenReturn(new ArrayList<>(List.of(nova, doCliente)));
        assertDoesNotThrow(() -> d.exigirTaxasEmDia(2L));
    }
}
