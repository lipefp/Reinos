package br.reinos.regras;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CaminhoAquaticoTest {
    @Test void contornaParedeUsandoSomenteAgua() {
        var a=new CaminhoAquatico.Ponto(0,0,0);var b=new CaminhoAquatico.Ponto(4,0,0);
        java.util.function.Predicate<CaminhoAquatico.Ponto> agua=p->p.y()==0&&p.x()>=0&&p.x()<=4&&Math.abs(p.z())<=2&&!(p.x()==2&&p.z()==0);
        var rota=CaminhoAquatico.buscar(a,b,agua,200);
        assertFalse(rota.isEmpty());assertEquals(b,rota.get(rota.size()-1));
        var anterior=a;for(var p:rota){assertTrue(agua.test(p));assertEquals(1,p.distancia(anterior));anterior=p;}
    }
    @Test void naoCruzaArOuUmaParedeSemSaida() {
        var a=new CaminhoAquatico.Ponto(0,0,0);var b=new CaminhoAquatico.Ponto(2,0,0);
        assertTrue(CaminhoAquatico.buscar(a,b,p->p.equals(a)||p.equals(b),50).isEmpty());
        assertTrue(CaminhoAquatico.buscar(a,b,p->false,50).isEmpty());
    }
}
