package com.projetosacademicos.projetos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.client.ResourceAccessException;

class ChatChannelInterceptorTest {
    private static final MensagemChat.TipoAutor ALUNO = MensagemChat.TipoAutor.ALUNO;
    private static final MensagemChat.TipoAutor PROFESSOR = MensagemChat.TipoAutor.PROFESSOR;
    private static final ParticipanteChat MARIA = new ParticipanteChat(ALUNO, 20L, "Maria Souza");
    private static final ParticipanteChat CARLOS = new ParticipanteChat(PROFESSOR, 10L, "Carlos Almeida");

    private final DiretorioParticipantes diretorio = mock(DiretorioParticipantes.class);
    private final ProjetoRepository projetos = mock(ProjetoRepository.class);
    private final MessageChannel canal = mock(MessageChannel.class);
    private final ChatChannelInterceptor interceptor = new ChatChannelInterceptor(diretorio, projetos);

    @BeforeEach
    void preparar() {
        // Projeto 5: professor responsavel 10, alunos 20 e 21.
        Projeto projeto = new Projeto();
        projeto.setId(5L);
        projeto.setProfessorResponsavelId(10L);
        projeto.setAlunosIds(Arrays.asList(20L, 21L));
        when(projetos.findById(5L)).thenReturn(Optional.of(projeto));
        when(projetos.findById(99L)).thenReturn(Optional.empty());
    }

    // ---------- CONNECT ----------

    @Test
    void conexaoDeAlunoExistenteDefineOParticipanteDaSessao() {
        when(diretorio.buscar(ALUNO, 20L)).thenReturn(Optional.of(MARIA));
        StompHeaderAccessor accessor = conexao("ALUNO", "20");

        interceptor.preSend(mensagem(accessor), canal);

        ParticipanteChat participante = (ParticipanteChat) accessor.getUser();
        assertThat(participante.getTipo()).isEqualTo(ALUNO);
        assertThat(participante.getId()).isEqualTo(20L);
        assertThat(participante.getNome()).isEqualTo("Maria Souza");
        assertThat(participante.getName()).isEqualTo("ALUNO-20");
    }

    @Test
    void conexaoDeProfessorAceitaTipoEmMinusculas() {
        when(diretorio.buscar(PROFESSOR, 10L)).thenReturn(Optional.of(CARLOS));
        StompHeaderAccessor accessor = conexao("professor", "10");

        interceptor.preSend(mensagem(accessor), canal);

        assertThat(((ParticipanteChat) accessor.getUser()).getTipo()).isEqualTo(PROFESSOR);
    }

    @Test
    void conexaoSemInformarParticipanteERecusada() {
        recusada(mensagem(conexao(null, null)), "participante-tipo");
        recusada(mensagem(conexao("ALUNO", null)), "participante-id");
    }

    @Test
    void conexaoComTipoOuIdInvalidoERecusada() {
        recusada(mensagem(conexao("ADMIN", "20")), "invalido");
        recusada(mensagem(conexao("ALUNO", "abc")), "invalido");
        verifyNoInteractions(diretorio);
    }

    @Test
    void conexaoDeParticipanteInexistenteERecusada() {
        when(diretorio.buscar(ALUNO, 77L)).thenReturn(Optional.empty());

        recusada(mensagem(conexao("ALUNO", "77")), "Participante nao encontrado");
    }

    @Test
    void conexaoQuandoOServicoDeOrigemEstaForaDoArERecusadaComMotivoProprio() {
        when(diretorio.buscar(ALUNO, 20L)).thenThrow(new ResourceAccessException("fora do ar"));

        recusada(mensagem(conexao("ALUNO", "20")), "Nao foi possivel validar");
    }

    // ---------- SUBSCRIBE / SEND ----------

    @Test
    void alunoDoProjetoPodeAssinarEEnviar() {
        Message<?> assinatura = mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/5/chat", MARIA);
        Message<?> envio = mensagem(StompCommand.SEND, "/app/projetos/5/chat", MARIA);

        assertThat(interceptor.preSend(assinatura, canal)).isSameAs(assinatura);
        assertThat(interceptor.preSend(envio, canal)).isSameAs(envio);
    }

