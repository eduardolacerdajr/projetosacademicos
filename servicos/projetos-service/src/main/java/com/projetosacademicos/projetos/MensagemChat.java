package com.projetosacademicos.projetos;

import java.time.LocalDateTime;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

@Entity
public class MensagemChat {
    public enum TipoAutor { ALUNO, PROFESSOR }

    public static final int TAMANHO_MAXIMO_TEXTO = 2000;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false) private Long projetoId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TipoAutor autorTipo;
    @Column(nullable = false) private Long autorId;
    // Copia do nome no momento do envio: o historico nao depende dos outros servicos.
    @Column(nullable = false) private String autorNome;
    @Column(nullable = false, length = TAMANHO_MAXIMO_TEXTO) private String texto;
    @Column(nullable = false) private LocalDateTime enviadaEm = LocalDateTime.now();

    public MensagemChat() { }
    public MensagemChat(Long projetoId, TipoAutor autorTipo, Long autorId, String autorNome, String texto) {
        this.projetoId = projetoId;
        this.autorTipo = autorTipo;
        this.autorId = autorId;
        this.autorNome = autorNome;
        this.texto = texto;
    }
    public Long getId() { return id; }
    public Long getProjetoId() { return projetoId; }
    public TipoAutor getAutorTipo() { return autorTipo; }
    public Long getAutorId() { return autorId; }
    public String getAutorNome() { return autorNome; }
    public String getTexto() { return texto; }
    public LocalDateTime getEnviadaEm() { return enviadaEm; }
}
