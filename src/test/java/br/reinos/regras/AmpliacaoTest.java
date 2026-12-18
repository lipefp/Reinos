package br.reinos.regras;

import br.reinos.modelo.Dados;
import br.reinos.dados.Armazem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class AmpliacaoTest {
    @TempDir Path pasta;
    private Dados.Reino reino() { return new Dados.Reino("teste","Teste"); }
    @Test void materiaisSoNaoPermitemPularObraOuEtapa() {
        var r=reino();r.estoque.putAll(Regras.recursosParaNivel(2));
        assertFalse(Ampliacao.concluir(r,1));
        assertTrue(Ampliacao.iniciar(r));assertEquals(1,r.nivel);
        assertFalse(Ampliacao.concluir(r,1));
        Ampliacao.trabalhar(r,59);assertFalse(Ampliacao.concluir(r,1));
        Ampliacao.trabalhar(r,1);assertTrue(Ampliacao.concluir(r,1));
        assertEquals(2,r.nivel);assertFalse(Ampliacao.concluir(r,2));
        assertEquals(2,r.pedidoObra);assertEquals(0,r.ampliacaoAlvo);
    }
    @Test void pedidoIncompletoNaoConsomeEMesmoPedidoNaoCobraDuasVezes() {
        var r=reino();r.estoque.put("madeira",127);
        assertFalse(Ampliacao.iniciar(r));assertEquals(127,r.estoque.get("madeira"));
        r.estoque.putAll(Regras.recursosParaNivel(2));
        assertTrue(Ampliacao.iniciar(r));assertEquals(0,r.estoque.get("madeira"));
        assertTrue(Ampliacao.iniciar(r));assertEquals(0,r.estoque.get("madeira"));
        r.ampliacaoAlvo=4;Ampliacao.trabalhar(r,1000);assertFalse(Ampliacao.concluir(r,10));
    }
    @Test void reinicioRetomaPagamentoProgressoEObjetivosSemAlterarNivel() {
        var a=new Armazem(pasta.toFile(),Logger.getAnonymousLogger());
        var r=reino();r.dono=UUID.randomUUID();r.mundo="world";r.pedidoObra=2;r.obraAutomatica=true;
        r.estoque.putAll(Regras.recursosParaNivel(2));r.estoque.put("diamante",8);
        r.cultivoMarinho="10,50,20";r.objetivosBase.put(r.dono+":pedidos",3);
        assertTrue(Ampliacao.iniciar(r));Ampliacao.trabalhar(r,17);
        a.reinos.put(r.id,r);a.salvar();
        var novo=new Armazem(pasta.toFile(),Logger.getAnonymousLogger());novo.carregar();
        var retomado=novo.reinos.get(r.id);
        assertEquals(1,retomado.nivel);assertEquals(2,retomado.ampliacaoAlvo);assertEquals(17,retomado.ampliacaoProgresso);
        assertEquals("10,50,20",retomado.cultivoMarinho);assertEquals(3,retomado.objetivosBase.get(r.dono+":pedidos"));
        assertTrue(Ampliacao.iniciar(retomado));assertEquals(0,retomado.estoque.get("madeira"));assertEquals(8,retomado.estoque.get("diamante"));
        Ampliacao.trabalhar(retomado,1000);assertTrue(Ampliacao.concluir(retomado,100));assertEquals(2,retomado.nivel);
    }
}
