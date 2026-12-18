package br.reinos;
import br.reinos.dados.*;
import br.reinos.regras.PosicaoBloco;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class SistemasPersistenciaTest {
    @TempDir Path pasta;
    @Test void sangueSobreviveAoReinicioSemZerarDemaisDados() throws Exception {
        UUID id=UUID.randomUUID();Files.writeString(pasta.resolve("dados.yml"),"jogadores:\n  "+id+":\n    nome: Vampiro\n    raca: VAMPIRO\n    coroas: 321\n");
        Armazem a=new Armazem(pasta.toFile(),Logger.getAnonymousLogger());a.carregar();assertEquals(100,a.jogadores.get(id).sangue);
        a.jogadores.get(id).sangue=37.5;a.salvar();
        Armazem novo=new Armazem(pasta.toFile(),Logger.getAnonymousLogger());novo.carregar();assertEquals(37.5,novo.jogadores.get(id).sangue);assertEquals(321,novo.jogadores.get(id).coroas);
    }
    @Test void backupNovaEtapaIncluiLiquidosDefesasEAsOutrasFrentes() throws Exception {
        List<String> nomes=List.of("dados.yml","eventos.yml","evolucao.yml","obras.yml","config.yml","defesas.yml","sangue-rios.yml");
        for(String nome:nomes)Files.writeString(pasta.resolve(nome),"original: "+nome);
        Files.writeString(pasta.resolve("migracao-cultivos-cidadaos.ok"),"anterior");Migracao.prepararSangueDefesas(pasta.toFile());
        Path backup;try(var dirs=Files.list(pasta.resolve("backups"))){backup=dirs.findFirst().orElseThrow();}
        for(String nome:nomes)assertEquals("original: "+nome,Files.readString(backup.resolve(nome)));
        Files.writeString(pasta.resolve("dados.yml"),"alterado");Migracao.prepararSangueDefesas(pasta.toFile());assertEquals("original: dados.yml",Files.readString(backup.resolve("dados.yml")));
    }
    @Test void posicoesPersistidasNaoColidemEntreMundosOuCoordenadas(){
        UUID mundo=UUID.randomUUID();var p=new PosicaoBloco(mundo,-150,-64,301);assertEquals(p,PosicaoBloco.ler(p.chave()));
        assertNotEquals(p.chave(),new PosicaoBloco(UUID.randomUUID(),-150,-64,301).chave());
        assertNotEquals(p.chave(),new PosicaoBloco(mundo,-150,-6,4301).chave());
        assertThrows(IllegalArgumentException.class,()->PosicaoBloco.ler("invalido"));
    }
}
