package com.projetosacademicos.projetos;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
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
    @LocalServerPort private int porta;
    @Autowired private MensagemChatRepository repository;
    @Autowired private SimpMessagingTemplate broker;

    private WebSocketStompClient stompClient;
    private StompSession sessao;

    @BeforeEach
    void conectar() throws Exception {
        repository.deleteAll();
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        sessao = stompClient
            .connect("ws://localhost:" + porta + WebSocketConfig.ENDPOINT, new StompSessionHandlerAdapter() { })
            .get(5, SECONDS);
    }

    @AfterEach
    void desconectar() {
        if (sessao != null && sessao.isConnected()) sessao.disconnect();
        if (stompClient != null) stompClient.stop();
    }

    @Test
    void mensagemEnviadaChegaAQuemAssinouOTopicoDoProjetoEFicaSalva() throws Exception {
        BlockingQueue<Map<String, Object>> fila = assinar("/topic/projetos/1/chat");

        sessao.send("/app/projetos/1/chat", Collections.singletonMap("texto", "Ola, pessoal"));

        Map<String, Object> recebida = proximaMensagem(fila, 5000);
        assertThat(recebida).isNotNull();
        assertThat(recebida.get("texto")).isEqualTo("Ola, pessoal");
        assertThat(((Number) recebida.get("projetoId")).longValue()).isEqualTo(1L);
        assertThat(recebida.get("id")).isNotNull();
        assertThat(recebida.get("enviadaEm")).isNotNull();
        assertThat(repository.findByProjetoIdOrderByIdDesc(1L, PageRequest.of(0, 10)))
            .extracting(MensagemChat::getTexto)
            .containsExactly("Ola, pessoal");
    }

    @Test
    void mensagemDeUmProjetoNaoChegaAoTopicoDeOutroProjeto() throws Exception {
        BlockingQueue<Map<String, Object>> filaProjeto1 = assinar("/topic/projetos/1/chat");
        BlockingQueue<Map<String, Object>> filaProjeto2 = assinar("/topic/projetos/2/chat");

        sessao.send("/app/projetos/2/chat", Collections.singletonMap("texto", "so para o projeto 2"));

        assertThat(proximaMensagem(filaProjeto2, 5000)).isNotNull();   // prova que foi processada
        assertThat(proximaMensagem(filaProjeto1, 300)).isNull();
    }

    @Test
    void textoVazioOuGrandeDemaisNaoEPublicadoNemSalvo() throws Exception {
        BlockingQueue<Map<String, Object>> fila = assinar("/topic/projetos/1/chat");
        String grandeDemais = new String(new char[MensagemChat.TAMANHO_MAXIMO_TEXTO + 1]).replace('\0', 'a');

        sessao.send("/app/projetos/1/chat", Collections.singletonMap("texto", "   "));
        sessao.send("/app/projetos/1/chat", Collections.singletonMap("texto", grandeDemais));
        sessao.send("/app/projetos/1/chat", Collections.singletonMap("texto", "valida"));

        Map<String, Object> recebida = proximaMensagem(fila, 5000);
        assertThat(recebida).isNotNull();
        assertThat(recebida.get("texto")).isEqualTo("valida");
        assertThat(proximaMensagem(fila, 300)).isNull();
        assertThat(repository.findByProjetoIdOrderByIdDesc(1L, PageRequest.of(0, 10)))
            .extracting(MensagemChat::getTexto)
            .containsExactly("valida");
    }

    private BlockingQueue<Map<String, Object>> assinar(String destino) throws InterruptedException {
        BlockingQueue<Map<String, Object>> fila = new LinkedBlockingQueue<>();
        sessao.subscribe(destino, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) { return Map.class; }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) { fila.add((Map<String, Object>) payload); }
        });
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
