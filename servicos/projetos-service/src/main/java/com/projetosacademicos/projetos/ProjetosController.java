package com.projetosacademicos.projetos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projetos")
public class ProjetosController {
    private final ProjetoRepository repository;
    private final AlunoProjetoWebhookPublisher webhookPublisher;
    private final MensagemChatRepository mensagens;
    public ProjetosController(ProjetoRepository repository, AlunoProjetoWebhookPublisher webhookPublisher,
            MensagemChatRepository mensagens) {
        this.repository = repository;
        this.webhookPublisher = webhookPublisher;
        this.mensagens = mensagens;
    }

    @GetMapping public List<Projeto> listar() { return repository.findAll(); }
    @GetMapping("/{id}") public ResponseEntity<Projeto> obter(@PathVariable Long id) {
        return repository.findById(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
    @GetMapping("/titulo/{titulo}") public List<Projeto> porTitulo(@PathVariable String titulo) {
        return repository.findByTitulo(titulo);
    }
    @GetMapping("/professor/{id}") public List<Projeto> porProfessor(@PathVariable Long id) {
        return repository.findByProfessorResponsavelId(id);
    }
    @GetMapping("/aluno/{id}") public List<Projeto> porAluno(@PathVariable Long id) {
        return repository.findDistinctByAlunosIdsContaining(id);
    }
    @PostMapping public ResponseEntity<Projeto> cadastrar(@RequestBody Projeto projeto) {
        projeto.setId(null);
        Projeto salvo = repository.save(projeto);
        webhookPublisher.publicarNovosVinculos(salvo, Collections.<Long>emptyList());
        return ResponseEntity.status(HttpStatus.CREATED).body(salvo);
    }
    @PutMapping("/{id}") public ResponseEntity<Projeto> atualizar(@PathVariable Long id, @RequestBody Projeto projeto) {
        Optional<Projeto> atual = repository.findById(id);
        if (!atual.isPresent()) return ResponseEntity.notFound().build();
        List<Long> alunosAnteriores = new ArrayList<>(atual.get().getAlunosIds());
        projeto.setId(id);
        Projeto salvo = repository.save(projeto);
        webhookPublisher.publicarNovosVinculos(salvo, alunosAnteriores);
        return ResponseEntity.ok(salvo);
    }
    
    @Transactional
    @DeleteMapping("/{id}") public ResponseEntity<Void> remover(@PathVariable Long id) {
        if (!repository.existsById(id)) return ResponseEntity.notFound().build();
        mensagens.apagarHistoricoDoProjeto(id);
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}