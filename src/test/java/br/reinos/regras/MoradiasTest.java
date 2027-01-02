package br.reinos.regras;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.reinos.regras.Moradias.Cama;
import br.reinos.regras.Moradias.Celula;
import br.reinos.regras.Moradias.Motivo;
import br.reinos.regras.Moradias.Ponto;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MoradiasTest {
    private static final Celula AR = new Celula(true, false, false, false);
    private static final Celula PEDRA = new Celula(false, false, true, true);
    private static final Celula CAMA = new Celula(false, false, false, false);
    private static final Celula AGUA = new Celula(false, true, false, false);

    @Test
    void moradiaCompartilhadaContaUmaVezMesmoComDoisLeitos() {
        var casa = new Casa(32);
        casa.comodo(0);
        var a = casa.cama(2, 2);
        var b = casa.cama(4, 3);

        var exame = casa.examinar(false, b, a, a);
        assertEquals(1, exame.residencias());
        assertEquals(List.of(a.cabeceira(), b.cabeceira()), exame.leitos().stream().map(Moradias.Leito::cama).toList());
        assertEquals(0, exame.recusadas().size());
    }

    @Test
    void duasCasasJuntasSaoDistintas() {
        var casa = new Casa(-25);
        casa.comodo(0);
        casa.comodo(6);
        var a = casa.cama(2, 2);
        var b = casa.cama(8, 2);
        assertEquals(2, casa.examinar(false, a, b).residencias());
    }

    @Test
    void justificaCamaIncompletaTetoAbertoEEntradaBloqueada() {
        var casa = new Casa(5);
        casa.comodo(0);
        var cama = casa.cama(2, 2);
        var incompleta = new Cama(cama.cabeceira(), null);
        assertEquals(Motivo.CAMA_INCOMPLETA, casa.examinar(false, incompleta).recusadas().get(cama.cabeceira()));
        casa.mapa.put(cama.cabeceira().somar(0, 2, 0), AR);
        assertEquals(Motivo.SEM_TETO, casa.examinar(false, cama).recusadas().get(cama.cabeceira()));
        casa.mapa.put(cama.cabeceira().somar(0, 2, 0), PEDRA);
        casa.mapa.put(new Ponto(2, 5, -1), PEDRA);
        assertEquals(Motivo.SEM_ACESSO, casa.examinar(false, cama).recusadas().get(cama.cabeceira()));
    }

    @Test
    void distingueDomosSecosDeAguaEPlataformasAbertas() {
        var casa = new Casa(12);
        casa.comodo(0);
        var cama = casa.cama(2, 2);
        assertEquals(1, casa.examinar(true, cama).residencias());
        casa.mapa.put(new Ponto(2, 11, -1), AR);
        casa.mapa.put(new Ponto(2, 12, -1), AGUA);
        casa.mapa.put(new Ponto(2, 13, -1), AGUA);
        assertEquals(1, casa.examinar(true, cama).residencias());
        assertEquals(Motivo.SEM_ACESSO, casa.examinar(false, cama).recusadas().get(cama.cabeceira()));
        casa.mapa.put(new Ponto(0, 12, 2), AR);
        casa.mapa.put(new Ponto(0, 13, 2), AR);
        assertEquals(Motivo.ABERTA, casa.examinar(true, cama).recusadas().get(cama.cabeceira()));
    }

    @Test
    void podeReexaminarAposChunkIndisponivel() {
        var casa = new Casa(20);
        casa.comodo(0);
        var cama = casa.cama(2, 2);
        casa.mapa.put(new Ponto(0, 20, 1), null);
        assertEquals(Motivo.INCOMPLETA, casa.examinar(false, cama).recusadas().get(cama.cabeceira()));
        casa.mapa.put(new Ponto(0, 20, 1), PEDRA);
        assertEquals(1, casa.examinar(false, cama).residencias());
    }

    @Test
    void movelJuntoDaCamaNaoViraAberturaMasBuracoContinuaRecusado() {
        var casa = new Casa(102);
        casa.comodo(0);
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 5; z++) {
                boolean parede = x == 0 || x == 6 || z == 0 || z == 5;
                casa.mapa.put(new Ponto(x, 104, z), parede ? PEDRA : AR);
                casa.mapa.put(new Ponto(x, 105, z), PEDRA);
            }
        }
        var cama = casa.cama(2, 2);
        casa.mapa.put(new Ponto(3, 102, 2), PEDRA);
        assertEquals(Map.of(), casa.examinar(false, cama).recusadas());

        casa.mapa.put(new Ponto(6, 103, 2), AR);
        casa.mapa.put(new Ponto(6, 104, 2), AR);
        assertEquals(Motivo.ABERTA, casa.examinar(false, cama).recusadas().get(cama.cabeceira()));
    }

    @Test
    void apontaOsVaosDaParedeEmVezDoLadoDeFora() {
        var casa = new Casa(64);
        casa.comodo(0);
        var cama = casa.cama(2, 2);
        for (int z : new int[]{2, 4}) {
            casa.mapa.put(new Ponto(6, 64, z), AR);
            casa.mapa.put(new Ponto(6, 65, z), AR);
        }
        var aberta = casa.examinar(false, cama);
        assertEquals(Motivo.ABERTA, aberta.recusadas().get(cama.cabeceira()));
        assertEquals(java.util.Set.of(new Ponto(6, 64, 2), new Ponto(6, 64, 4)),
            java.util.Set.copyOf(aberta.pontos().get(cama.cabeceira())));

        for (int z = 1; z <= 5; z++) casa.mapa.put(new Ponto(7, 63, z), PEDRA);
        var semTeto = casa.examinar(false, cama);
        assertEquals(Motivo.SEM_TETO, semTeto.recusadas().get(cama.cabeceira()));
        assertEquals(6, semTeto.pontos().get(cama.cabeceira()).getFirst().x());
    }

    private static class Casa {
        final int y;
        final Map<Ponto, Celula> mapa = new HashMap<>();
        final Map<Ponto, Ponto> portas = new HashMap<>();

        Casa(int y) { this.y = y; }

        void comodo(int x0) {
            for (int x = x0; x <= x0 + 6; x++) {
                for (int z = 0; z <= 5; z++) {
                    mapa.put(new Ponto(x, y - 1, z), PEDRA);
                    mapa.put(new Ponto(x, y + 2, z), PEDRA);
                    if (x == x0 || x == x0 + 6 || z == 0 || z == 5) {
                        mapa.put(new Ponto(x, y, z), PEDRA);
                        mapa.put(new Ponto(x, y + 1, z), PEDRA);
                    }
                }
            }
            Ponto porta = new Ponto(x0 + 2, y, 0);
            portas.put(porta, porta);
            portas.put(porta.somar(0, 1, 0), porta);
            mapa.put(porta.somar(0, -1, -1), PEDRA);
        }

        Cama cama(int x, int z) {
            Ponto cabeca = new Ponto(x, y, z);
            Ponto pe = cabeca.somar(0, 0, 1);
            mapa.put(cabeca, CAMA);
            mapa.put(pe, CAMA);
            return new Cama(cabeca, pe);
        }

        Moradias.Exame examinar(boolean agua, Cama... camas) {
            return Moradias.vistoriar(List.of(camas), p -> mapa.getOrDefault(p, AR), portas, 2, agua);
        }
    }
}
