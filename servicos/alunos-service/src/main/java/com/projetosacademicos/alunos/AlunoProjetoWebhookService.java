package com.projetosacademicos.alunos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AlunoProjetoWebhookService {
    public enum Resultado { PROCESSADO, DUPLICADO }

    private final AlunoRepository alunoRepository;
    private final VinculoProcessadoRepository vinculoRepository;
    private final int horasPadrao;

    public AlunoProjetoWebhookService(AlunoRepository alunoRepository,
            VinculoProcessadoRepository vinculoRepository,
            @Value("${webhooks.horas-padrao:20}") int horasPadrao) {
        this.alunoRepository = alunoRepository;
        this.vinculoRepository = vinculoRepository;
        this.horasPadrao = horasPadrao;
    }

    @Transactional
    public Resultado processar(AlunoProjetoWebhook payload) {
        Long projetoId = payload.getProjetoId();
        Long alunoId = payload.getAlunoId();

        if (vinculoRepository.existsByProjetoIdAndAlunoId(projetoId, alunoId)) {
            return Resultado.DUPLICADO;
        }
        if (!alunoRepository.existsById(alunoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Aluno nao encontrado: " + alunoId);
        }
        int horas = payload.getHoras() != null ? payload.getHoras() : horasPadrao;
        vinculoRepository.saveAndFlush(new VinculoProcessado(projetoId, alunoId, horas));
        alunoRepository.incrementarCargaHoraria(alunoId, horas);
        return Resultado.PROCESSADO;
    }
}
