package com.projetosacademicos.projetos;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    public static final String ENDPOINT = "/ws-chat";
    public static final String PREFIXO_TOPICOS = "/topic";
    public static final String PREFIXO_APLICACAO = "/app";

    private final ChatChannelInterceptor chatChannelInterceptor;

    public WebSocketConfig(ChatChannelInterceptor chatChannelInterceptor) {
        this.chatChannelInterceptor = chatChannelInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Broker em memoria: o servidor publica em /topic/** e os clientes assinam.
        registry.enableSimpleBroker(PREFIXO_TOPICOS);
        // Mensagens enviadas pelo cliente para /app/** chegam aos metodos @MessageMapping.
        registry.setApplicationDestinationPrefixes(PREFIXO_APLICACAO);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // WebSocket nativo (sem SockJS). Sem setAllowedOrigins, so a mesma origem
        // (a propria pagina servida pelo projetos-service) pode conectar.
        registry.addEndpoint(ENDPOINT);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // O Spring acrescenta o ImmutableMessageChannelInterceptor depois dos nossos,
        // por isso ainda e possivel definir o usuario da sessao no CONNECT.
        registration.interceptors(chatChannelInterceptor);
    }
}
