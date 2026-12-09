package com.projetosacademicos.projetos;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class MensagemChatEntrada {
    @NotBlank(message = "texto e obrigatorio")
    @Size(max = MensagemChat.TAMANHO_MAXIMO_TEXTO, message = "texto excede o tamanho maximo")
    private String texto;

    public MensagemChatEntrada() { }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
}
