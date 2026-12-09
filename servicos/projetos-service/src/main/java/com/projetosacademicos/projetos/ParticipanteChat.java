package com.projetosacademicos.projetos;

import java.security.Principal;

public class ParticipanteChat implements Principal {
    private final MensagemChat.TipoAutor tipo;
    private final Long id;
    private final String nome;

    public ParticipanteChat(MensagemChat.TipoAutor tipo, Long id, String nome) {
        this.tipo = tipo;
        this.id = id;
        this.nome = nome;
    }

    public MensagemChat.TipoAutor getTipo() { return tipo; }
    public Long getId() { return id; }
    public String getNome() { return nome; }

    // Nome unico da sessao (ex.: ALUNO-20). Sem caracteres especiais, para servir em destinos /user.
    @Override
    public String getName() { return tipo.name() + "-" + id; }
}
