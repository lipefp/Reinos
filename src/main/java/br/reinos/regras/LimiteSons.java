package br.reinos.regras;

import java.util.HashMap;
import java.util.Map;

/** Intervalo mínimo entre dois sons com a mesma chave. Sem relógio próprio, para poder testar. */
public final class LimiteSons {
    static final int MAXIMO = 2000;
    private static final long VELHO = 600_000L;
    private final Map<String, Long> ultimos = new HashMap<>();

    public boolean passar(String chave, long agora, long intervalo) {
        if (!livre(chave, agora, intervalo)) return false;
        if (ultimos.size() >= MAXIMO) {
            ultimos.values().removeIf(t -> agora - t > VELHO);
            if (ultimos.size() >= MAXIMO) ultimos.clear();
        }
        ultimos.put(chave, agora);
        return true;
    }

    /** Consulta sem gastar a vez. Relógio que volta no tempo não prende o som. */
    public boolean livre(String chave, long agora, long intervalo) {
        Long antes = ultimos.get(chave);
        return antes == null || agora < antes || agora - antes >= intervalo;
    }

    public int tamanho() { return ultimos.size(); }
}
