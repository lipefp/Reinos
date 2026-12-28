package br.reinos.colonia;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResumoHutsTest {
    private static Hut hut(int i, Hut.Tipo tipo, List<Integer> equipe, List<String> baus) {
        return new Hut("hut-" + i, "reino", "world", tipo, i * 4, 64, 0, 1, Area.entre(i * 4, 64, 0, i * 4 + 2, 70, 2), equipe, baus);
    }

    private static List<Hut> varias(int n) {
        List<Hut> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(hut(i, i % 2 == 0 ? Hut.Tipo.RESIDENCIA : Hut.Tipo.LENHADOR, List.of(), List.of()));
        return l;
    }

    private static ResumoHuts.Estado estado(Hut h, int depositos, int livres, boolean bau, boolean aquatico) {
        return ResumoHuts.situacao(h, new ResumoHuts.Leitura(depositos, livres, bau, aquatico)).estado();
    }

    @Test void contaEFiltraPorTipo() {
        List<Hut> l = varias(5);
        assertEquals(3, ResumoHuts.contar(l).get(Hut.Tipo.RESIDENCIA));
        assertEquals(0, ResumoHuts.contar(l).get(Hut.Tipo.SEDE));
        assertEquals(2, ResumoHuts.filtrar(l, Hut.Tipo.LENHADOR).size());
        assertEquals(l, ResumoHuts.filtrar(l, null));
    }

    @Test void paginaSemPerderNemRepetir() {
        for (int n : new int[]{0, 1, 27, 28, 54, 60}) {
            List<Hut> l = varias(n), vistas = new ArrayList<>();
            for (int i = 0; i < ResumoHuts.paginas(n); i++) vistas.addAll(ResumoHuts.pagina(l, i));
            assertEquals(l, vistas, "quantidade " + n);
        }
    }

    @Test void listaQueEncolheuVoltaParaAUltimaPagina() {
        assertEquals(0, ResumoHuts.ajustarPagina(2, 5));
        assertEquals(0, ResumoHuts.ajustarPagina(-1, 60));
        assertEquals(3, ResumoHuts.pagina(varias(30), 9).size());
    }

    @Test void situacaoSegueOTipo() {
        Hut vazio = hut(1, Hut.Tipo.ARMAZEM, List.of(), List.of()), cheio = hut(1, Hut.Tipo.ARMAZEM, List.of(), List.of("4:64:1"));
        assertEquals(ResumoHuts.Estado.PENDENTE, estado(vazio, 0, 0, false, false));
        assertEquals(ResumoHuts.Estado.FORA_DE_ALCANCE, estado(cheio, 0, 0, true, false));
        assertEquals(ResumoHuts.Estado.PENDENTE, estado(cheio, 1, 0, true, false));
        assertEquals(ResumoHuts.Estado.EM_ORDEM, estado(cheio, 1, 3, true, false));
        Hut so = hut(2, Hut.Tipo.LENHADOR, List.of(), List.of()), equipe = hut(2, Hut.Tipo.LENHADOR, List.of(0), List.of());
        assertEquals(ResumoHuts.Estado.PENDENTE, estado(so, 0, 0, true, false));
        assertEquals(ResumoHuts.Estado.PENDENTE, estado(equipe, 0, 0, false, false));
        assertEquals(ResumoHuts.Estado.PENDENTE, estado(equipe, 0, 0, true, true));
        assertEquals(ResumoHuts.Estado.EM_ORDEM, estado(equipe, 0, 0, true, false));
        assertEquals(ResumoHuts.Estado.EM_ORDEM, estado(hut(3, Hut.Tipo.SEDE, List.of(), List.of()), 0, 0, false, false));
    }

    @Test void textoDosBeneficiosVemDoContrato() {
        assertEquals("Tempo de corte normal", ResumoHuts.beneficio(Hut.Tipo.LENHADOR, ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, 1)));
        assertEquals("20% menos tempo de corte", ResumoHuts.beneficio(Hut.Tipo.LENHADOR, ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, 5)));
        assertEquals("Até 1 baú em anexo", ResumoHuts.beneficio(Hut.Tipo.ARMAZEM, ProgressoHut.Beneficios.de(Hut.Tipo.ARMAZEM, 2)));
        assertEquals("Sem ganho por nível ainda", ResumoHuts.beneficio(Hut.Tipo.SEDE, ProgressoHut.Beneficios.de(Hut.Tipo.SEDE, 3)));
    }

    @Test void faltasConcordamComODisponivelDoContrato() {
        for (int madeira : new int[]{0, 31, 32}) for (int nivel : new int[]{2, 3}) for (boolean pendente : new boolean[]{false, true}) {
            var m = new ProgressoHut.Melhoria(ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, 3), "madeira", 32, madeira, 3, nivel, pendente);
            assertEquals(m.disponivel(), ResumoHuts.faltas(m).isEmpty(), m.toString());
        }
    }

    /** Mesma medida dos outros fundos: largura do baú e última coluna visível, senão o título sai do lugar. */
    @Test void fundoNovoTemAMedidaDoBau() throws Exception {
        var im = javax.imageio.ImageIO.read(new java.io.File("arte/renaissance-a06/fundos/huts_lista.png"));
        assertEquals(176, im.getWidth());
        assertEquals(222, im.getHeight());
        assertEquals(255, im.getRGB(175, 100) >>> 24);
    }

    @Test
    void todaRecusaDeMoradiaDizOProblemaEOConserto() {
        for (var m : br.reinos.regras.Moradias.Motivo.values()) {
            var r = ResumoHuts.recusa(m);
            assertTrue(r.problema().length() <= 30 && r.conserto().length() <= 45 && r.conserto().endsWith("."), m + ": " + r);
        }
    }

    @Test
    void proximoPassoSegueLimiteECamas() {
        assertTrue(ResumoHuts.proximoPasso(6, 9, 6).contains("Evolua"));
        assertTrue(ResumoHuts.proximoPasso(2, 2, 6).contains("Falta cama"));
        assertTrue(ResumoHuts.proximoPasso(2, 3, 6).contains("cama livre"));
    }
}
