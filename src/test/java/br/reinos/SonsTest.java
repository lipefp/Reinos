package br.reinos;

import br.reinos.regras.LimiteSons;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.*;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SonsTest {
    @Test
    void limiteSeguraRepeticaoENaoCresceSemFim() {
        var l = new LimiteSons();
        assertTrue(l.passar("a", 1000, 500));
        assertFalse(l.passar("a", 1499, 500));
        assertFalse(l.livre("a", 1499, 500));
        assertTrue(l.passar("b", 1499, 500), "outra chave não espera");
        assertTrue(l.passar("a", 1500, 500));
        assertTrue(l.passar("a", 10, 500), "relógio que voltou não prende o som");
        for (int i = 0; i < 9000; i++) l.passar("x" + i, 2000 + i, 500);
        assertTrue(l.tamanho() <= 2000, "guardou " + l.tamanho());
    }

    @Test
    void packTemOsSonsQueOPluginPede() throws Exception {
        try (ZipFile z = new ZipFile(PackTest.PACK.toFile())) {
            JsonObject sons = JsonParser.parseString(PackTest.ler(z, "assets/reinos_sons/sounds.json")).getAsJsonObject();
            JsonObject legendas = JsonParser.parseString(PackTest.ler(z, "assets/reinos_sons/lang/pt_br.json")).getAsJsonObject();
            Set<String> pedidos = new TreeSet<>(List.of("registro", "melhoria", "clique", "alerta"));
            for (String o : List.of("lenhador", "fazendeiro", "coletor", "minerador", "ferreiro", "cacador", "pescador", "construtor", "mercador", "guarda")) pedidos.add("trabalho." + o);
            assertEquals(pedidos, new TreeSet<>(sons.keySet()));
            for (String nome : pedidos) {
                JsonObject s = sons.getAsJsonObject(nome);
                assertTrue(legendas.has(s.get("subtitle").getAsString()), "sem legenda: " + nome);
                assertEquals(nome.startsWith("trabalho.") ? 3 : 1, s.getAsJsonArray("sounds").size(), "variantes de " + nome);
                for (var a : s.getAsJsonArray("sounds")) {
                    String arquivo = "assets/reinos_sons/sounds/" + a.getAsString().substring("reinos_sons:".length()) + ".ogg";
                    byte[] b = z.getInputStream(Objects.requireNonNull(z.getEntry(arquivo), arquivo)).readAllBytes();
                    assertEquals("OggS", new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII), arquivo);
                    assertEquals("vorbis", new String(b, 29, 6, java.nio.charset.StandardCharsets.US_ASCII), arquivo);
                    assertEquals(1, b[39], "som estéreo não perde volume com a distância: " + arquivo);
                    assertTrue(b.length < 25_000, arquivo + " com " + b.length + " bytes");
                }
            }
        }
    }
}
