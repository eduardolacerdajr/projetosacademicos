package com.projetosacademicos.projetos;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class AlunoProjetoWebhookPublisherTest {
    private static final String URL = "http://alunos/webhooks/aluno-projeto";

    private Projeto projeto(Long... alunos) {
        Projeto projeto = new Projeto();
        projeto.setId(5L);
        projeto.setAlunosIds(Arrays.asList(alunos));
        return projeto;
    }

    @Test
    void enviaWebhookApenasParaAlunosRecemVinculados() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        AlunoProjetoWebhookPublisher publisher = new AlunoProjetoWebhookPublisher(restTemplate, "http://alunos", "segredo");

        server.expect(ExpectedCount.once(), requestTo(URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Webhook-Secret", "segredo"))
            .andExpect(jsonPath("$.projetoId").value(5))
            .andExpect(jsonPath("$.alunoId").value(22))
            .andRespond(withSuccess());

        publisher.publicarNovosVinculos(projeto(21L, 22L), Collections.singletonList(21L));

        server.verify();
    }

    @Test
    void repeteEmFalhaDeServidorEEntregaNaSegundaTentativa() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        AlunoProjetoWebhookPublisher publisher = new AlunoProjetoWebhookPublisher(restTemplate, "http://alunos", "segredo");

        server.expect(ExpectedCount.once(), requestTo(URL)).andRespond(withServerError());
        server.expect(ExpectedCount.once(), requestTo(URL)).andRespond(withSuccess());

        publisher.publicarNovosVinculos(projeto(22L), Collections.<Long>emptyList());

        server.verify();
    }

    @Test
    void naoRepeteQuandoORecebedorRejeitaComErroDeCliente() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        AlunoProjetoWebhookPublisher publisher = new AlunoProjetoWebhookPublisher(restTemplate, "http://alunos", "segredo");

        server.expect(ExpectedCount.once(), requestTo(URL)).andRespond(withBadRequest());

        publisher.publicarNovosVinculos(projeto(22L), Collections.<Long>emptyList());

        server.verify();
    }
}
