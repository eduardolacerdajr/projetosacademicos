package com.projetosacademicos.projetos;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:projetos-chat-ws-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ChatWebSocketTest {
    private static final MensagemChat.TipoAutor ALUNO = MensagemChat.TipoAutor.ALUNO;
    private static final MensagemChat.TipoAutor PROFESSOR = MensagemChat.TipoAutor.PROFESSOR;

    @LocalServerPort private int porta;
    @Autowired private MensagemChatRepository repository;
    @Autowired private ProjetoRepository projetoRepository;
    @Autowired private SimpMessagingTemplate broker;
    // Os servicos de alunos e professores nao sobem neste teste: o diretorio e simulado.
    @MockBean private DiretorioParticipantes diretorio;

    private WebSocketStompClient stompClient;
    private final List<StompSession> sessoes = new ArrayList<>();
    private Long projetoA;
    private Long projetoB;

    @BeforeEach
    void preparar() {
        repository.deleteAll();
        projetoRepository.deleteAll();
        // Os dois projetos: professor responsavel 10 e um unico aluno, o 20. O aluno 30 nao participa de nenhum.
        projetoA = salvarProjeto("Projeto A");
        projetoB = salvarProjeto("Projeto B");
        when(diretorio.buscar(ALUNO, 20L)).thenReturn(Optional.of(new ParticipanteChat(ALUNO, 20L, "Maria Souza")));
        when(diretorio.buscar(PROFESSOR, 10L)).thenReturn(Optional.of(new ParticipanteChat(PROFESSOR, 10L, "Carlos Almeida")));
        when(diretorio.buscar(ALUNO, 30L)).thenReturn(Optional.of(new ParticipanteChat(ALUNO, 30L, "Joao Pereira")));

        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @AfterEach
    void desconectar() {
        for (StompSession sessao : sessoes) {
            if (sessao.isConnected()) sessao.disconnect();
        }
        stompClient.stop();
    }

    @Test
    void mensagemChegaAosOutrosParticipantesComOAutorDaSessaoEFicaSalva() throws Exception {
        StompSession professor = conectar("PROFESSOR", 10L);
        StompSession aluna = conectar("ALUNO", 20L);
        BlockingQueue<Map<String, Object>> fila = assinar(professor, topico(projetoA));

        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "Ola, professor"));

        Map<String, Object> recebida = proximaMensagem(fila, 5000);
        assertThat(recebida).isNotNull();
        assertThat(recebida.get("texto")).isEqualTo("Ola, professor");
        assertThat(recebida.get("autorTipo")).isEqualTo("ALUNO");
        assertThat(((Number) recebida.get("autorId")).longValue()).isEqualTo(20L);
        assertThat(recebida.get("autorNome")).isEqualTo("Maria Souza");
        assertThat(((Number) recebida.get("projetoId")).longValue()).isEqualTo(projetoA.longValue());
        List<MensagemChat> salvas = repository.findByProjetoIdOrderByIdDesc(projetoA, PageRequest.of(0, 10));
        assertThat(salvas).hasSize(1);
        assertThat(salvas.get(0).getAutorTipo()).isEqualTo(ALUNO);
        assertThat(salvas.get(0).getAutorId()).isEqualTo(20L);
        assertThat(salvas.get(0).getAutorNome()).isEqualTo("Maria Souza");
    }

    @Test
    void mensagemDeUmProjetoNaoChegaAoTopicoDeOutroProjeto() throws Exception {
        StompSession aluna = conectar("ALUNO", 20L);
        BlockingQueue<Map<String, Object>> filaA = assinar(aluna, topico(projetoA));
        BlockingQueue<Map<String, Object>> filaB = assinar(aluna, topico(projetoB));

        aluna.send(destinoEnvio(projetoB), Collections.singletonMap("texto", "so para o projeto B"));

        assertThat(proximaMensagem(filaB, 5000)).isNotNull();   // prova que foi processada
        assertThat(proximaMensagem(filaA, 300)).isNull();
    }

    @Test
    void textoVazioOuGrandeDemaisNaoEPublicadoNemSalvo() throws Exception {
        StompSession aluna = conectar("ALUNO", 20L);
        BlockingQueue<Map<String, Object>> fila = assinar(aluna, topico(projetoA));
        String grandeDemais = new String(new char[MensagemChat.TAMANHO_MAXIMO_TEXTO + 1]).replace('\0', 'a');

        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "   "));
        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", grandeDemais));
        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "valida"));

        Map<String, Object> recebida = proximaMensagem(fila, 5000);
        assertThat(recebida).isNotNull();
        assertThat(recebida.get("texto")).isEqualTo("valida");
        assertThat(proximaMensagem(fila, 300)).isNull();
        assertThat(repository.findByProjetoIdOrderByIdDesc(projetoA, PageRequest.of(0, 10)))
            .extracting(MensagemChat::getTexto)
            .containsExactly("valida");
    }

    @Test
    void quemNaoParticipaDoProjetoNaoConsegueEnviarMensagem() throws Exception {
        StompSession professor = conectar("PROFESSOR", 10L);
        StompSession aluna = conectar("ALUNO", 20L);
        StompSession intruso = conectar("ALUNO", 30L);
        BlockingQueue<Map<String, Object>> fila = assinar(professor, topico(projetoA));

        intruso.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "nao deveria passar"));
        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "controle"));

        Map<String, Object> recebida = proximaMensagem(fila, 5000);
        assertThat(recebida).isNotNull();
        assertThat(recebida.get("texto")).isEqualTo("controle");
        assertThat(proximaMensagem(fila, 300)).isNull();
        assertThat(repository.findByProjetoIdOrderByIdDesc(projetoA, PageRequest.of(0, 10)))
            .extracting(MensagemChat::getTexto)
            .containsExactly("controle");
    }

    @Test
    void quemNaoParticipaDoProjetoNaoRecebeAsMensagens() throws Exception {
        StompSession professor = conectar("PROFESSOR", 10L);
        StompSession aluna = conectar("ALUNO", 20L);
        StompSession intruso = conectar("ALUNO", 30L);
        BlockingQueue<Map<String, Object>> filaIntruso = new LinkedBlockingQueue<>();
        intruso.subscribe(topico(projetoA), tratador(filaIntruso));   // deve ser recusada pelo servidor
        // assinar() leva ao menos uma ida e volta ao servidor, o que da tempo de a recusa acontecer.
        BlockingQueue<Map<String, Object>> filaProfessor = assinar(professor, topico(projetoA));

        aluna.send(destinoEnvio(projetoA), Collections.singletonMap("texto", "so para participantes"));

        assertThat(proximaMensagem(filaProfessor, 5000)).isNotNull();
        assertThat(proximaMensagem(filaIntruso, 300)).isNull();
    }

    // ---------- apoio ----------

    private Long salvarProjeto(String titulo) {
        Projeto projeto = new Projeto();
        projeto.setTitulo(titulo);
        projeto.setProfessorResponsavelId(10L);
        projeto.setAlunosIds(new ArrayList<>(Arrays.asList(20L)));
        return projetoRepository.save(projeto).getId();
    }

    private String topico(Long projetoId) { return "/topic/projetos/" + projetoId + "/chat"; }

    private String destinoEnvio(Long projetoId) { return "/app/projetos/" + projetoId + "/chat"; }

    private StompSession conectar(String tipo, long id) throws Exception {
        StompHeaders cabecalhos = new StompHeaders();
        cabecalhos.add(ChatChannelInterceptor.HEADER_TIPO, tipo);
        cabecalhos.add(ChatChannelInterceptor.HEADER_ID, String.valueOf(id));
        StompSession sessao = stompClient
            .connect("ws://localhost:" + porta + WebSocketConfig.ENDPOINT, new WebSocketHttpHeaders(),
                cabecalhos, new StompSessionHandlerAdapter() { })
            .get(5, SECONDS);
        sessoes.add(sessao);
        return sessao;
    }

    private StompFrameHandler tratador(BlockingQueue<Map<String, Object>> fila) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) { return Map.class; }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) { fila.add((Map<String, Object>) payload); }
        };
    }

    private BlockingQueue<Map<String, Object>> assinar(StompSession sessao, String destino) throws InterruptedException {
        BlockingQueue<Map<String, Object>> fila = new LinkedBlockingQueue<>();
        sessao.subscribe(destino, tratador(fila));
        // O SUBSCRIBE e assincrono: so segue quando o broker ja entrega mensagens deste topico.
        long limite = System.nanoTime() + SECONDS.toNanos(5);
        Map<String, Object> sonda = null;
        while (sonda == null && System.nanoTime() < limite) {
            broker.convertAndSend(destino, Collections.singletonMap("sonda", true));
            sonda = fila.poll(100, MILLISECONDS);
        }
        assertThat(sonda).as("assinatura de " + destino + " nao ficou ativa").isNotNull();
        return fila;
    }

    // Ignora as sondas de assinar(): so interessam as mensagens de chat (as que tem "texto").
    private Map<String, Object> proximaMensagem(BlockingQueue<Map<String, Object>> fila, long timeoutMs)
            throws InterruptedException {
        long limite = System.nanoTime() + MILLISECONDS.toNanos(timeoutMs);
        long restante;
        while ((restante = limite - System.nanoTime()) > 0) {
            Map<String, Object> mensagem = fila.poll(restante, NANOSECONDS);
            if (mensagem != null && mensagem.containsKey("texto")) return mensagem;
        }
        return null;
    }
}
