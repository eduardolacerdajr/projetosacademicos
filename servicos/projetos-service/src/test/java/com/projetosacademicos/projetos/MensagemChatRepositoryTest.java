package com.projetosacademicos.projetos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;

@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:projetos-chat-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class MensagemChatRepositoryTest {
    @Autowired private MensagemChatRepository repository;

    private MensagemChat salvar(Long projetoId, String texto) {
        return repository.save(new MensagemChat(projetoId, MensagemChat.TipoAutor.ALUNO, 20L, "Maria Souza", texto));
    }

    @Test
    void salvaMensagemComAutorEDataDeEnvio() {
        MensagemChat salva = repository.save(
            new MensagemChat(5L, MensagemChat.TipoAutor.PROFESSOR, 10L, "Carlos Almeida", "Bom dia"));

        MensagemChat lida = repository.findById(salva.getId()).get();

        assertThat(lida.getProjetoId()).isEqualTo(5L);
        assertThat(lida.getAutorTipo()).isEqualTo(MensagemChat.TipoAutor.PROFESSOR);
        assertThat(lida.getAutorId()).isEqualTo(10L);
        assertThat(lida.getAutorNome()).isEqualTo("Carlos Almeida");
        assertThat(lida.getTexto()).isEqualTo("Bom dia");
        assertThat(lida.getEnviadaEm()).isNotNull();
    }

    @Test
    void historicoTrazSoOProjetoPedidoDaMaisRecenteParaAMaisAntiga() {
        salvar(1L, "primeira");
        salvar(2L, "de outro projeto");
        salvar(1L, "segunda");
        salvar(1L, "terceira");

        List<MensagemChat> historico = repository.findByProjetoIdOrderByIdDesc(1L, PageRequest.of(0, 10));

        assertThat(historico).extracting(MensagemChat::getTexto)
            .containsExactly("terceira", "segunda", "primeira");
    }

    @Test
    void limiteDevolveApenasAsMensagensMaisRecentes() {
        for (int i = 1; i <= 5; i++) {
            salvar(1L, "mensagem " + i);
        }

        List<MensagemChat> historico = repository.findByProjetoIdOrderByIdDesc(1L, PageRequest.of(0, 2));

        assertThat(historico).extracting(MensagemChat::getTexto)
            .containsExactly("mensagem 5", "mensagem 4");
    }
}
