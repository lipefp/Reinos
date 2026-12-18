package br.reinos;
import br.reinos.dados.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class MigracaoAventuraTest {
    @TempDir Path pasta;
    @Test void dadosAntigosEntramSemZerarReinoNemCoroas() throws Exception {
        UUID id=UUID.randomUUID();
        Files.writeString(pasta.resolve("dados.yml"),"jogadores:\n  "+id+":\n    nome: Antigo\n    raca: ELFO\n    classe: ARQUEIRO\n    sexo: F\n    reino: antigo\n    coroas: 321.5\nreinos:\n  antigo:\n    nome: Antigo\n    dono: "+id+"\n    membros: ["+id+"]\n    nivel: 3\n    mundo: world\n    x: 100\n    y: 64\n    z: 200\n    estoque:\n      madeira: 48\n");
        Armazem a=new Armazem(pasta.toFile(),Logger.getAnonymousLogger());a.carregar();assertEquals(321.5,a.jogadores.get(id).coroas);assertEquals(1,a.jogadores.get(id).aventura.nivel());assertEquals(3,a.reinos.get("antigo").nivel);assertEquals(48,a.reinos.get("antigo").estoque.get("madeira"));
        a.jogadores.get(id).aventura.xp=60;a.reinos.get("antigo").obraAutomatica=true;a.reinos.get("antigo").obraPagaAte=3;a.reinos.get("antigo").pedidoObra=4;a.salvar();a.carregar();
        assertEquals(321.5,a.jogadores.get(id).coroas);assertEquals(2,a.jogadores.get(id).aventura.nivel());assertEquals(3,a.reinos.get("antigo").nivel);assertTrue(a.reinos.get("antigo").obraAutomatica);assertEquals(3,a.reinos.get("antigo").obraPagaAte);assertEquals(4,a.reinos.get("antigo").pedidoObra);
    }
    @Test void backupIncluiEventosERodaUmaVez() throws Exception {
        for(String s:List.of("dados.yml","obras.yml","eventos.yml","config.yml"))Files.writeString(pasta.resolve(s),"original: "+s);
        Migracao.preparar(pasta.toFile());Path backup;try(var dirs=Files.list(pasta.resolve("backups"))){backup=dirs.findFirst().orElseThrow();}
        for(String s:List.of("dados.yml","obras.yml","eventos.yml","config.yml"))assertEquals("original: "+s,Files.readString(backup.resolve(s)));
        Files.writeString(pasta.resolve("dados.yml"),"dados modificados");Migracao.preparar(pasta.toFile());assertEquals("original: dados.yml",Files.readString(backup.resolve("dados.yml")));
        try(var dirs=Files.list(pasta.resolve("backups"))){assertEquals(1,dirs.count());}
    }
    @Test void novaProgressaoFazBackupMesmoQuandoMigracaoAnteriorJaFoiAplicada() throws Exception {
        Files.writeString(pasta.resolve("migracao-0.5.0.ok"),"migração anterior");
        Files.writeString(pasta.resolve("dados.yml"),"nivel: 4");
        Files.writeString(pasta.resolve("evolucao.yml"),"molde: original");
        Files.writeString(pasta.resolve("eventos.yml"),"coroas: 100");
        Migracao.prepararCultivosCidadaos(pasta.toFile());
        Path backup;try(var dirs=Files.list(pasta.resolve("backups"))){backup=dirs.findFirst().orElseThrow();}
        assertEquals("nivel: 4",Files.readString(backup.resolve("dados.yml")));
        assertEquals("molde: original",Files.readString(backup.resolve("evolucao.yml")));
        assertEquals("coroas: 100",Files.readString(backup.resolve("eventos.yml")));
        Files.writeString(pasta.resolve("dados.yml"),"nivel: 5");
        Migracao.prepararCultivosCidadaos(pasta.toFile());
        assertEquals("nivel: 4",Files.readString(backup.resolve("dados.yml")));
        try(var dirs=Files.list(pasta.resolve("backups"))){assertEquals(1,dirs.count());}
    }

}
