package com.projetosacademicos.projetos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Component
public class DiretorioParticipantes {
    private final RestTemplate restTemplate;
    private final String alunosUrl;
    private final String professoresUrl;

    public DiretorioParticipantes(RestTemplate restTemplate,
            @Value("${alunos.service.url}") String alunosUrl,
            @Value("${professores.service.url}") String professoresUrl) {
        this.restTemplate = restTemplate;
        this.alunosUrl = alunosUrl;
        this.professoresUrl = professoresUrl;
    }

    // Vazio quando o servico responde 404. Se o servico nao puder ser consultado,
    // a RestClientException sobe para quem chamou (nao confundir "nao existe" com "fora do ar").
    public Optional<ParticipanteChat> buscar(MensagemChat.TipoAutor tipo, Long id) {
        String recurso = tipo == MensagemChat.TipoAutor.ALUNO
            ? alunosUrl + "/api/v1/alunos"
            : professoresUrl + "/api/v1/professores";
        try {
            PessoaView pessoa = restTemplate.getForObject(recurso + "/{id}", PessoaView.class, id);
            if (pessoa == null) return Optional.empty();
            String nome = pessoa.getNome() == null || pessoa.getNome().isBlank()
                ? tipo.name() + " " + id
                : pessoa.getNome();
            return Optional.of(new ParticipanteChat(tipo, id, nome));
        } catch (HttpClientErrorException.NotFound naoExiste) {
            return Optional.empty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PessoaView {
        private Long id;
        private String nome;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getNome() { return nome; }
        public void setNome(String nome) { this.nome = nome; }
    }
}
