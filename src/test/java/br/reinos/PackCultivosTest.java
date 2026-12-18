package br.reinos;

import com.google.gson.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PackCultivosTest {
    private final Path pack = Path.of("mundo/src/main/resources/mundo-pack.zip");

    private JsonObject json(ZipFile z, String nome) throws Exception {
        var entry = z.getEntry(nome);
        assertNotNull(entry, "Recurso ausente: " + nome);
        return JsonParser.parseString(new String(z.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test void osNoveEstagiosResolvemAChaveRealDosItemDisplaysEConservamChavesAntigas() throws Exception {
        try (ZipFile z = new ZipFile(pack.toFile())) {
            for (String planta : List.of("tomate", "milho", "uva")) for (int estagio=0; estagio<3; estagio++) {
                String chave = "planta/" + planta + "_" + estagio;
                var item = json(z,"assets/reinos_mundo/items/" + chave + ".json");
                String modelo = item.getAsJsonObject("model").get("model").getAsString();
                assertEquals("reinos_mundo:" + chave, modelo);
                var obj = json(z,"assets/reinos_mundo/models/" + chave + ".json");
                for (var e : obj.getAsJsonObject("textures").entrySet()) {
                    String textura=e.getValue().getAsString();
                    assertNotNull(z.getEntry("assets/"+textura.replace(":","/textures/")+".png"), textura);
                }
                assertNotNull(z.getEntry("assets/reinos_mundo/items/planta_"+planta+"_"+estagio+".json"));
            }
        }
    }

    @Test void atlasIncluiAsPastasDeTexturasDasPlantasMoveisCriaturasEOssos() throws Exception {
        try (ZipFile z = new ZipFile(pack.toFile())) {
            Set<String> fontes=new HashSet<>();
            for(var e:json(z,"assets/minecraft/atlases/blocks.json").getAsJsonArray("sources")) {
                var s=e.getAsJsonObject();
                if(s.get("type").getAsString().endsWith("directory"))
                    fontes.add(s.get("source").getAsString()+":"+s.get("prefix").getAsString());
            }
            for(String pasta:List.of("planta","movel","criatura","rig"))
                assertTrue(fontes.contains(pasta+":"+pasta+"/"),pasta);
        }
    }
}
