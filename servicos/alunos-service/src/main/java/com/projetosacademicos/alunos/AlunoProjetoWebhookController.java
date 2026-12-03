package com.projetosacademicos.alunos;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AlunoProjetoWebhookController {
    private final AlunoProjetoWebhookService service;
    private final String segredo;

    public AlunoProjetoWebhookController(AlunoProjetoWebhookService service,
            @Value("${webhooks.secret}") String segredo) {
        this.service = service;
        this.segredo = segredo;
    }

    @PostMapping("/webhooks/aluno-projeto")
    public ResponseEntity<Map<String, Object>> receber(
            @RequestHeader(value = "X-Webhook-Secret", required = false) String segredoRecebido,
            @Valid @RequestBody AlunoProjetoWebhook payload) {
        if (!segredoValido(segredoRecebido)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Segredo do webhook invalido");
        }
        AlunoProjetoWebhookService.Resultado resultado;
        try {
            resultado = service.processar(payload);
        } catch (DataIntegrityViolationException corrida) {
            resultado = AlunoProjetoWebhookService.Resultado.DUPLICADO;
        }
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("status", resultado.name());
        corpo.put("alunoId", payload.getAlunoId());
        corpo.put("projetoId", payload.getProjetoId());
        return ResponseEntity.ok(corpo);
    }

    private boolean segredoValido(String recebido) {
        if (recebido == null) return false;
        return MessageDigest.isEqual(
            recebido.getBytes(StandardCharsets.UTF_8), segredo.getBytes(StandardCharsets.UTF_8));
    }
}
