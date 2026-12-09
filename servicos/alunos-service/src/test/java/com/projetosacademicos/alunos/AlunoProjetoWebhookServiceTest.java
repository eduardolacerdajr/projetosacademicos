package com.projetosacademicos.alunos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:alunos-webhook-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AlunoProjetoWebhookService.class)
class AlunoProjetoWebhookServiceTest {
    @Autowired private AlunoProjetoWebhookService service;
    @Autowired private AlunoRepository repository;

    private Aluno novoAluno() {
        Aluno aluno = new Aluno();
        aluno.setMatricula("202401");
        aluno.setNome("Maria Souza");
        return repository.save(aluno);
    }

    @Test
    void incrementaUmaVezMesmoQuandoOEventoChegaRepetido() {
        Aluno aluno = novoAluno();
        AlunoProjetoWebhook payload = new AlunoProjetoWebhook(10L, aluno.getId(), 15);

        assertThat(service.processar(payload)).isEqualTo(AlunoProjetoWebhookService.Resultado.PROCESSADO);
        assertThat(service.processar(payload)).isEqualTo(AlunoProjetoWebhookService.Resultado.DUPLICADO);

        assertThat(repository.findById(aluno.getId()).get().getCargaHoraria()).isEqualTo(15);
    }

    @Test
    void projetosDiferentesSomamHorasSeparadamente() {
        Aluno aluno = novoAluno();

        service.processar(new AlunoProjetoWebhook(10L, aluno.getId(), 10));
        service.processar(new AlunoProjetoWebhook(11L, aluno.getId(), null)); 

        assertThat(repository.findById(aluno.getId()).get().getCargaHoraria()).isEqualTo(30);
    }

    @Test
    void alunoInexistenteRetornaNaoEncontrado() {
        assertThatThrownBy(() -> service.processar(new AlunoProjetoWebhook(1L, 999L, null)))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("404");
    }
}
