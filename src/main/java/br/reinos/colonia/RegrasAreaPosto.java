package br.reinos.colonia;

import java.util.Collection;
import java.util.Objects;

/** Regras espaciais independentes do servidor para áreas dos postos. */
public final class RegrasAreaPosto {
    private RegrasAreaPosto() {}

    public enum Resultado {
        VALIDA, DIMENSOES_INVALIDAS, POSTO_FORA_DA_AREA, SOBREPOE_POSTO
    }

    /**
     * Analisa uma área candidata. Outras áreas devem ser do mesmo mundo e
     * excluir o próprio posto quando a operação for uma edição.
     */
    public static Resultado validar(Area candidata, int postoX, int postoY, int postoZ,
                                    int ladoMaximo, int alturaMaxima,
                                    Collection<Area> outrasAreas) {
        Objects.requireNonNull(candidata, "candidata");
        Objects.requireNonNull(outrasAreas, "outrasAreas");
        if (ladoMaximo < 1 || alturaMaxima < 1 || !candidata.tamanhoValido(ladoMaximo, alturaMaxima)) {
            return Resultado.DIMENSOES_INVALIDAS;
        }
        if (!candidata.contem(postoX, postoY, postoZ)) {
            return Resultado.POSTO_FORA_DA_AREA;
        }
        for (Area outra : outrasAreas) {
            if (candidata.sobrepoe(Objects.requireNonNull(outra, "outra área"))) {
                return Resultado.SOBREPOE_POSTO;
            }
        }
        return Resultado.VALIDA;
    }

    /**
     * Verifica se um bloco está autorizado dentro da área e fora de todas
     * as zonas proibidas. O chamador verifica mundo, território e permissões.
     */
    public static boolean permiteTrabalho(Area area, Collection<Area> proibidas, int x, int y, int z) {
        Objects.requireNonNull(area, "area");
        Objects.requireNonNull(proibidas, "proibidas");
        if (!area.contem(x, y, z)) return false;
        for (Area proibida : proibidas) {
            if (Objects.requireNonNull(proibida, "zona proibida").contem(x, y, z)) return false;
        }
        return true;
    }
}
