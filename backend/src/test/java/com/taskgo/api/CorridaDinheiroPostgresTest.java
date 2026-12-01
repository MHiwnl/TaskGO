package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Corridas de dinheiro no Postgres de verdade (o H2 dos outros testes não reproduz duas transações ao mesmo tempo).
 * Prova as correções do pentest de 30/11/2026: repasse liberado em dobro (C2) e Pix de resgate enviado em dobro (C3).
 *
 * Só roda com TASKGO_PG_URL apontando para um banco VAZIO de teste; a suíte normal (H2) o pula. As migrações Flyway
 * são aplicadas nesse banco e o Hibernate valida o esquema, então ele também prova as migrações no Postgres.
 * Como rodar: .\scripts\testar-postgres.ps1 (docs/TESTES.md).
 */
@EnabledIfEnvironmentVariable(named = "TASKGO_PG_URL", matches = ".+")
@DataJpaTest(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED) // cada thread abre a própria transação; o teste não segura nada
class CorridaDinheiroPostgresTest {
    @DynamicPropertySource static void banco(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TASKGO_PG_URL"));
        r.add("spring.datasource.username", () -> System.getenv().getOrDefault("TASKGO_PG_USER", "taskgo_app"));
        r.add("spring.datasource.password", () -> System.getenv().getOrDefault("TASKGO_PG_PASSWORD", ""));
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        r.add("spring.datasource.hikari.maximum-pool-size", () -> "20");
    }

    static final int THREADS = 8;

    @Autowired PedidoContratadoRepository pedidos;
    @Autowired SolicitacaoSaqueRepository saques;
    @Autowired CobrancaRepository cobrancas;
    @Autowired UsuarioRepository usuarios;
    @Autowired CarteiraRepository carteiras;
    @Autowired TransacaoFinanceiraRepository transacoes;
    @Autowired CartaoRepository cartoes;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager tm;

    TransactionTemplate tx() { return new TransactionTemplate(tm); }

    Usuario usuario(String tipo) {
        Usuario u = new Usuario(); u.setNome("Corrida"); u.setEmail(tipo + "-" + UUID.randomUUID() + "@exemplo.test");
        u.setTipo(tipo); u.setCredentialVersion(0);
        return tx().execute(s -> usuarios.saveAndFlush(u));
    }

