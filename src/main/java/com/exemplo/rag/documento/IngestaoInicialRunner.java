package com.exemplo.rag.documento;

import com.exemplo.rag.config.IngestaoProperties;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Ingere os PDFs de {@code data/docs} na subida quando a flag está ligada.
 * O Docker Compose liga esta opção para que o projeto funcione sem passo manual.
 */
@Component
@ConditionalOnProperty(prefix = "rag.ingestao", name = "inicial", havingValue = "true")
public class IngestaoInicialRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IngestaoInicialRunner.class);

    private final IngestaoService ingestaoService;
    private final IngestaoProperties propriedades;

    public IngestaoInicialRunner(IngestaoService ingestaoService, IngestaoProperties propriedades) {
        this.ingestaoService = ingestaoService;
        this.propriedades = propriedades;
    }

    @Override
    public void run(ApplicationArguments args) {
        Path diretorio = Path.of(propriedades.diretorio()).toAbsolutePath().normalize();
        if (!Files.isDirectory(diretorio)) {
            log.warn("Ingestão inicial ignorada: diretório {} não existe.", diretorio);
            return;
        }

        List<Path> arquivos = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(diretorio, "*.pdf")) {
            for (Path arquivo : stream) {
                arquivos.add(arquivo);
            }
        } catch (IOException ex) {
            log.error("Não foi possível listar o diretório de documentos {}.", diretorio, ex);
            return;
        }

        // Ordem determinística facilita a leitura dos logs de inicialização.
        arquivos.sort(Comparator.comparing(path -> path.getFileName().toString()));

        for (Path arquivo : arquivos) {
            String nome = arquivo.getFileName().toString();
            try {
                byte[] conteudo = Files.readAllBytes(arquivo);
                IngestaoService.ResultadoIngestao resultado = ingestaoService.ingerir(nome, conteudo);
                if (resultado.duplicado()) {
                    log.info("Ingestão inicial: {} já estava indexado; ignorado.", nome);
                } else {
                    log.info("Ingestão inicial: {} indexado com {} chunks.", nome, resultado.chunksGravados());
                }
            } catch (IOException ex) {
                log.error("Ingestão inicial: não foi possível ler {}.", arquivo, ex);
            } catch (RuntimeException ex) {
                // Um arquivo inválido não deve impedir a aplicação de iniciar.
                log.error("Ingestão inicial: falha ao indexar {}.", arquivo, ex);
            }
        }
    }
}
