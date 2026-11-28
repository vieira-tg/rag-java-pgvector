package com.exemplo.rag.consulta;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * Endpoints de perguntas com recuperação aumentada.
 */
@RestController
@RequestMapping("/perguntas")
@Tag(name = "Perguntas", description = "Consulta RAG com citações de arquivo e página")
public class PerguntasController {

    private final ConsultaService consultaService;

    public PerguntasController(ConsultaService consultaService) {
        this.consultaService = consultaService;
    }

    @PostMapping
    @Operation(summary = "Responde uma pergunta", description = "Usa top-k, limiar e filtro opcional por documento.")
    public RespostaPergunta perguntar(@Valid @RequestBody PerguntaRequest request) {
        return consultaService.responder(request);
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Responde via SSE", description = "Eventos: citacoes, token, fim e erro.")
    public Flux<ServerSentEvent<Object>> perguntarStreaming(@Valid @RequestBody PerguntaRequest request) {
        return consultaService.responderStreaming(request);
    }
}
