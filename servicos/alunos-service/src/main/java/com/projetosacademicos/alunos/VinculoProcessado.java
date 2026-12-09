package com.projetosacademicos.alunos;

import java.time.LocalDateTime;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

@Entity
@Table(name = "vinculo_processado",
       uniqueConstraints = @UniqueConstraint(columnNames = {"projeto_id", "aluno_id"}))
public class VinculoProcessado {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "projeto_id", nullable = false) private Long projetoId;
    @Column(name = "aluno_id", nullable = false) private Long alunoId;
    @Column(nullable = false) private Integer horas;
    @Column(nullable = false) private LocalDateTime processadoEm = LocalDateTime.now();

    public VinculoProcessado() { }
    public VinculoProcessado(Long projetoId, Long alunoId, Integer horas) {
        this.projetoId = projetoId;
        this.alunoId = alunoId;
        this.horas = horas;
    }
    public Long getId() { return id; }
    public Long getProjetoId() { return projetoId; }
    public Long getAlunoId() { return alunoId; }
    public Integer getHoras() { return horas; }
    public LocalDateTime getProcessadoEm() { return processadoEm; }
}
