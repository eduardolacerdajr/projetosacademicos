package com.projetosacademicos.projetos;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensagemChatRepository extends JpaRepository<MensagemChat, Long> {
    // Da mais recente para a mais antiga; o Pageable define quantas mensagens voltam.
    List<MensagemChat> findByProjetoIdOrderByIdDesc(Long projetoId, Pageable pageable);
}
