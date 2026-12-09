package com.projetosacademicos.projetos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;


@RestController
@RequestMapping("/api/v1/projetos/{projetoId:\\d+}")
public class ChatRestController {
    static final int LIMITE_PADRAO = 50;
    static final int LIMITE_MAXIMO = 200;

    private static final Logger log = LoggerFactory.getLogger(ChatRestController.class);

    private final ProjetoRepository projetos;
    private final MensagemChatRepository mensagens;
    private final DiretorioParticipantes diretorio;

    public ChatRestController(ProjetoRepository projetos, MensagemChatRepository mensagens,
            DiretorioParticipantes diretorio) {
        this.projetos = projetos;
        this.mensagens = mensagens;
        this.diretorio = diretorio;
    }

    @GetMapping("/mensagens")
    public List<MensagemChatSaida> historico(@PathVariable Long projetoId,
            @RequestHeader(value = ChatChannelInterceptor.HEADER_TIPO, required = false) String tipoInformado,
            @RequestHeader(value = ChatChannelInterceptor.HEADER_ID, required = false) String idInformado,
            @RequestParam(defaultValue = "" + LIMITE_PADRAO) int limite) {
        MensagemChat.TipoAutor tipo = lerTipo(tipoInformado);
        Long id = lerId(idInformado);
        Projeto projeto = buscarProjeto(projetoId);
        if (!projeto.participa(tipo, id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Participante nao pertence ao projeto");
        }
        int quantidade = Math.max(1, Math.min(limite, LIMITE_MAXIMO));
        List<MensagemChat> recentes = new ArrayList<>(
            mensagens.findByProjetoIdOrderByIdDesc(projetoId, PageRequest.of(0, quantidade)));
        Collections.reverse(recentes);
        List<MensagemChatSaida> saida = new ArrayList<>(recentes.size());
        for (MensagemChat mensagem : recentes) saida.add(MensagemChatSaida.de(mensagem));
        return saida;
    }


    @GetMapping("/participantes")
    public List<ParticipanteResposta> participantes(@PathVariable Long projetoId) {
        Projeto projeto = buscarProjeto(projetoId);
        List<ParticipanteResposta> lista = new ArrayList<>();
        if (projeto.getProfessorResponsavelId() != null) {
            adicionar(lista, MensagemChat.TipoAutor.PROFESSOR, projeto.getProfessorResponsavelId());
        }
        Set<Long> alunos = new LinkedHashSet<>(projeto.getAlunosIds());
        alunos.remove(null);
        for (Long alunoId : alunos) {
            adicionar(lista, MensagemChat.TipoAutor.ALUNO, alunoId);
        }
        return lista;
    }

    private void adicionar(List<ParticipanteResposta> lista, MensagemChat.TipoAutor tipo, Long id) {
        Optional<ParticipanteChat> encontrado;
        try {
            encontrado = diretorio.buscar(tipo, id);
        } catch (RestClientException indisponivel) {
            log.warn("Chat: falha ao consultar {} {}: {}", tipo, id, indisponivel.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Nao foi possivel consultar os participantes agora");
        }
        encontrado.ifPresent(p -> lista.add(new ParticipanteResposta(p)));
    }

    private Projeto buscarProjeto(Long projetoId) {
        return projetos.findById(projetoId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projeto nao encontrado"));
    }

    private static MensagemChat.TipoAutor lerTipo(String valor) {
        if (valor == null) throw requisicaoInvalida("Informe o cabecalho " + ChatChannelInterceptor.HEADER_TIPO);
        try {
            return MensagemChat.TipoAutor.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalido) {
            throw requisicaoInvalida(ChatChannelInterceptor.HEADER_TIPO + " invalido");
        }
    }

    private static Long lerId(String valor) {
        if (valor == null) throw requisicaoInvalida("Informe o cabecalho " + ChatChannelInterceptor.HEADER_ID);
        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException invalido) {
            throw requisicaoInvalida(ChatChannelInterceptor.HEADER_ID + " invalido");
        }
    }

    private static ResponseStatusException requisicaoInvalida(String motivo) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, motivo);
    }

    public static class ParticipanteResposta {
        private final MensagemChat.TipoAutor tipo;
        private final Long id;
        private final String nome;

        ParticipanteResposta(ParticipanteChat participante) {
            this.tipo = participante.getTipo();
            this.id = participante.getId();
            this.nome = participante.getNome();
        }

        public MensagemChat.TipoAutor getTipo() { return tipo; }
        public Long getId() { return id; }
        public String getNome() { return nome; }
    }
}