package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

/* As reservas que impedem repasse e Pix de resgate em dobro, no banco real (H2): a primeira passa, a segunda encontra 0 linhas.
   (A espera entre duas transações ao mesmo tempo é do Postgres; aqui fica provado o UPDATE condicional.) */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:taskgo-reservas;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
class ReservaDinheiroRepositoryTest {
    @Autowired private PedidoContratadoRepository pedidos;
    @Autowired private SolicitacaoSaqueRepository saques;
    @Autowired private EntityManager em;

    @Test void repasseSoPodeSerReservadoUmaVez() {
        Pedido p = new Pedido();
        ReflectionTestUtils.setField(p, "id", "p1");
        p.setClientEmail("c@exemplo.test"); p.setService("eletrica"); p.setPrice(100.0); p.setStatus("concluido"); p.setPaid("retido");
        pedidos.saveAndFlush(p);

        assertEquals(1, pedidos.reservarLiberacao("p1"));
        assertEquals(0, pedidos.reservarLiberacao("p1"), "a segunda liberação não passa");
        em.clear();
        assertEquals("liberando", pedidos.findById("p1").orElseThrow().getPaid());
    }

    @Test void pedidoQueNaoEstaRetidoNaoLibera() {
        Pedido p = new Pedido();
        ReflectionTestUtils.setField(p, "id", "p2");
        p.setClientEmail("c@exemplo.test"); p.setService("eletrica"); p.setPrice(100.0); p.setStatus("concluido"); p.setPaid("liberado");
        pedidos.saveAndFlush(p);
        assertEquals(0, pedidos.reservarLiberacao("p2"));
    }

    /* Revisão 01/12/2026: o @Modifying ficou em cima da consulta do job e saiu do UPDATE do "recebi"; com mock ninguém viu.
       Aqui o repositório é o de verdade: o UPDATE roda e a consulta do pagamento presumido devolve só o que venceu. */
    private Pedido concluido(String id, long concluidoEm, String forma, Object... extra) {
        Pedido p = new Pedido(); ReflectionTestUtils.setField(p, "id", id);
        p.setClientEmail("c@exemplo.test"); p.setService("eletrica"); p.setPrice(100.0); p.setStatus("concluido");
        p.setCompletedAt(concluidoEm);
        if (forma != null) p.addExtra(DinheiroService.FORMA, forma);
        for (int i = 0; i < extra.length; i += 2) p.addExtra((String) extra[i], extra[i + 1]);
        return pedidos.saveAndFlush(p);
    }

    @Test void recebiDiretoReservaUmaVezEOJobAchaSoOVencido() {
        long agora = System.currentTimeMillis(), velho = agora - 49L * 3600_000, prazo = agora - 48L * 3600_000;
        concluido("d1", velho, DinheiroService.PIX_DIRETO);
        concluido("d2", agora - 3600_000, DinheiroService.PIX_DIRETO);  // dentro do prazo
        concluido("d3", velho, DinheiroService.DINHEIRO);
        /* Revisão: o que o job ignora não pode entrar no lote, senão ocupa a fila para sempre. */
        concluido("x1", velho, DinheiroService.ONLINE);
        concluido("x2", velho, null);
        concluido("x3", velho, DinheiroService.PIX_DIRETO, "obra", true);
        concluido("x4", velho, DinheiroService.DINHEIRO, "recorrente", java.util.Map.of("vezes", 4));
        em.clear();

        assertEquals(java.util.List.of("d1", "d3"), pedidos.concluidosSemPagamentoAntes(prazo).stream().map(Pedido::getId).sorted().toList(),
                "só os diretos vencidos; online, sem forma, obra e recorrente ficam fora");

        assertEquals(1, pedidos.reservarPagamentoDireto("d1", "pix_direto"));
        assertEquals(0, pedidos.reservarPagamentoDireto("d1", "dinheiro"), "o segundo recebi não passa");
        em.clear();
        assertEquals("pix_direto", pedidos.findById("d1").orElseThrow().getPaid());
        assertEquals(java.util.List.of("d3"), pedidos.concluidosSemPagamentoAntes(prazo).stream().map(Pedido::getId).toList(),
                "com o pagamento registrado, o job não presume mais esse");
    }

    @Test void envioDoResgateSoPodeSerReservadoUmaVez() {
        saques.saveAndFlush(new SolicitacaoSaque("s1", 7L, new BigDecimal("500.00"), "chave-1", 1L));

        assertEquals(1, saques.reservarEnvio("s1", 5L));
        assertEquals(0, saques.reservarEnvio("s1", 6L), "o segundo envio não passa");
        em.clear();
        assertEquals("ENVIANDO", saques.findById("s1").orElseThrow().getStatus());
    }
}
