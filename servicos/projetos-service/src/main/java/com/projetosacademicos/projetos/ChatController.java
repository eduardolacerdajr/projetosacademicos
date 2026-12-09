package com.projetosacademicos.projetos;

import javax.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

@Controller
public class ChatController {
    // PROVISORIO ate o passo 4 (identidade vinda da sessao): toda mensagem sai como "Anonimo".
    private static final MensagemChat.TipoAutor AUTOR_TIPO = MensagemChat.TipoAutor.ALUNO;
    private static final Long AUTOR_ID = 0L;
    private static final String AUTOR_NOME = "Anonimo";

    private final MensagemChatRepository repository;

    public ChatController(MensagemChatRepository repository) {
        this.repository = repository;
    }

    // Cliente envia para /app/projetos/{id}/chat; todos que assinam o topico do projeto recebem.
    @MessageMapping("/projetos/{projetoId}/chat")
    @SendTo("/topic/projetos/{projetoId}/chat")
    public MensagemChatSaida enviar(@DestinationVariable Long projetoId,
            @Valid @Payload MensagemChatEntrada entrada) {
        MensagemChat salva = repository.save(
            new MensagemChat(projetoId, AUTOR_TIPO, AUTOR_ID, AUTOR_NOME, entrada.getTexto()));
        return MensagemChatSaida.de(salva);
    }
}
