package br.reinos.colonia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarcadoresHutsTest {
    @Test
    void identificadoresDoPackSaoEstaveis() {
        assertEquals(List.of("reinos:marcador_sede", "reinos:marcador_residencia", "reinos:marcador_lenhador",
                "reinos:marcador_armazem", "reinos:marcador_construtor"),
            Arrays.stream(Hut.Tipo.values()).map(MarcadoresHuts::receita).map(Object::toString).toList());
    }

    @Test
    void desenhosUsamTabuasEIngredientesIniciais() {
        assertEquals(List.of("PPP/ B ", " P /PSP", "A/P/S", "PPP/PCP/PPP", "SP/PB"),
            Arrays.stream(Hut.Tipo.values()).map(MarcadoresHuts::desenho).map(linhas -> String.join("/", linhas)).toList());
    }
}
