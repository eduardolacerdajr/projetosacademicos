package com.projetosacademicos.alunos;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VinculoProcessadoRepository extends JpaRepository<VinculoProcessado, Long> {
    boolean existsByProjetoIdAndAlunoId(Long projetoId, Long alunoId);
}
