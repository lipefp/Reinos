package br.reinos.regras;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SangueRegrasTest {
    @Test void semDuplicacaoPorDanoExcedenteReservasOuRecipientes(){
        assertEquals(10,SangueRegras.extrair(1000,2,100,100));
        assertEquals(3,SangueRegras.extrair(8,20,3,100));
        assertEquals(5,SangueRegras.extrair(8,20,100,5));
        assertEquals(0,SangueRegras.extrair(0,20,100,25));
        assertEquals(0,SangueRegras.extrair(5,20,0,25));
        assertEquals(0,SangueRegras.extrair(Double.NaN,20,100,25));
        double reserva=100;int total=0;
        for(int i=0;i<100;i++){int extraido=SangueRegras.extrair(1,20,reserva,25);reserva-=extraido;total+=extraido;}
        assertEquals(100,total);assertEquals(0,reserva);
    }
    @Test void fomeOnlineEConsumoAdicionalDiurnoSaoPrevisiveis(){
        assertEquals(100,SangueRegras.consumo(1200,20,false,false),.00001);
        double base=SangueRegras.consumo(1,20,false,false);
        assertEquals(0.20,SangueRegras.consumo(1,20,true,false)-base,.00001);
        assertEquals(0.35,SangueRegras.consumo(1,20,true,true)-base,.00001);
        assertEquals(0,SangueRegras.consumo(0,20,true,true));
        assertEquals(0,SangueRegras.limitar(100-1000));assertEquals(100,SangueRegras.limitar(130));
    }
    @Test void invocadosMortosVivosEConstrutosNaoSaoFontes(){
        for(String tipo:new String[]{"SKELETON","HUSK","DROWNED","ZOMBIE","WITHER","IRON_GOLEM","SNOW_GOLEM","MANNEQUIN"})assertFalse(SangueRegras.fonteValida(tipo,false),tipo);
        assertFalse(SangueRegras.fonteValida("COW",true));
        assertTrue(SangueRegras.fonteValida("COW",false));assertTrue(SangueRegras.fonteValida("PLAYER",false));
    }
}
