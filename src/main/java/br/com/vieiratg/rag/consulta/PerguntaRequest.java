package br.com.vieiratg.rag.consulta;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Pergunta enviada para a API.
 *
 * @param pergunta            texto da pergunta
 * @param documentoId         filtro opcional por documento
 * @param topK                quantidade de chunks (1 a 20)
 * @param limiarSimilaridade  limiar de cosseno (0 a 1)
 */
public record PerguntaRequest(
        @NotBlank(message = "a pergunta é obrigatória")
        @Size(max = 2000, message = "a pergunta deve ter no máximo 2000 caracteres")
        String pergunta,

        UUID documentoId,

        @Min(value = 1, message = "topK deve ser maior que zero")
        @Max(value = 20, message = "topK deve ser no máximo 20")
        Integer topK,

        @DecimalMin(value = "0.0", message = "limiarSimilaridade deve ser maior ou igual a zero")
        @DecimalMax(value = "1.0", message = "limiarSimilaridade deve ser menor ou igual a um")
        Double limiarSimilaridade) {
}
