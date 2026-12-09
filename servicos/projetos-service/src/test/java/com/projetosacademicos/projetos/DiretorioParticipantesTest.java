package com.projetosacademicos.projetos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

class DiretorioParticipantesTest {
    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer servidor = MockRestServiceServer.createServer(restTemplate);
    private final DiretorioParticipantes diretorio =
        new DiretorioParticipantes(restTemplate, "http://alunos", "http://professores");

    @Test
    void alunoExistenteVoltaComONomeInformadoPeloServico() {
        servidor.expect(requestTo("http://alunos/api/v1/alunos/20"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(
                "{\"id\":20,\"nome\":\"Maria Souza\",\"cpf\":\"111\",\"cargaHoraria\":0}", MediaType.APPLICATION_JSON));

        Optional<ParticipanteChat> participante = diretorio.buscar(MensagemChat.TipoAutor.ALUNO, 20L);

        assertThat(participante).isPresent();
        assertThat(participante.get().getTipo()).isEqualTo(MensagemChat.TipoAutor.ALUNO);
        assertThat(participante.get().getId()).isEqualTo(20L);
        assertThat(participante.get().getNome()).isEqualTo("Maria Souza");
        servidor.verify();
    }

    @Test
    void professorEConsultadoNoServicoDeProfessores() {
        servidor.expect(requestTo("http://professores/api/v1/professores/10"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("{\"id\":10,\"nome\":\"Carlos Almeida\"}", MediaType.APPLICATION_JSON));

        Optional<ParticipanteChat> participante = diretorio.buscar(MensagemChat.TipoAutor.PROFESSOR, 10L);

        assertThat(participante.get().getNome()).isEqualTo("Carlos Almeida");
        servidor.verify();
    }

    @Test
    void servicoRespondendo404VoltaVazio() {
        servidor.expect(requestTo("http://alunos/api/v1/alunos/77"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(diretorio.buscar(MensagemChat.TipoAutor.ALUNO, 77L)).isEmpty();
        servidor.verify();
    }

    @Test
    void servicoComErroNaoEConfundidoComParticipanteInexistente() {
        servidor.expect(requestTo("http://alunos/api/v1/alunos/20")).andRespond(withServerError());

        assertThatThrownBy(() -> diretorio.buscar(MensagemChat.TipoAutor.ALUNO, 20L))
            .isInstanceOf(RestClientException.class);
    }

    @Test
    void semNomeNoServicoUsaUmNomePadrao() {
        servidor.expect(requestTo("http://alunos/api/v1/alunos/20"))
            .andRespond(withSuccess("{\"id\":20}", MediaType.APPLICATION_JSON));

        assertThat(diretorio.buscar(MensagemChat.TipoAutor.ALUNO, 20L).get().getNome()).isEqualTo("ALUNO 20");
    }
}
