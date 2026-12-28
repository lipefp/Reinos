package br.reinos;

import br.reinos.modelo.Raca;
import br.reinos.servico.Pets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Auditoria completa de integridade dos dois resource packs (Reinos e ReinosMundo):
 * valida 100% dos itens, modelos, texturas PNG, geometria e registro de atlas para Minecraft 26.3.
 */
class PackCompletoTest {
    private static final Path REINOS_PACK = Path.of("src/main/resources/REINOS-pack.zip");
    private static final Path MUNDO_PACK = Path.of("mundo/src/main/resources/mundo-pack.zip");
    private static final Path SISTEMAS_JSON = Path.of("src/main/resources/sistemas.json");
    private static final Path INVOCACOES_JSON = Path.of("src/main/resources/invocacoes.json");
    private static final Path CATALOGO_MUNDO = Path.of("mundo/src/main/resources/catalogo.json");

    private static String lerTexto(ZipFile zip, String entrada) throws Exception {
        ZipEntry e = zip.getEntry(entrada);
        assertNotNull(e, "Entrada ausente no pack: " + entrada);
        return new String(zip.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
    }

    private static Set<String> diretoriosAtlasBlocks(ZipFile zip) throws Exception {
        Set<String> dirs = new HashSet<>();
        dirs.add("block");
        ZipEntry e = zip.getEntry("assets/minecraft/atlases/blocks.json");
        if (e != null) {
            JsonObject obj = JsonParser.parseString(lerTexto(zip, "assets/minecraft/atlases/blocks.json")).getAsJsonObject();
            JsonArray sources = obj.getAsJsonArray("sources");
            if (sources != null) {
                for (JsonElement el : sources) {
                    JsonObject s = el.getAsJsonObject();
                    String type = s.has("type") ? s.get("type").getAsString() : "";
                    if (("minecraft:directory".equals(type) || "directory".equals(type)) && s.has("source")) {
                        dirs.add(s.get("source").getAsString());
                    }
                }
            }
        }
        return dirs;
    }

    private static void coletarRefsModelo(JsonElement node, List<String> refs) {
        if (node == null || node.isJsonNull()) return;
        if (node.isJsonObject()) {
            JsonObject o = node.getAsJsonObject();
            if (o.has("type") && o.has("model") && o.get("model").isJsonPrimitive()) {
                String t = o.get("type").getAsString();
                if ("minecraft:model".equals(t) || "model".equals(t)) {
                    refs.add(o.get("model").getAsString());
                }
            }
            for (Map.Entry<String, JsonElement> en : o.entrySet()) {
                coletarRefsModelo(en.getValue(), refs);
            }
        } else if (node.isJsonArray()) {
            for (JsonElement el : node.getAsJsonArray()) {
                coletarRefsModelo(el, refs);
            }
        }
    }

    private static void validarModelo(ZipFile zip, Set<String> blocksAtlas, String modelRef, String contexto, boolean exigirPastaPadraoReinos) throws Exception {
        int sep = modelRef.indexOf(':');
        String ns = sep > 0 ? modelRef.substring(0, sep) : "minecraft";
        String rel = sep > 0 ? modelRef.substring(sep + 1) : modelRef;
        if ("minecraft".equals(ns)) return;

        if (exigirPastaPadraoReinos && "reinos".equals(ns)) {
            assertTrue(
                rel.startsWith("item/") || rel.startsWith("block/"),
                contexto + ": modelo reinos deve ficar em models/item/ ou models/block/ (atual: " + modelRef + ")"
            );
        }

        String modelPath = "assets/" + ns + "/models/" + rel + ".json";
        JsonObject modelJson = JsonParser.parseString(lerTexto(zip, modelPath)).getAsJsonObject();

        Set<String> atlasesUsados = new HashSet<>();
        JsonObject textures = modelJson.getAsJsonObject("textures");
        if (textures != null) {
            for (Map.Entry<String, JsonElement> te : textures.entrySet()) {
                String texVal = te.getValue().getAsString();
                if (texVal.startsWith("#")) continue;
                int tsep = texVal.indexOf(':');
                String tns = tsep > 0 ? texVal.substring(0, tsep) : "minecraft";
                String trel = tsep > 0 ? texVal.substring(tsep + 1) : texVal;

                int slash = trel.indexOf('/');
                String topDir = slash > 0 ? trel.substring(0, slash) : trel;
                boolean emBlocks = blocksAtlas.contains(topDir);
                boolean emItems = "item".equals(topDir);
                assertTrue(
                    emBlocks || emItems,
                    contexto + ": diretório de textura '" + topDir + "' (" + texVal + ") não está registrado em nenhum atlas!"
                );
                if (emBlocks && !emItems) atlasesUsados.add("blocks");
                if (emItems && !emBlocks) atlasesUsados.add("items");

                if (!"minecraft".equals(tns)) {
                    String pngPath = "assets/" + tns + "/textures/" + trel + ".png";
                    ZipEntry pngEntry = zip.getEntry(pngPath);
                    assertNotNull(pngEntry, contexto + ": textura PNG ausente -> " + pngPath);
                    byte[] bytes = zip.getInputStream(pngEntry).readAllBytes();
                    assertNotNull(ImageIO.read(new ByteArrayInputStream(bytes)), contexto + ": PNG corrompido -> " + pngPath);
                }
            }
        }
        assertFalse(
            atlasesUsados.contains("blocks") && atlasesUsados.contains("items"),
            contexto + ": modelo mistura atlas blocks e items -> " + modelPath
        );

        JsonArray elements = modelJson.getAsJsonArray("elements");
        if (elements != null) {
            for (JsonElement el : elements) {
                JsonObject cubo = el.getAsJsonObject();
                for (String bound : List.of("from", "to")) {
                    JsonArray coords = cubo.getAsJsonArray(bound);
                    assertEquals(3, coords.size(), contexto + ": " + bound + " inválido em " + modelPath);
                    for (JsonElement c : coords) {
                        double v = c.getAsDouble();
                        assertTrue(v >= -16.0 && v <= 32.0, contexto + ": coordenada fora de [-16,32] em " + modelPath + ": " + v);
                    }
                }
                JsonObject faces = cubo.getAsJsonObject("faces");
                if (faces != null) {
                    for (Map.Entry<String, JsonElement> fe : faces.entrySet()) {
                        String ref = fe.getValue().getAsJsonObject().get("texture").getAsString();
                        if (ref.startsWith("#")) {
                            String k = ref.substring(1);
                            assertTrue(textures != null && textures.has(k), contexto + ": face usa #" + k + " não declarada em " + modelPath);
                        }
                    }
                }
            }
        }
    }

    private static void validarItemKey(ZipFile zip, Set<String> blocksAtlas, String ns, String chave, boolean exigirPastaPadraoReinos) throws Exception {
        String itemPath = "assets/" + ns + "/items/" + chave + ".json";
        JsonObject itemJson = JsonParser.parseString(lerTexto(zip, itemPath)).getAsJsonObject();
        List<String> refs = new ArrayList<>();
        coletarRefsModelo(itemJson, refs);
        assertFalse(refs.isEmpty(), "Sem referências de modelo em " + itemPath);
        for (String ref : refs) {
            validarModelo(zip, blocksAtlas, ref, itemPath, exigirPastaPadraoReinos);
        }
    }

    @Test
    void todosOsItensDoReinosEstaoIntegrosNoReinosPack() throws Exception {
        try (ZipFile zip = new ZipFile(REINOS_PACK.toFile())) {
            Set<String> blocksAtlas = diretoriosAtlasBlocks(zip);

            // 1. Todas as 20 raças: ícones, pets, armas (3 tiers) e acessórios
            for (Raca r : Raca.values()) {
                validarItemKey(zip, blocksAtlas, "reinos", "racas/" + r.chave(), true);
                validarItemKey(zip, blocksAtlas, "reinos", "pets/" + r.chave(), true);
                for (int t = 1; t <= 3; t++) {
                    validarItemKey(zip, blocksAtlas, "reinos", "armas/" + r.chave() + "_" + t, true);
                }
                if (r.acessorio != null) {
                    validarItemKey(zip, blocksAtlas, "reinos", "acessorios/" + r.acessorio, true);
                }
            }
            for (Pets.TipoPet pet : Pets.TipoPet.values()) {
                validarItemKey(zip, blocksAtlas, "reinos", "pets/" + pet.name().toLowerCase(Locale.ROOT), true);
            }

            // 2. Todos os 7 itens de sistemas.json
            JsonObject sistemas = JsonParser.parseString(Files.readString(SISTEMAS_JSON, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("itens");
            assertEquals(7, sistemas.size(), "Total de itens em sistemas.json");
            for (String id : sistemas.keySet()) {
                validarItemKey(zip, blocksAtlas, "reinos", "sistemas/" + id, true);
            }

            // 3. Todas as 6 invocações (35 ossos)
            JsonObject invocacoes = JsonParser.parseString(Files.readString(INVOCACOES_JSON, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : invocacoes.entrySet()) {
                for (JsonElement parte : e.getValue().getAsJsonArray()) {
                    String modelo = parte.getAsJsonObject().get("modelo").getAsString();
                    validarItemKey(zip, blocksAtlas, "reinos", modelo, true);
                }
            }

            // 4. Fluido de sangue (RiosSangue)
            validarItemKey(zip, blocksAtlas, "reinos", "fluidos/sangue", true);

            // 5. Varredura exaustiva de 100% dos assets/*/items/**/*.json presentes no REINOS-pack.zip
            int totalItems = 0;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.matches("^assets/[^/]+/items/.*\\.json$")) {
                    String[] p = name.split("/", 4);
                    String ns = p[1];
                    String chave = p[3].substring(0, p[3].length() - ".json".length());
                    validarItemKey(zip, blocksAtlas, ns, chave, true);
                    totalItems++;
                }
            }
            assertTrue(totalItems >= 470, "Esperado ao menos 470 definições de itens no REINOS-pack.zip, encontrado: " + totalItems);
        }
    }

    @Test
    void todosOsItensBlocosMoveisPlantasECriaturasDoReinosMundoEstaoIntegrosNoMundoPack() throws Exception {
        JsonObject catalogo = JsonParser.parseString(Files.readString(CATALOGO_MUNDO, StandardCharsets.UTF_8)).getAsJsonObject();

        try (ZipFile zip = new ZipFile(MUNDO_PACK.toFile())) {
            Set<String> blocksAtlas = diretoriosAtlasBlocks(zip);
            assertTrue(blocksAtlas.contains("bloco"), "Atlas blocks.json deve registrar diretório 'bloco' para os 17 blocos raciais");

            // 1. Todos os 134 itens do catálogo (e modelos de móveis colocados no mundo)
            JsonObject itens = catalogo.getAsJsonObject("itens");
            assertEquals(134, itens.size(), "Total de itens em catalogo.json");
            for (Map.Entry<String, JsonElement> en : itens.entrySet()) {
                String id = en.getKey();
                JsonObject d = en.getValue().getAsJsonObject();
                validarItemKey(zip, blocksAtlas, "reinos_mundo", id, false);
                if ("movel".equals(d.has("tipo") ? d.get("tipo").getAsString() : "") && d.has("modelo") && !d.get("modelo").isJsonNull()) {
                    validarItemKey(zip, blocksAtlas, "reinos_mundo", "movel/" + d.get("modelo").getAsString(), false);
                }
            }

            // 2. Todas as plantas em todos os estágios
            JsonObject plantas = catalogo.getAsJsonObject("plantas");
            for (Map.Entry<String, JsonElement> en : plantas.entrySet()) {
                String id = en.getKey();
                int estagios = en.getValue().getAsJsonObject().has("estagios") ? en.getValue().getAsJsonObject().get("estagios").getAsInt() : 3;
                for (int est = 0; est < estagios; est++) {
                    validarItemKey(zip, blocksAtlas, "reinos_mundo", "planta/" + id + "_" + est, false);
                }
            }

            // 3. Todas as 24 criaturas (rigs com ossos + modelos simples)
            JsonObject criaturas = catalogo.getAsJsonObject("criaturas");
            for (Map.Entry<String, JsonElement> en : criaturas.entrySet()) {
                String id = en.getKey();
                JsonObject d = en.getValue().getAsJsonObject();
                if (d.has("ossos") && d.get("ossos").isJsonArray()) {
                    String rig = d.has("rig") && !d.get("rig").isJsonNull() ? d.get("rig").getAsString() : id;
                    for (JsonElement osso : d.getAsJsonArray("ossos")) {
                        String nome = osso.getAsJsonObject().get("nome").getAsString();
                        validarItemKey(zip, blocksAtlas, "reinos_mundo", "rig_" + rig + "_" + nome, false);
                    }
                } else {
                    String modelo = d.has("modelo") && !d.get("modelo").isJsonNull() ? d.get("modelo").getAsString() : id;
                    validarItemKey(zip, blocksAtlas, "reinos_mundo", "criatura_" + modelo, false);
                }
            }

            // 4. Todas as 25 variantes customizadas de note_block.json (blocos colocados no mundo)
            JsonObject nb = JsonParser.parseString(lerTexto(zip, "assets/minecraft/blockstates/note_block.json")).getAsJsonObject();
            JsonObject variants = nb.getAsJsonObject("variants");
            int blocosCustom = 0;
            for (Map.Entry<String, JsonElement> v : variants.entrySet()) {
                String modelRef = v.getValue().getAsJsonObject().get("model").getAsString();
                if (!modelRef.startsWith("minecraft:")) {
                    validarModelo(zip, blocksAtlas, modelRef, "note_block[" + v.getKey() + "]", false);
                    blocosCustom++;
                }
            }
            assertEquals(25, blocosCustom, "Total de blocos customizados em note_block.json");

            // 5. Varredura exaustiva de 100% dos assets/reinos_mundo/items/**/*.json do mundo-pack.zip
            int totalItems = 0;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.matches("^assets/reinos_mundo/items/.*\\.json$")) {
                    String chave = name.substring("assets/reinos_mundo/items/".length(), name.length() - ".json".length());
                    validarItemKey(zip, blocksAtlas, "reinos_mundo", chave, false);
                    totalItems++;
                }
            }
            assertTrue(totalItems >= 280, "Esperado ao menos 280 definições de itens no mundo-pack.zip, encontrado: " + totalItems);
        }
    }
}
