package com.projetosacademicos.projetos;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MensagemChatRepository extends JpaRepository<MensagemChat, Long> {

    List<MensagemChat> findByProjetoIdOrderByIdDesc(Long projetoId, Pageable pageable);

    @Modifying
    @Query("delete from MensagemChat m where m.projetoId = :projetoId")
    int apagarHistoricoDoProjeto(@Param("projetoId") Long projetoId);
}