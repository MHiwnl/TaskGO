package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/* Travas dos caminhos de dinheiro achados na auditoria: taxa em dobro, resgate sem resposta e transferência do admin. */
class TravasDinheiroTest {

    @Test void recebiRepetidoCriaUmaTaxaSo() {
        PendenciaRepository pendencias = mock(PendenciaRepository.class);
        PagamentoService pagamentos = mock(PagamentoService.class);
        DinheiroService d = new DinheiroService(pendencias, mock(PedidoContratadoRepository.class), mock(UsuarioRepository.class), mock(CarteiraRepository.class),
                mock(TransacaoFinanceiraRepository.class), pagamentos, mock(EventosService.class), new BigDecimal("0.20"), BigDecimal.TEN, new BigDecimal("50"));
        when(pendencias.existsById("taxa:etapa:e1")).thenReturn(false, true);
        when(pendencias.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        d.registrarTaxa(7L, "p1", "etapa:e1", new BigDecimal("12.00"));
        d.registrarTaxa(7L, "p1", "etapa:e1", new BigDecimal("12.00"));

        verify(pendencias, times(1)).saveAndFlush(argThat(x -> "taxa:etapa:e1".equals(x.getId())));
    }

    @Test void resgateSemRespostaDoAsaasNaoDevolveOSaldo() {
        SolicitacaoSaqueRepository saques = mock(SolicitacaoSaqueRepository.class);
        CarteiraRepository carteiras = mock(CarteiraRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PagamentoService pagamentos = mock(PagamentoService.class);
        AsaasCliente asaas = mock(AsaasCliente.class);
        SolicitacaoSaque s = new SolicitacaoSaque("s1", 7L, new BigDecimal("80.00"), "chave-1", 1L);
        Usuario u = new Usuario(); u.setId(7L); u.addExtra("chavePix", Map.of("tipo", "EMAIL", "chave", "pro@exemplo.test"));
        when(saques.findById("s1")).thenReturn(Optional.of(s));
        when(usuarios.findById(7L)).thenReturn(Optional.of(u));
        when(pagamentos.asaasAtivo()).thenReturn(true);
        when(asaas.transferirPix(any(), anyString(), anyString(), anyString())).thenThrow(new AsaasCliente.Erro(503, "O Asaas não respondeu."));
        when(saques.reservarEnvio(eq("s1"), anyLong())).thenReturn(1);

        new ResgateService(saques, carteiras, usuarios, mock(TransacaoFinanceiraRepository.class), pagamentos, asaas, mock(NotificacaoService.class)).enviar("s1");

        assertEquals("VERIFICAR", s.getStatus());
        verify(carteiras, never()).findByUsuarioIdForUpdate(any());
    }

    /* Regressão (pentest 30/11): o mesmo resgate enviado duas vezes ao mesmo tempo mandava dois Pix. O segundo envio
       não consegue reservar (o banco devolve 0 linhas) e não chama o Asaas nem mexe no saldo. */
    /* Envio preso em ENVIANDO (erro depois do Pix) vai para a conferência da equipe depois de 10 minutos contados da RESERVA,
       não do pedido de resgate: um saque antigo cujo envio foi reservado agora não pode ir para conferência no meio do Pix. */
    @Test void envioPresoVaiParaConferenciaContandoDaReserva() {
        SolicitacaoSaqueRepository saques = mock(SolicitacaoSaqueRepository.class);
        long agora = System.currentTimeMillis();
        SolicitacaoSaque recente = new SolicitacaoSaque("s3", 7L, new BigDecimal("50.00"), "k3", agora - 3_600_000L);   // pedido há 1 hora
        recente.situacao("ENVIANDO"); org.springframework.test.util.ReflectionTestUtils.setField(recente, "envioEm", agora - 60_000L);   // reservado há 1 min
        SolicitacaoSaque preso = new SolicitacaoSaque("s4", 7L, new BigDecimal("50.00"), "k4", agora - 3_600_000L);
        preso.situacao("ENVIANDO"); org.springframework.test.util.ReflectionTestUtils.setField(preso, "envioEm", agora - 11 * 60_000L);   // reservado há 11 min
        when(saques.findByStatus("ENVIANDO")).thenReturn(java.util.List.of(recente, preso));
        new ResgateService(saques, mock(CarteiraRepository.class), mock(UsuarioRepository.class), mock(TransacaoFinanceiraRepository.class),
                mock(PagamentoService.class), mock(AsaasCliente.class), mock(NotificacaoService.class)).conferirPendentes();
        assertEquals("ENVIANDO", recente.getStatus(), "envio em andamento não vai para a conferência");
        assertEquals("VERIFICAR", preso.getStatus(), "envio preso há mais de 10 minutos vai para a equipe");
    }

    @Test void resgateRepetidoAoMesmoTempoMandaUmPixSo() {
        SolicitacaoSaqueRepository saques = mock(SolicitacaoSaqueRepository.class);
        CarteiraRepository carteiras = mock(CarteiraRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PagamentoService pagamentos = mock(PagamentoService.class);
        AsaasCliente asaas = mock(AsaasCliente.class);
        SolicitacaoSaque s = new SolicitacaoSaque("s2", 7L, new BigDecimal("500.00"), "chave-2", 1L);
        Usuario u = new Usuario(); u.setId(7L); u.addExtra("chavePix", Map.of("tipo", "EMAIL", "chave", "pro@exemplo.test"));
        when(saques.findById("s2")).thenReturn(Optional.of(s));
        when(usuarios.findById(7L)).thenReturn(Optional.of(u));
        when(pagamentos.asaasAtivo()).thenReturn(true);
        when(asaas.transferirPix(any(), anyString(), anyString(), anyString())).thenReturn(new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("id", "tr_1"));
        when(asaas.transferencia("tr_1")).thenReturn(new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("status", "PENDING"));
        when(saques.reservarEnvio(eq("s2"), anyLong())).thenReturn(1, 0);   // o primeiro envio reserva; o segundo, ao mesmo tempo, não
        ResgateService r = new ResgateService(saques, carteiras, usuarios, mock(TransacaoFinanceiraRepository.class), pagamentos, asaas, mock(NotificacaoService.class));

        r.enviar("s2");
        s.situacao("SOLICITADO");   // o segundo leu a linha antes do primeiro gravar
        r.enviar("s2");

        verify(asaas, times(1)).transferirPix(any(), anyString(), anyString(), anyString());
        verify(carteiras, never()).findByUsuarioIdForUpdate(any());
    }

    @Test void transferenciaDoAdminNaoLevaODinheiroDosUsuarios() {
        PagamentoService pagamentos = mock(PagamentoService.class);
        AsaasCliente asaas = mock(AsaasCliente.class);
        ModeracaoService moderacao = mock(ModeracaoService.class);
        CarteiraRepository carteiras = mock(CarteiraRepository.class);
        when(pagamentos.asaasAtivo()).thenReturn(true);
        when(asaas.configurado()).thenReturn(true);
        when(moderacao.administrador("adm@exemplo.test")).thenReturn(true);
        when(asaas.saldo()).thenReturn(new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("balance", "500.00"));
        when(carteiras.totalDosUsuarios()).thenReturn(new BigDecimal("300.00"));
        AdminFinanceiroController c = new AdminFinanceiroController(mock(CobrancaRepository.class), mock(TransacaoFinanceiraRepository.class), mock(UsuarioRepository.class), pagamentos, asaas, moderacao);
        c.setCarteiras(carteiras);
        var auth = new UsernamePasswordAuthenticationToken(new TaskgoPrincipal(1L, "adm@exemplo.test", "Adm", "administrador", null), null, java.util.List.of());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> c.transferir(new AdminFinanceiroController.Transferencia(new BigDecimal("250.00"), "EMAIL", "dono@exemplo.test", null), auth));
        assertTrue(e.getReason().contains("200,00"), e.getReason());
        verify(asaas, never()).transferirPix(any(), anyString(), anyString(), anyString());
    }
}