    /** Dispara as tarefas ao mesmo tempo (barreira) e espera todas; devolve as exceções de quem falhou. */
    static List<Throwable> juntos(List<Callable<Object>> tarefas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tarefas.size());
        CyclicBarrier largada = new CyclicBarrier(tarefas.size());
        try {
            List<Future<Object>> fs = new ArrayList<>();
            for (Callable<Object> t : tarefas) fs.add(pool.submit(() -> { largada.await(10, TimeUnit.SECONDS); return t.call(); }));
            List<Throwable> erros = new ArrayList<>();
            for (Future<Object> f : fs) {
                try { f.get(60, TimeUnit.SECONDS); }
                catch (ExecutionException e) { erros.add(e.getCause()); }
            }
            return erros;
        } finally { pool.shutdownNow(); }
    }

    /* ---------- C2: repasse ---------- */

    /** A semântica que a correção usa: a 2ª transação ESPERA a 1ª (que reservou e ainda não confirmou) e depois acha 0 linhas. */
    @Test void reservaDeRepasseEsperaATransacaoAbertaEDepoisNaoPassa() throws Exception {
        String id = novoPedidoRetido(usuario("cliente"), usuario("profissional"));
        CountDownLatch reservou = new CountDownLatch(1);
        Future<Integer> primeira = Executors.newSingleThreadExecutor().submit(() -> tx().execute(s -> {
            int n = pedidos.reservarLiberacao(id);
            reservou.countDown();
            try { Thread.sleep(800); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return n;
        }));
        assertTrue(reservou.await(10, TimeUnit.SECONDS));
        long inicio = System.nanoTime();
        Integer segunda = tx().execute(s -> pedidos.reservarLiberacao(id));
        long esperouMs = (System.nanoTime() - inicio) / 1_000_000;
        assertEquals(1, primeira.get(10, TimeUnit.SECONDS));
        assertEquals(0, segunda, "depois que a primeira confirma, a segunda não encontra mais o pedido retido");
        assertTrue(esperouMs >= 300, "a segunda deve esperar a trava da primeira (esperou " + esperouMs + " ms)");
    }

    /** Ponta a ponta: confirmações do cliente e liberações por prazo/equipe ao mesmo tempo creditam uma vez só, sem deadlock. */
    @Test void liberacoesSimultaneasCreditamOProfissionalUmaVez() throws Exception {
        Usuario cliente = usuario("cliente"), pro = usuario("profissional");
        String id = novoPedidoRetido(cliente, pro);
        PagamentoService servico = pagamentos();

        List<Callable<Object>> tarefas = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            /* Metade pelo caminho do cliente (trava a linha); metade lendo o pedido sem trava, como o job e a equipe fariam
               antes da correção: só a reserva condicional segura esses. */
            if (i % 2 == 0) tarefas.add(() -> tx().execute(s -> { servico.confirmarConclusao(id, cliente.getId()); return null; }));
            else tarefas.add(() -> tx().execute(s -> { servico.liberar(pedidos.findById(id).orElseThrow()); return null; }));
        }
        List<Throwable> erros = juntos(tarefas);

        /* Quem chega depois pelo caminho do cliente recebe 409 ("não está esperando confirmação"); nada além disso. */
        for (Throwable e : erros) {
            assertTrue(e instanceof org.springframework.web.server.ResponseStatusException r && r.getStatusCode().value() == 409,
                    "erro inesperado (deadlock?): " + e);
        }
        BigDecimal saldo = tx().execute(s -> carteiras.findByUsuarioId(pro.getId()).orElseThrow().getSaldoDisponivel());
        assertEquals(0, new BigDecimal("85.00").compareTo(saldo), "R$ 100 menos 15% de taxa, creditado uma vez: " + saldo);
        long repasses = tx().execute(s -> transacoes.findAll().stream().filter(t -> id.equals(t.getReferencia()) && "REPASSE".equals(t.getTipo())).count());
        assertEquals(1, repasses);
        assertEquals("liberado", tx().execute(s -> pedidos.findById(id).orElseThrow().getPaid()));
    }

    String novoPedidoRetido(Usuario cliente, Usuario pro) {
        String id = "cr" + UUID.randomUUID().toString().replace("-", "").substring(0, 20); // ids de cobrança cabem em 40
        return tx().execute(s -> {
            Pedido p = new Pedido();
            ReflectionTestUtils.setField(p, "id", id);
            p.setClientEmail(cliente.getEmail()); p.setClientId(String.valueOf(cliente.getId())); p.setProEmail(pro.getEmail());
            p.setService("eletrica"); p.setPrice(100.0); p.setStatus("concluido"); p.setPaid("retido");
            p.setExtra(Map.of("liberacao", "aguardando"));
            pedidos.saveAndFlush(p);
            Cobranca c = new Cobranca("cob-" + id, id, cliente.getId(), "pix", "principal", new BigDecimal("100.00"), "asaas", System.currentTimeMillis());
            c.pagar(System.currentTimeMillis());
            cobrancas.saveAndFlush(c);
            return id;
        });
    }

    PagamentoService pagamentos() {
        PagamentoService s = new PagamentoService("asaas", new BigDecimal("0.15"), cobrancas, cartoes, pedidos, usuarios, carteiras, transacoes,
                mock(ProvedorPix.class), mock(EventosService.class), mock(PublicacaoPedidoService.class));
        ReflectionTestUtils.setField(s, "em", em);
        return s;
    }

    /* ---------- C3: Pix de resgate ---------- */

    @Test void reservaDeEnvioEsperaATransacaoAbertaEDepoisNaoPassa() throws Exception {
        String id = novoSaque(usuario("profissional"));
        CountDownLatch reservou = new CountDownLatch(1);
        Future<Integer> primeira = Executors.newSingleThreadExecutor().submit(() -> tx().execute(s -> {
            int n = saques.reservarEnvio(id, System.currentTimeMillis());
            reservou.countDown();
            try { Thread.sleep(800); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return n;
        }));
        assertTrue(reservou.await(10, TimeUnit.SECONDS));
        long inicio = System.nanoTime();
        Integer segunda = tx().execute(s -> saques.reservarEnvio(id, System.currentTimeMillis()));
        long esperouMs = (System.nanoTime() - inicio) / 1_000_000;
        assertEquals(1, primeira.get(10, TimeUnit.SECONDS));
        assertEquals(0, segunda);
        assertTrue(esperouMs >= 300, "a segunda deve esperar a trava da primeira (esperou " + esperouMs + " ms)");
    }

    /** O mesmo resgate disparado várias vezes ao mesmo tempo (pedido repetido): o Pix sai uma vez só. */
    @Test void enviosSimultaneosDoMesmoResgateMandamUmPixSo() throws Exception {
        Usuario pro = usuario("profissional");
        tx().execute(s -> { Usuario u = usuarios.findById(pro.getId()).orElseThrow();
            u.addExtra("chavePix", Map.of("tipo", "EMAIL", "chave", "pix@exemplo.test")); return usuarios.saveAndFlush(u); });
        String id = novoSaque(pro);

        PagamentoService pagamentos = mock(PagamentoService.class);
        when(pagamentos.asaasAtivo()).thenReturn(true);
        AsaasCliente asaas = mock(AsaasCliente.class);
        AtomicInteger pix = new AtomicInteger();
        ObjectMapper json = new ObjectMapper();
        when(asaas.transferirPix(any(), anyString(), anyString(), anyString())).thenAnswer(inv -> {
            pix.incrementAndGet();
            Thread.sleep(300); // a chamada ao banco demora: é a janela em que o segundo envio entraria
            return json.readTree("{\"id\":\"tr-1\",\"status\":\"PENDING\"}");
        });
        when(asaas.transferencia(anyString())).thenReturn(json.readTree("{\"status\":\"PENDING\"}"));
        ResgateService resgate = new ResgateService(saques, carteiras, usuarios, transacoes, pagamentos, asaas, mock(NotificacaoService.class));
        resgate.setTx(tm);

        List<Callable<Object>> tarefas = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) tarefas.add(() -> tx().execute(s -> { resgate.enviar(id); return null; }));
        List<Throwable> erros = juntos(tarefas);

        assertTrue(erros.isEmpty(), "erros: " + erros);
        assertEquals(1, pix.get(), "o Pix deve sair uma única vez");
        assertEquals("PROCESSANDO", tx().execute(s -> saques.findById(id).orElseThrow().getStatus()));
    }

    String novoSaque(Usuario pro) {
        String id = "sq" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        tx().execute(s -> saques.saveAndFlush(new SolicitacaoSaque(id, pro.getId(), new BigDecimal("50.00"), "idem-" + id, System.currentTimeMillis())));
        return id;
    }
}
