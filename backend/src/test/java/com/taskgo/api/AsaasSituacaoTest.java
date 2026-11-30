package com.taskgo.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/* Regressão (teste de ponta a ponta no sandbox, 30/11): o Asaas devolve a cobrança cancelada com
   status "PENDING" e deleted=true. O TaskGO lia só o status e o Pix cancelado ficava pendente para sempre
   (a conta nem podia ser excluída: "há um pagamento em andamento"). */
class AsaasSituacaoTest {
    private final ObjectMapper json = new ObjectMapper();

    private String situacao(String corpo) throws Exception { return AsaasCliente.situacao(json.readTree(corpo)); }

    @Test void cobrancaRemovidaContaComoCancelada() throws Exception {
        assertEquals("CANCELADA", situacao("{\"status\":\"PENDING\",\"deleted\":true}"));
        assertEquals("CANCELADA", situacao("{\"status\":\"OVERDUE\",\"deleted\":true}"));
    }

    @Test void semDeletedSegueOStatus() throws Exception {
        assertEquals("PENDENTE", situacao("{\"status\":\"PENDING\",\"deleted\":false}"));
        assertEquals("PENDENTE", situacao("{\"status\":\"PENDING\"}"));
        assertEquals("PAGA", situacao("{\"status\":\"RECEIVED\"}"));
        assertEquals("CANCELADA", situacao("{\"status\":\"REFUNDED\"}"));
    }

    @Test void pagaNaoViraCanceladaMesmoComDeleted() throws Exception {
        assertEquals("PAGA", situacao("{\"status\":\"CONFIRMED\",\"deleted\":true}"));
    }
}
