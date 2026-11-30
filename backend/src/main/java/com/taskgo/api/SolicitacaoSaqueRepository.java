package com.taskgo.api;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SolicitacaoSaqueRepository extends JpaRepository<SolicitacaoSaque,String> {
    Optional<SolicitacaoSaque> findByUsuarioIdAndChaveIdempotencia(Long usuarioId,String chaveIdempotencia);
    List<SolicitacaoSaque> findByUsuarioIdOrderByCriadaEmDesc(Long usuarioId);
    List<SolicitacaoSaque> findByStatus(String status);
    /* Envia o resgate uma vez só: o primeiro envio passa de SOLICITADO para ENVIANDO; outro envio do mesmo resgate,
       mesmo ao mesmo tempo, espera o primeiro terminar e encontra 0 linhas. */
    @Modifying(flushAutomatically = true)
    @Query("update SolicitacaoSaque s set s.status = 'ENVIANDO', s.envioEm = :agora where s.id = :id and s.status = 'SOLICITADO'")
    int reservarEnvio(@Param("id") String id, @Param("agora") long agora);
}
