package com.projetosacademicos.projetos;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class ChatChannelInterceptor implements ChannelInterceptor {
    public static final String HEADER_TIPO = "participante-tipo";
    public static final String HEADER_ID = "participante-id";

    // Lista fechada de destinos. Curingas (/topic/**, /topic/projetos/*/chat) nao casam com \d,
    // e um SEND direto em /topic/... (que o broker retransmitiria) tambem nao e aceito.
    private static final Pattern DESTINO_ASSINATURA = Pattern.compile("^/topic/projetos/(\\d{1,18})/chat$");
    private static final Pattern DESTINO_ENVIO = Pattern.compile("^/app/projetos/(\\d{1,18})/chat$");

    private static final Logger log = LoggerFactory.getLogger(ChatChannelInterceptor.class);

    private final DiretorioParticipantes diretorio;
    private final ProjetoRepository projetos;

    public ChatChannelInterceptor(DiretorioParticipantes diretorio, ProjetoRepository projetos) {
        this.diretorio = diretorio;
        this.projetos = projetos;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor leitura = StompHeaderAccessor.wrap(message);
        StompCommand comando = leitura.getCommand();
        if (StompCommand.CONNECT.equals(comando) || StompCommand.STOMP.equals(comando)) {
            ParticipanteChat participante = identificar(message, leitura);
            StompHeaderAccessor mutavel = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (mutavel == null) {
                throw new IllegalStateException("Mensagem CONNECT imutavel: nao e possivel definir o participante");
            }
            mutavel.setUser(participante);
        } else if (StompCommand.SUBSCRIBE.equals(comando)) {
            autorizar(message, leitura, DESTINO_ASSINATURA);
        } else if (StompCommand.SEND.equals(comando)) {
            autorizar(message, leitura, DESTINO_ENVIO);
        }
        return message;
    }

    private ParticipanteChat identificar(Message<?> message, StompHeaderAccessor leitura) {
        String tipoInformado = leitura.getFirstNativeHeader(HEADER_TIPO);
        String idInformado = leitura.getFirstNativeHeader(HEADER_ID);
        if (tipoInformado == null || idInformado == null) {
            throw recusar(message, "Informe " + HEADER_TIPO + " e " + HEADER_ID + " no CONNECT");
        }
        MensagemChat.TipoAutor tipo;
        Long id;
        try {
            tipo = MensagemChat.TipoAutor.valueOf(tipoInformado.trim().toUpperCase(Locale.ROOT));
            id = Long.valueOf(idInformado.trim());
        } catch (IllegalArgumentException invalido) {
            throw recusar(message, HEADER_TIPO + " ou " + HEADER_ID + " invalido");
        }
        try {
            return diretorio.buscar(tipo, id).orElseThrow(() -> recusar(message, "Participante nao encontrado"));
        } catch (RestClientException indisponivel) {
            log.warn("Chat: falha ao consultar {} {}: {}", tipo, id, indisponivel.getMessage());
            throw recusar(message, "Nao foi possivel validar o participante agora");
        }
    }

    private void autorizar(Message<?> message, StompHeaderAccessor leitura, Pattern padrao) {
        String destino = leitura.getDestination() == null ? "" : leitura.getDestination();
        Matcher casou = padrao.matcher(destino);
        if (!casou.matches()) {
            throw recusar(message, "Destino nao permitido");
        }
        if (!(leitura.getUser() instanceof ParticipanteChat)) {
            throw recusar(message, "Conexao sem participante identificado");
        }
        ParticipanteChat participante = (ParticipanteChat) leitura.getUser();
        Projeto projeto = projetos.findById(Long.valueOf(casou.group(1)))
            .orElseThrow(() -> recusar(message, "Projeto nao encontrado"));
        if (!participa(projeto, participante)) {
            throw recusar(message, "Participante nao pertence ao projeto");
        }
    }

    private boolean participa(Projeto projeto, ParticipanteChat participante) {
        if (participante.getTipo() == MensagemChat.TipoAutor.PROFESSOR) {
            return participante.getId().equals(projeto.getProfessorResponsavelId());
        }
        return projeto.getAlunosIds().contains(participante.getId());
    }

    private MessageDeliveryException recusar(Message<?> message, String motivo) {
        log.warn("Chat recusado: {}", motivo);
        return new MessageDeliveryException(message, motivo);
    }
}
