package com.exemplo.rag.testsuporte;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * ChatModel falso para validar prompt e fluxo sem rede.
 */
public class FakeChatModel implements ChatModel {

    private final AtomicReference<Prompt> ultimoPrompt = new AtomicReference<>();
    private final AtomicInteger chamadas = new AtomicInteger();
    private volatile String resposta = "Resposta simulada. [politica-de-trocas.pdf, p. 1]";

    @Override
    public ChatResponse call(Prompt prompt) {
        ultimoPrompt.set(prompt);
        chamadas.incrementAndGet();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(resposta))));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        ultimoPrompt.set(prompt);
        chamadas.incrementAndGet();

        String[] partes = resposta.split(" ");
        Flux<ChatResponse> fluxo = Flux.empty();
        for (String parte : partes) {
            ChatResponse chunk = new ChatResponse(List.of(new Generation(new AssistantMessage(parte + " "))));
            fluxo = fluxo.concatWith(Flux.just(chunk));
        }
        return fluxo;
    }

    public void definirResposta(String novaResposta) {
        this.resposta = novaResposta;
    }

    public Prompt ultimoPrompt() {
        return ultimoPrompt.get();
    }

    public int chamadas() {
        return chamadas.get();
    }

    public void resetar() {
        ultimoPrompt.set(null);
        chamadas.set(0);
        resposta = "Resposta simulada. [politica-de-trocas.pdf, p. 1]";
    }
}
