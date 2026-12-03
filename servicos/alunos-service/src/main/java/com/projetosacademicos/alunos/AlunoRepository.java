package com.projetosacademicos.alunos;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlunoRepository extends JpaRepository<Aluno, Long> {
    List<Aluno> findByMatricula(String matricula);
    @Modifying(clearAutomatically = true)
    @Query("update Aluno a set a.cargaHoraria = coalesce(a.cargaHoraria, 0) + :horas where a.id = :id")
    int incrementarCargaHoraria(@Param("id") Long id, @Param("horas") int horas);
}
