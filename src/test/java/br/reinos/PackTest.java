package br.reinos;

import br.reinos.modelo.Raca;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

/** Confere o pack que vai dentro do plugin, do jeito que o cliente do Minecraft o lê. */
class PackTest {
    static final Path PACK = Path.of("src/main/resources/REINOS-pack.zip");

    static String ler(ZipFile z, String nome) throws Exception {
        var e = z.getEntry(nome); assertNotNull(e, "falta no pack: " + nome);
        return new String(z.getInputStream(e).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }

    static int espaco(String json, char c) {
        // "\\uf808": -8  → acha o avanço do caractere de espaço na fonte
        var m = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(String.valueOf(c)) + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        assertTrue(m.find(), "espaço não definido: U+" + Integer.toHexString(c));
        return Integer.parseInt(m.group(1));
    }

    @Test
    void fundoDosMenusAlinhaComOBauEOTextoCaiEmX8() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            String fonte = ler(z, "assets/reinos/font/gui.json");
            for (String g : List.of("escolha_raca", "escolha_classe", "escolha_reino", "confirmacao", "perfil")) {
                BufferedImage im = ImageIO.read(new ByteArrayInputStream(z.getInputStream(z.getEntry("assets/reinos/textures/font/gui/" + g + ".png")).readAllBytes()));
                assertEquals(176, im.getWidth(), g + ": largura do baú");
                assertEquals(222, im.getHeight(), g + ": altura do baú de 6 linhas");
                // regra do cliente: avanço = última coluna não transparente + 1, vezes a escala, + 1
                int ultima = -1;
                for (int x = 0; x < im.getWidth(); x++) for (int y = 0; y < im.getHeight(); y++) if ((im.getRGB(x, y) >>> 24) != 0) { ultima = x; break; }
                int avanco = ultima + 1 + 1;
                assertEquals(177, avanco, g);
                int x = 8 + espaco(fonte, br.reinos.menu.Menus.RECUO.charAt(0));
                assertEquals(0, x, "o fundo começa na borda esquerda do baú");
                x += avanco;
                for (char c : br.reinos.menu.Menus.VOLTA.toCharArray()) x += espaco(fonte, c);
                assertEquals(8, x, "o texto do título começa em x=8 (" + g + ")");
            }
            assertTrue(fonte.contains("\"ascent\": 13") && fonte.contains("\"height\": 222"), "topo do fundo no topo do baú");
        }
    }

    @Test
    void cadaConstrucaoTemMarcadorNosCincoNiveis() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            var area = br.reinos.colonia.Area.entre(0, 0, 0, 4, 4, 4);
            for (var tipo : br.reinos.colonia.Hut.Tipo.values()) for (int nivel = 1; nivel <= 5; nivel++) {
                var hut = new br.reinos.colonia.Hut("h", "r", "m", tipo, 1, 1, 1, nivel, area, List.of(), List.of());
                String m = br.reinos.colonia.SimbolosHuts.modelo(hut);
                assertTrue(ler(z, "assets/reinos/items/" + m + ".json").contains("reinos:item/" + m + "\""), m);
                ler(z, "assets/reinos/models/item/" + m + ".json");
                assertNotNull(ImageIO.read(z.getInputStream(z.getEntry("assets/reinos/textures/item/" + m + ".png"))), m);
            }
            // Contrato com os marcadores fabricáveis (PR #61). Atril sem marca continua com o modelo do jogo.
            String atril = ler(z, "assets/minecraft/items/lectern.json");
            for (var tipo : br.reinos.colonia.Hut.Tipo.values()) assertTrue(atril.contains("\"reinos:marcador_" + tipo.name().toLowerCase(Locale.ROOT) + "\""), tipo.name());
            assertTrue(atril.contains("minecraft:block/lectern"), "atril comum");
        }
    }

    @Test
    void cadaAcessorioTemModeloTexturaENome() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            String pt = ler(z, "assets/reinos/lang/pt_br.json"), en = ler(z, "assets/reinos/lang/en_us.json");
            for (Raca r : Raca.values()) {
                if (r.acessorio == null) continue;
                ler(z, "assets/reinos/items/acessorios/" + r.acessorio + ".json");
                String m = ler(z, "assets/reinos/models/item/acessorios/" + r.acessorio + ".json");
                assertTrue(m.contains("reinos:item/acessorios/" + r.acessorio), r + ": modelo aponta a textura");
                assertNotNull(z.getEntry("assets/reinos/textures/item/acessorios/" + r.acessorio + ".png"), r + ": textura");
                String chave = "item.reinos.acessorios." + r.acessorio;
                assertTrue(pt.contains(chave) && en.contains(chave), r + ": nome traduzido em pt_br e en_us");
            }
            String meta = ler(z, "pack.mcmeta");
            assertTrue(meta.contains("\"min_format\": 97"), "formato do pack do 26.3");
        }
    }

    @Test
    void mumiaEVampiroTemArtePropria() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            byte[] morto = z.getInputStream(z.getEntry("assets/reinos/textures/entity/raca/reinos_rei_morto_vivo.png")).readAllBytes();
            for (String r : List.of("mumia", "vampiro")) {
                var rei = z.getEntry("assets/reinos/textures/entity/raca/reinos_rei_" + r + ".png");
                assertNotNull(rei, r + ": rei");
                assertFalse(Arrays.equals(morto, z.getInputStream(rei).readAllBytes()), r + ": rei ainda é cópia do morto-vivo");
                assertTrue(ler(z, "assets/reinos/models/item/racas/" + r + ".json").contains("reinos:item/racas/" + r), r + ": ícone próprio");
                assertNotNull(z.getEntry("assets/reinos/textures/item/racas/" + r + ".png"), r + ": textura do ícone");
            }
        }
    }

    @Test
    void todaSkinDeManequimExisteNoPack() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            for (Raca r : Raca.values()) {
                for (int v = 0; v < 4; v++) for (boolean f : new boolean[]{true, false}) {
                    String n = br.reinos.servico.Corpos.skinCidadao(r, f, v);
                    assertNotNull(z.getEntry("assets/reinos/textures/entity/raca/" + n + ".png"), "falta skin de cidadão " + n);
                }
                assertNotNull(z.getEntry("assets/reinos/textures/entity/raca/reinos_rei_" + r.chave() + ".png"), "falta skin do rei " + r);
            }
            assertTrue(ler(z, "assets/minecraft/lang/pt_br.json").contains("container.inventory"), "rótulo Inventário escondido nos menus");
        }
    }

    @Test
    void sha1DoServidorEmbutido() throws Exception {
        byte[] b = Files.readAllBytes(PACK);
        assertEquals(40, br.reinos.servico.ServidorPack.sha1(b).length());
    }
    @Test
    void armasReferenciadasPeloPluginExistemNosTresTiers() throws Exception {
        try (ZipFile z = new ZipFile(PACK.toFile())) {
            for (Raca r : Raca.values()) {
                if (r == Raca.ELFO) continue; // animação do arco vanilla
                for (int tier = 1; tier <= 3; tier++) {
                    String chave = r.chave() + "_" + tier;
                    String item = ler(z, "assets/reinos/items/armas/" + chave + ".json");
                    assertTrue(item.contains("reinos:item/armas/" + chave), "definição do item " + chave);
                    String modelo = ler(z, "assets/reinos/models/item/armas/" + chave + ".json");
                    assertTrue(modelo.contains("\"elements\""), "geometria do item " + chave);
                    var jsonModelo = com.google.gson.JsonParser.parseString(modelo).getAsJsonObject();
                    var texturas = jsonModelo.getAsJsonObject("textures");
                    assertNotNull(texturas, "texturas do item " + chave);
                    assertFalse(texturas.isEmpty(), "modelo sem texturas " + chave);
                    for (var entrada : texturas.entrySet()) {
                        String textura = entrada.getValue().getAsString();
                        if (textura.startsWith("reinos:")) {
                            String caminho = "assets/reinos/textures/" + textura.substring("reinos:".length()) + ".png";
                            assertNotNull(z.getEntry(caminho), "textura ausente: " + caminho);
                        }
                    }
                }
            }
            for (Raca r : Raca.values()) for (int t = 1; t <= 3; t++)
                assertNotEquals("CROSSBOW", br.reinos.servico.ArmasRaciais.perfil(r).material(t),
                    "não reintroduzir besta carregada enquanto set_equipment está sob investigação");
        }
    }
}
