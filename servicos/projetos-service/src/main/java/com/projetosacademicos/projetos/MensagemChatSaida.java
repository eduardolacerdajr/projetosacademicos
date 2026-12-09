package com.projetosacademicos.projetos;

import java.time.format.DateTimeFormatter;

public class MensagemChatSaida {
    private final Long id;
    private final Long projetoId;
    private final MensagemChat.TipoAutor autorTipo;
    private final Long autorId;
    private final String autorNome;
    private final String texto;
    // ISO-8601 em texto: formato fixo, independente da configuracao do Jackson.
    private final String enviadaEm;

    private MensagemChatSaida(MensagemChat mensagem) {
        this.id = mensagem.getId();
        this.projetoId = mensagem.getProjetoId();
        this.autorTipo = mensagem.getAutorTipo();
        this.autorId = mensagem.getAutorId();
        this.autorNome = mensagem.getAutorNome();
        this.texto = mensagem.getTexto();
        this.enviadaEm = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(mensagem.getEnviadaEm());
    }

    public static MensagemChatSaida de(MensagemChat mensagem) { return new MensagemChatSaida(mensagem); }

    public Long getId() { return id; }
    public Long getProjetoId() { return projetoId; }
    public MensagemChat.TipoAutor getAutorTipo() { return autorTipo; }
    public Long getAutorId() { return autorId; }
    public String getAutorNome() { return autorNome; }
    public String getTexto() { return texto; }
    public String getEnviadaEm() { return enviadaEm; }
}
