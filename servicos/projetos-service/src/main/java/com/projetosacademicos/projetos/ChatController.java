package com.projetosacademicos.projetos;

import java.security.Principal;
import javax.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

@Controller
public class ChatController {
    private final MensagemChatRepository repository;

    public ChatController(MensagemChatRepository repository) {
        this.repository = repository;
    }

    // Cliente envia para /app/projetos/{id}/chat; todos que assinam o topico do projeto recebem.
    // O autor vem da sessao (definido no CONNECT), nunca do corpo da mensagem.
    // Quem nao participa do projeto ja foi barrado pelo ChatChannelInterceptor.
    @MessageMapping("/projetos/{projetoId}/chat")
    @SendTo("/topic/projetos/{projetoId}/chat")
    public MensagemChatSaida enviar(@DestinationVariable Long projetoId, Principal principal,
            @Valid @Payload MensagemChatEntrada entrada) {
        if (!(principal instanceof ParticipanteChat)) {
            throw new IllegalStateException("Sessao sem participante identificado");
        }
        ParticipanteChat autor = (ParticipanteChat) principal;
        MensagemChat salva = repository.save(
            new MensagemChat(projetoId, autor.getTipo(), autor.getId(), autor.getNome(), entrada.getTexto()));
        return MensagemChatSaida.de(salva);
    }
}
