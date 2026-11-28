package com.exemplo.rag.documento;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints de ingestão e administração dos documentos.
 */
@RestController
@RequestMapping("/documentos")
@Tag(name = "Documentos", description = "Ingestão, consulta e exclusão de PDFs indexados")
public class DocumentosController {

    private final IngestaoService ingestaoService;
    private final DocumentoService documentoService;

    public DocumentosController(IngestaoService ingestaoService, DocumentoService documentoService) {
        this.ingestaoService = ingestaoService;
        this.documentoService = documentoService;
    }

    /**
     * Recebe um PDF via multipart e o indexa.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Ingere um PDF", description = "Reingerir o mesmo arquivo (mesmo SHA-256) não duplica chunks.")
    public ResponseEntity<IngestaoResponse> ingerir(@RequestPart("arquivo") MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new IngestaoInvalidaException("Envie um arquivo PDF no campo 'arquivo'.");
        }

        byte[] conteudo;
        try {
            conteudo = arquivo.getBytes();
        } catch (IOException ex) {
            throw new IngestaoInvalidaException("Não foi possível ler o arquivo enviado.", ex);
        }

        IngestaoService.ResultadoIngestao resultado = ingestaoService.ingerir(arquivo.getOriginalFilename(), conteudo);
        IngestaoResponse resposta = new IngestaoResponse(
                DocumentoResponse.de(resultado.documento()),
                resultado.duplicado(),
                resultado.chunksGravados());

        HttpStatus status = resultado.duplicado() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(resposta);
    }

    @GetMapping
    @Operation(summary = "Lista os documentos indexados")
    public List<DocumentoResponse> listar() {
        List<Documento> documentos = documentoService.listar();
        List<DocumentoResponse> respostas = new ArrayList<>(documentos.size());

        // Converte cada entidade em DTO; a entidade nunca cruza a borda HTTP.
        for (Documento documento : documentos) {
            respostas.add(DocumentoResponse.de(documento));
        }
        return respostas;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um documento pelo id")
    public DocumentoResponse buscar(@PathVariable UUID id) {
        return DocumentoResponse.de(documentoService.buscar(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove o documento e todos os seus chunks")
    public ResponseEntity<Void> excluir(@PathVariable UUID id) {
        ingestaoService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
