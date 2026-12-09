package com.projetosacademicos.alunos;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;

public class AlunoProjetoWebhook {
    @NotNull(message = "projetoId e obrigatorio")
    @Positive(message = "projetoId deve ser positivo")
    private Long projetoId;

    @NotNull(message = "alunoId e obrigatorio")
    @Positive(message = "alunoId deve ser positivo")
    private Long alunoId;

    @Positive(message = "horas deve ser positivo")
    private Integer horas;

    public AlunoProjetoWebhook() { }
    public AlunoProjetoWebhook(Long projetoId, Long alunoId, Integer horas) {
        this.projetoId = projetoId;
        this.alunoId = alunoId;
        this.horas = horas;
    }
    public Long getProjetoId() { return projetoId; }
    public void setProjetoId(Long projetoId) { this.projetoId = projetoId; }
    public Long getAlunoId() { return alunoId; }
    public void setAlunoId(Long alunoId) { this.alunoId = alunoId; }
    public Integer getHoras() { return horas; }
    public void setHoras(Integer horas) { this.horas = horas; }
}
