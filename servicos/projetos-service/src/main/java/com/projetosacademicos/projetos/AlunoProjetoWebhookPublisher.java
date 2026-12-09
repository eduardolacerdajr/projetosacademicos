package com.projetosacademicos.projetos;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class AlunoProjetoWebhookPublisher {
    private static final Logger log = LoggerFactory.getLogger(AlunoProjetoWebhookPublisher.class);
    private static final int MAX_TENTATIVAS = 3;

    private final RestTemplate restTemplate;
    private final String url;
    private final String segredo;

    public AlunoProjetoWebhookPublisher(RestTemplate restTemplate,
            @Value("${alunos.service.url}") String alunosUrl,
            @Value("${webhooks.secret}") String segredo) {
        this.restTemplate = restTemplate;
        this.url = alunosUrl + "/webhooks/aluno-projeto";
        this.segredo = segredo;
    }

    public void publicarNovosVinculos(Projeto projeto, Collection<Long> alunosAnteriores) {
        if (projeto == null || projeto.getId() == null) return;
        Set<Long> novos = new LinkedHashSet<>(projeto.getAlunosIds());
        novos.remove(null);
        novos.removeAll(alunosAnteriores);
        for (Long alunoId : novos) {
            enviar(projeto.getId(), alunoId);
        }
    }

    boolean enviar(Long projetoId, Long alunoId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("projetoId", projetoId);
        payload.put("alunoId", alunoId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Webhook-Secret", segredo);
        HttpEntity<Map<String, Object>> requisicao = new HttpEntity<>(payload, headers);

        for (int tentativa = 1; tentativa <= MAX_TENTATIVAS; tentativa++) {
            try {
                restTemplate.postForEntity(url, requisicao, Void.class);
                return true;
            } catch (HttpClientErrorException rejeitado) {
                log.error("Webhook aluno-projeto rejeitado (projeto={}, aluno={}): {}",
                    projetoId, alunoId, rejeitado.getStatusCode());
                return false;
            } catch (RestClientException indisponivel) {
                log.warn("Webhook aluno-projeto falhou (projeto={}, aluno={}, tentativa {}/{}): {}",
                    projetoId, alunoId, tentativa, MAX_TENTATIVAS, indisponivel.getMessage());
                if (tentativa < MAX_TENTATIVAS && !aguardar(200L * tentativa)) return false;
            }
        }
        log.error("Webhook aluno-projeto nao entregue (projeto={}, aluno={})", projetoId, alunoId);
        return false;
    }

    private boolean aguardar(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException interrompido) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
