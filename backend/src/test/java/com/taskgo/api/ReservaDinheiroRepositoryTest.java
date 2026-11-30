package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    @Test void envioDoResgateSoPodeSerReservadoUmaVez() {
        saques.saveAndFlush(new SolicitacaoSaque("s1", 7L, new BigDecimal("500.00"), "chave-1", 1L));

        assertEquals(1, saques.reservarEnvio("s1", 5L));
        assertEquals(0, saques.reservarEnvio("s1", 6L), "o segundo envio não passa");
        em.clear();
        assertEquals("ENVIANDO", saques.findById("s1").orElseThrow().getStatus());
    }
}
