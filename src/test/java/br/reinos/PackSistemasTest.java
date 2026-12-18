package br.reinos;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PackSistemasTest {
    private JsonObject json(ZipFile zip,String path)throws Exception{var e=zip.getEntry(path);assertNotNull(e,path);try(var in=zip.getInputStream(e)){return JsonParser.parseString(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}}
    @Test void todosOsInvocadosTemModeloComTexturaEPartesValidas()throws Exception{
        var meta=JsonParser.parseString(Files.readString(Path.of("src/main/resources/invocacoes.json"))).getAsJsonObject();
        assertEquals(Set.of("SKELETON","ZOMBIE","WOLF","BEE","HORSE","SNOW_GOLEM"),meta.keySet());
        try(var zip=new ZipFile("src/main/resources/REINOS-pack.zip")){
            for(var tipo:meta.entrySet())for(var el:tipo.getValue().getAsJsonArray()){
                var p=el.getAsJsonObject();assertEquals(3,p.getAsJsonArray("centro").size());
                String chave=p.get("modelo").getAsString();assertTrue(chave.matches("[a-z0-9_./-]+"),chave);
                var item=json(zip,"assets/reinos/items/"+chave+".json");assertEquals("reinos:"+chave,item.getAsJsonObject("model").get("model").getAsString());
                var modelo=json(zip,"assets/reinos/models/"+chave+".json");
                for(var t:modelo.getAsJsonObject("textures").entrySet())assertNotNull(zip.getEntry("assets/"+t.getValue().getAsString().replace(":","/textures/")+".png"));
                for(var e:modelo.getAsJsonArray("elements"))for(String ponto:List.of("from","to"))for(var n:e.getAsJsonObject().getAsJsonArray(ponto))assertTrue(n.getAsDouble()>=-16&&n.getAsDouble()<=32);
            }
            assertNotNull(zip.getEntry("assets/reinos/textures/block/sangue.png.mcmeta"));
            var sangue=json(zip,"assets/reinos/items/fluidos/sangue.json");assertEquals("reinos:fluidos/sangue",sangue.getAsJsonObject("model").get("model").getAsString());
        }
    }
    @Test void receitasDoCompendioCorrespondemAosCatalogosRegistrados()throws Exception{
        var sistemas=JsonParser.parseString(Files.readString(Path.of("src/main/resources/sistemas.json"))).getAsJsonObject().getAsJsonObject("itens");
        var mundo=JsonParser.parseString(Files.readString(Path.of("mundo/src/main/resources/catalogo.json"))).getAsJsonObject();
        int total=mundo.getAsJsonObject("receitas").size();
        for(var item:sistemas.entrySet()){
            var d=item.getValue().getAsJsonObject();assertNotNull(Material.matchMaterial(d.get("base").getAsString()));
            if(!d.has("receita"))continue;total++;var r=d.getAsJsonObject("receita");
            String forma=r.getAsJsonArray("forma").asList().stream().map(JsonElement::getAsString).reduce("",String::concat);
            assertEquals(9,forma.length());for(char c:forma.toCharArray())if(c!=' '){String material=r.getAsJsonObject("legenda").get(String.valueOf(c)).getAsString();assertNotNull(Material.matchMaterial(material),material);}
        }
        String js=Files.readString(Path.of("site/data-conteudo.js"));var exportado=JsonParser.parseString(js.substring(js.indexOf(" = ")+3,js.lastIndexOf(';'))).getAsJsonObject();
        assertEquals(total,exportado.get("receitas").getAsInt());assertEquals(91,total);assertEquals(111,exportado.getAsJsonArray("itens").size());
        String sha=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of("mundo/src/main/resources/catalogo.json"))));
        assertEquals(sha,exportado.getAsJsonObject("fontesSha256").get("mundo").getAsString());
    }
}
