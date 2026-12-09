package com.projetosacademicos.projetos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:projetos-chat-rest-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class ChatRestControllerTest {
    private static final MensagemChat.TipoAutor ALUNO = MensagemChat.TipoAutor.ALUNO;
    private static final MensagemChat.TipoAutor PROFESSOR = MensagemChat.TipoAutor.PROFESSOR;

    @Autowired private MockMvc mvc;
    @Autowired private MensagemChatRepository mensagens;
    @Autowired private ProjetoRepository projetos;
    @MockBean private DiretorioParticipantes diretorio;

    private Long projeto;
    private Long outroProjeto;

    @BeforeEach
    void preparar() {
        mensagens.deleteAll();
        projetos.deleteAll();
        // Professor 10; alunos 20 e 21 (o 21 foi removido do servico de alunos). O aluno 30 nao participa.
        projeto = salvarProjeto(10L, 20L, 21L);
        outroProjeto = salvarProjeto(10L, 30L);
        when(diretorio.buscar(PROFESSOR, 10L)).thenReturn(Optional.of(new ParticipanteChat(PROFESSOR, 10L, "Carlos Almeida")));
        when(diretorio.buscar(ALUNO, 20L)).thenReturn(Optional.of(new ParticipanteChat(ALUNO, 20L, "Maria Souza")));
        when(diretorio.buscar(ALUNO, 21L)).thenReturn(Optional.empty());
    }

    // ---------- historico ----------

    @Test
    void historicoVemEmOrdemDeExibicaoESoDoProjetoPedido() throws Exception {
        salvarMensagem(projeto, "primeira");
        salvarMensagem(outroProjeto, "de outro projeto");
        salvarMensagem(projeto, "segunda");

        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", projeto), "ALUNO", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[0].texto").value("primeira"))
            .andExpect(jsonPath("$[1].texto").value("segunda"))
            .andExpect(jsonPath("$[1].autorNome").value("Maria Souza"))
            .andExpect(jsonPath("$[1].enviadaEm").isString());
    }

    @Test
    void limiteTrazAsMaisRecentesEERespeitaOMaximo() throws Exception {
        for (int i = 1; i <= 5; i++) salvarMensagem(projeto, "mensagem " + i);

        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens?limite=2", projeto), "professor", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[0].texto").value("mensagem 4"))
            .andExpect(jsonPath("$[1].texto").value("mensagem 5"));
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens?limite=0", projeto), "ALUNO", "20"))
            .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void historicoExigeIdentificacaoValida() throws Exception {
        mvc.perform(get("/api/v1/projetos/{id}/mensagens", projeto)).andExpect(status().isBadRequest());
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", projeto), "ADMIN", "20"))
            .andExpect(status().isBadRequest());
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", projeto), "ALUNO", "abc"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void quemNaoParticipaNaoLeOHistorico() throws Exception {
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", projeto), "ALUNO", "30"))
            .andExpect(status().isForbidden());
        // ALUNO com o id do professor responsavel nao e o professor.
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", projeto), "ALUNO", "10"))
            .andExpect(status().isForbidden());
    }

    @Test
    void historicoDeProjetoInexistenteDa404() throws Exception {
        mvc.perform(comoParticipante(get("/api/v1/projetos/{id}/mensagens", 999999), "ALUNO", "20"))
            .andExpect(status().isNotFound());
    }

    // ---------- participantes ----------

    @Test
    void participantesTrazProfessorPrimeiroEOmiteQuemNaoExisteMais() throws Exception {
        mvc.perform(get("/api/v1/projetos/{id}/participantes", projeto))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[0].tipo").value("PROFESSOR"))
            .andExpect(jsonPath("$[0].id").value(10))
            .andExpect(jsonPath("$[0].nome").value("Carlos Almeida"))
            .andExpect(jsonPath("$[1].tipo").value("ALUNO"))
            .andExpect(jsonPath("$[1].nome").value("Maria Souza"));
    }

    @Test
    void participantesComServicoForaDoArDa503() throws Exception {
        when(diretorio.buscar(ALUNO, 20L)).thenThrow(new ResourceAccessException("fora do ar"));

        mvc.perform(get("/api/v1/projetos/{id}/participantes", projeto))
            .andExpect(status().isServiceUnavailable());
    }

    @Test
    void participantesDeProjetoInexistenteDa404() throws Exception {
        mvc.perform(get("/api/v1/projetos/{id}/participantes", 999999)).andExpect(status().isNotFound());
    }

    // ---------- remocao do projeto ----------

    @Test
    void removerProjetoApagaSoOHistoricoDele() throws Exception {
        salvarMensagem(projeto, "vai embora com o projeto");
        salvarMensagem(outroProjeto, "fica");

        mvc.perform(delete("/api/v1/projetos/{id}", projeto)).andExpect(status().isNoContent());

        assertThat(projetos.existsById(projeto)).isFalse();
        assertThat(mensagens.findByProjetoIdOrderByIdDesc(projeto, PageRequest.of(0, 10))).isEmpty();
        assertThat(mensagens.findByProjetoIdOrderByIdDesc(outroProjeto, PageRequest.of(0, 10)))
            .extracting(MensagemChat::getTexto).containsExactly("fica");
    }

    // ---------- apoio ----------

    private Long salvarProjeto(Long professorId, Long... alunos) {
        Projeto novo = new Projeto();
        novo.setTitulo("Projeto");
        novo.setProfessorResponsavelId(professorId);
        novo.setAlunosIds(new ArrayList<>(Arrays.asList(alunos)));
        return projetos.save(novo).getId();
    }

    private void salvarMensagem(Long projetoId, String texto) {
        mensagens.save(new MensagemChat(projetoId, ALUNO, 20L, "Maria Souza", texto));
    }

    private MockHttpServletRequestBuilder comoParticipante(MockHttpServletRequestBuilder requisicao,
            String tipo, String id) {
        return requisicao.header(ChatChannelInterceptor.HEADER_TIPO, tipo)
            .header(ChatChannelInterceptor.HEADER_ID, id);
    }
}