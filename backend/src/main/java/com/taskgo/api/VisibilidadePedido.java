package com.taskgo.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Quem pode ver um pedido aberto e, por consequência, a foto do cliente dele.
 * Uma regra só, usada na foto de perfil do cliente, no detalhe da oportunidade, nas fotos do pedido e no aceite.
 *
 * Fronteira de segurança: verificação de identidade, categoria, convite do Chamar agora e lista de recusados.
 * Área de atendimento e "online" ficam de fora de propósito: o próprio profissional controla os dois
 * (e a área libera tudo quando não há ponto), então servem só para ordenar a lista do /disponiveis.
 */
@Component
public class VisibilidadePedido {
    private final PedidoContratadoRepository pedidos;
    private final UsuarioRepository usuarios;
    private ServicosProfissional servicosPro;
    private ExigenciaVerificacao exigencia;

    public VisibilidadePedido(PedidoContratadoRepository pedidos, UsuarioRepository usuarios) {
        this.pedidos = pedidos; this.usuarios = usuarios;
    }
    @Autowired(required = false) void setServicosPro(ServicosProfissional s) { this.servicosPro = s; }
    @Autowired(required = false) void setExigencia(ExigenciaVerificacao e) { this.exigencia = e; }

    /** O profissional atende a categoria do serviço. */
    boolean faz(Usuario u, String servico) {
        if (u == null || servico == null) return false;
        return servicosPro != null ? servicosPro.faz(u, servico) : servico.equalsIgnoreCase(String.valueOf(u.getService()));
    }

    /** Pedido aberto (aguardando, sem profissional) que esta conta pode ver. */
    boolean abertoVisivelPara(Usuario u, Pedido p) {
        if (u == null || p == null || !"aguardando".equalsIgnoreCase(p.getStatus()) || p.getProEmail() != null) return false;
        /* Ajuda rápida: só quem foi chamado (convidado já exclui os recusados). */
        if (AjudaRapida.eh(p)) return ChamarAgoraService.convidado(p, u.getId());
        if (!"profissional".equalsIgnoreCase(u.getTipo())) return false;
        if (exigencia != null && !exigencia.liberado(u)) return false;
        if (!faz(u, p.getService())) return false;
        if (ChamarAgoraService.ids(p, "recusados").contains(u.getId())) return false;
        return !ChamarAgoraService.modoAgora(p) || ChamarAgoraService.convidado(p, u.getId());
    }

    /* Encerrado o pedido, acaba o motivo de reconhecer o cliente: sem isso, um atendimento dava acesso à foto para sempre. */
    static final java.util.List<String> ENCERRADOS = java.util.List.of("concluido", "cancelado");

    /**
     * Foto de perfil de um cliente, para quem não é ele nem da equipe: só com pedido dele ativo atribuído a quem pede
     * (concluído e cancelado não contam; a tela cai nas iniciais) ou com pedido aberto dele visível para quem pede.
     */
    boolean fotoDoClienteVisivel(TaskgoPrincipal eu, Usuario cliente) {
        if (eu == null || cliente == null || cliente.getEmail() == null) return false;
        if (pedidos.existsByClientEmailIgnoreCaseAndProEmailIgnoreCaseAndStatusNotIn(cliente.getEmail(), eu.email(), ENCERRADOS)) return true;
        Usuario quem = usuarios.findById(eu.id()).orElse(null);
        if (quem == null) return false;
        return pedidos.findByClientEmailIgnoreCaseAndStatusIgnoreCaseAndProEmailIsNull(cliente.getEmail(), "aguardando").stream()
                .anyMatch(p -> abertoVisivelPara(quem, p));
    }
}