    @Test
    void professorResponsavelPodeAssinarEEnviar() {
        Message<?> assinatura = mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/5/chat", CARLOS);
        Message<?> envio = mensagem(StompCommand.SEND, "/app/projetos/5/chat", CARLOS);

        assertThat(interceptor.preSend(assinatura, canal)).isSameAs(assinatura);
        assertThat(interceptor.preSend(envio, canal)).isSameAs(envio);
    }

    @Test
    void quemNaoParticipaDoProjetoNaoPodeAssinarNemEnviar() {
        ParticipanteChat alunoDeFora = new ParticipanteChat(ALUNO, 30L, "Joao Pereira");
        ParticipanteChat outroProfessor = new ParticipanteChat(PROFESSOR, 11L, "Outro Professor");
        // ALUNO com o mesmo id do professor responsavel: a checagem leva em conta o tipo.
        ParticipanteChat alunoComIdDoProfessor = new ParticipanteChat(ALUNO, 10L, "Aluno Dez");

        for (ParticipanteChat intruso : Arrays.asList(alunoDeFora, outroProfessor, alunoComIdDoProfessor)) {
            recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/5/chat", intruso), "nao pertence");
            recusada(mensagem(StompCommand.SEND, "/app/projetos/5/chat", intruso), "nao pertence");
        }
    }

    @Test
    void projetoInexistenteERecusado() {
        recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/99/chat", MARIA), "Projeto nao encontrado");
        recusada(mensagem(StompCommand.SEND, "/app/projetos/99/chat", MARIA), "Projeto nao encontrado");
    }

    @Test
    void destinosForaDaListaFechadaSaoRecusados() {
        recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/**", MARIA), "Destino nao permitido");
        recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/*/chat", MARIA), "Destino nao permitido");
        recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/5/chat/extra", MARIA), "Destino nao permitido");
        recusada(mensagem(StompCommand.SUBSCRIBE, "/app/projetos/5/chat", MARIA), "Destino nao permitido");
        recusada(mensagem(StompCommand.SUBSCRIBE, null, MARIA), "Destino nao permitido");
        // SEND direto em /topic: o broker retransmitiria sem passar pelo ChatController.
        recusada(mensagem(StompCommand.SEND, "/topic/projetos/5/chat", MARIA), "Destino nao permitido");
        recusada(mensagem(StompCommand.SEND, "/app/projetos/5/outra-coisa", MARIA), "Destino nao permitido");
    }

    @Test
    void assinaturaSemParticipanteIdentificadoERecusada() {
        recusada(mensagem(StompCommand.SUBSCRIBE, "/topic/projetos/5/chat", null), "sem participante identificado");
        recusada(mensagem(StompCommand.SEND, "/app/projetos/5/chat", null), "sem participante identificado");
    }

    @Test
    void outrosComandosPassamSemConsultarNada() {
        Message<?> desconexao = mensagem(StompHeaderAccessor.create(StompCommand.DISCONNECT));

        assertThat(interceptor.preSend(desconexao, canal)).isSameAs(desconexao);
        verifyNoInteractions(diretorio, projetos);
    }

    // ---------- apoio ----------

    private void recusada(Message<?> mensagem, String trechoDoMotivo) {
        assertThatThrownBy(() -> interceptor.preSend(mensagem, canal))
            .isInstanceOf(MessageDeliveryException.class)
            .hasMessageContaining(trechoDoMotivo);
    }

    private StompHeaderAccessor conexao(String tipo, String id) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (tipo != null) accessor.addNativeHeader(ChatChannelInterceptor.HEADER_TIPO, tipo);
        if (id != null) accessor.addNativeHeader(ChatChannelInterceptor.HEADER_ID, id);
        accessor.setLeaveMutable(true);
        return accessor;
    }

    private Message<byte[]> mensagem(StompHeaderAccessor accessor) {
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<byte[]> mensagem(StompCommand comando, String destino, ParticipanteChat usuario) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(comando);
        if (destino != null) accessor.setDestination(destino);
        if (usuario != null) accessor.setUser(usuario);
        return mensagem(accessor);
    }
}
