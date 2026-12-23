package br.reinos;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

class IntegridadeModelosTest {
    private static final Path PACK = Path.of("src/main/resources/REINOS-pack.zip");

    @Test void arquivosDoPackNaoTemCaminhosDuplicados() throws Exception {
        try (ZipFile zip = new ZipFile(PACK.toFile())) {
            var nomes = new HashSet<String>();
            var entradas = zip.entries();
            while (entradas.hasMoreElements()) {
                var entrada = entradas.nextElement();
                assertTrue(nomes.add(entrada.getName()), "Entrada duplicada: " + entrada.getName());
            }
        }
    }

    @Test void modelosEDefinicoesDeItensSaoJsonValido() throws Exception {
        int verificados = 0;
        try (ZipFile zip = new ZipFile(PACK.toFile())) {
            var entradas = zip.entries();
            while (entradas.hasMoreElements()) {
                var entrada = entradas.nextElement();
                String nome = entrada.getName();
                if (!entrada.isDirectory() && nome.endsWith(".json")
                        && (nome.startsWith("assets/reinos/models/") || nome.startsWith("assets/reinos/items/"))) {
                    try (var entradaJson = zip.getInputStream(entrada)) {
                        String conteudo = new String(entradaJson.readAllBytes(), StandardCharsets.UTF_8);
                        assertTrue(JsonParser.parseString(conteudo).isJsonObject(), nome);
                    } catch (RuntimeException ex) {
                        fail("JSON inválido em " + nome + ": " + ex.getMessage());
                    }
                    verificados++;
                }
            }
        }
        assertTrue(verificados > 0, "Nenhum modelo ou definição de item encontrado");
    }
}
