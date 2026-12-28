package br.reinos.regras;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class FormasEfeitoTest {
    static final List<Vector> DIRECOES = List.of(new Vector(1, 0, 0), new Vector(0, 0, -1), new Vector(0.3, -0.8, 0.5), new Vector(0, 1, 0), new Vector(0, -1, 0));

    @Test
    void coneNaoSaiDoAlcanceDoDano() {
        for (Vector d : DIRECOES) {
            for (Vector v : FormasEfeito.cone(d, 0.75, 500, new Random(7))) {
                assertEquals(1.0, v.length(), 1e-9);
                assertTrue(v.dot(d.clone().normalize()) >= 0.75 - 1e-9, d + " -> " + v);
            }
        }
    }

    @Test
    void conePreencheTodosOsLados() {
        List<Vector> l = FormasEfeito.cone(new Vector(1, 0, 0), 0.75, 400, new Random(7));
        assertTrue(l.stream().anyMatch(v -> v.getY() > 0.4) && l.stream().anyMatch(v -> v.getY() < -0.4));
        assertTrue(l.stream().anyMatch(v -> v.getZ() > 0.4) && l.stream().anyMatch(v -> v.getZ() < -0.4));
    }

    @Test
    void anelTemORaioPedidoEFicaNoChao() {
        for (Vector v : FormasEfeito.anel(10, 56, 0.3)) {
            assertEquals(10.0, v.length(), 1e-9);
            assertEquals(0.0, v.getY());
        }
    }

    @Test
    void corteFicaNaFrenteMesmoOlhandoParaBaixo() {
        for (Vector d : DIRECOES) {
            Vector frente = new Vector(d.getX(), 0, d.getZ());
            for (Vector v : FormasEfeito.corte(d, 2.5, 0.4, 22)) {
                assertEquals(2.5, Math.hypot(v.getX(), v.getZ()), 1e-9);
                assertTrue(Math.abs(v.getY()) <= 0.4 + 1e-9);
                if (frente.lengthSquared() > 0) assertTrue(v.dot(frente.clone().normalize()) > 0.8, d + " -> " + v);
            }
        }
    }

    @Test
    void quantidadeDePontosTemLimite() {
        assertEquals(8, FormasEfeito.pontos(0.1, 56));
        assertEquals(40, FormasEfeito.pontos(5, 56));
        assertEquals(56, FormasEfeito.pontos(40, 56));
    }
}
