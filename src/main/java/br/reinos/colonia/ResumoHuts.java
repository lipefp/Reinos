package br.reinos.colonia;

import br.reinos.regras.Moradias;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Contas do painel de construções. Só lê o registro: nada aqui grava, cobra ou move itens. */
public final class ResumoHuts {
    public static final int POR_PAGINA = 27;

    public enum Estado { EM_ORDEM, PENDENTE, FORA_DE_ALCANCE }

    public record Situacao(Estado estado, String texto) {}

    /** Leitura do mundo no momento em que a tela abriu. */
    public record Leitura(int depositos, int livres, boolean reinoTemDeposito, boolean aquatico) {}

    private ResumoHuts() {}

    public static Map<Hut.Tipo, Integer> contar(List<Hut> huts) {
        Map<Hut.Tipo, Integer> total = new EnumMap<>(Hut.Tipo.class);
        for (Hut.Tipo tipo : Hut.Tipo.values()) total.put(tipo, 0);
        for (Hut h : huts) total.merge(h.tipo(), 1, Integer::sum);
        return total;
    }

    /** Tipo nulo mostra todas. */
    public static List<Hut> filtrar(List<Hut> huts, Hut.Tipo tipo) {
        return huts.stream().filter(h -> tipo == null || h.tipo() == tipo).toList();
    }

    public static int paginas(int quantidade) {
        return Math.max(1, (quantidade + POR_PAGINA - 1) / POR_PAGINA);
    }

    /** A lista pode encolher com a tela aberta. A página pedida é ajustada à última que existe. */
    public static int ajustarPagina(int pagina, int quantidade) {
        return Math.max(0, Math.min(pagina, paginas(quantidade) - 1));
    }

    public static List<Hut> pagina(List<Hut> huts, int pagina) {
        int inicio = ajustarPagina(pagina, huts.size()) * POR_PAGINA;
        return huts.subList(inicio, Math.min(huts.size(), inicio + POR_PAGINA));
    }

    public static Situacao situacao(Hut h, Leitura l) {
        return switch (h.tipo()) {
            case ARMAZEM -> {
                if (h.inventarios().isEmpty()) yield pendente("Falta vincular um baú");
                if (l.depositos() == 0) yield new Situacao(Estado.FORA_DE_ALCANCE, "Baús fora de alcance ou sem acesso");
                yield l.livres() == 0 ? pendente("Sem espaços vazios") : emOrdem();
            }
            case LENHADOR -> {
                if (l.aquatico()) yield pendente("Tritões mantêm os ofícios aquáticos");
                if (h.trabalhadores().isEmpty()) yield pendente("Falta escolher um cidadão");
                yield l.reinoTemDeposito() ? emOrdem() : pendente("Falta um depósito no reino");
            }
            default -> emOrdem();
        };
    }

    /** Texto do contrato R0.5. Tipo sem ganho definido é dito com clareza, sem prometer nada. */
    public static String beneficio(Hut.Tipo tipo, ProgressoHut.Beneficios b) {
        return switch (tipo) {
            case LENHADOR -> b.reducaoCortePercentual() == 0 ? "Tempo de corte normal"
                : b.reducaoCortePercentual() + "% menos tempo de corte";
            case ARMAZEM -> b.limiteAnexos() == 0 ? "Só baús dentro da área"
                : b.limiteAnexos() == 1 ? "Até 1 baú em anexo" : "Até " + b.limiteAnexos() + " baús em anexo";
            case CONSTRUTOR -> b.reducaoVistoriaPercentual(tipo) == 0 ? "Intervalo normal entre vistorias"
                : b.reducaoVistoriaPercentual(tipo) + "% menos espera após vistoria da equipe";
            default -> "Sem ganho por nível ainda";
        };
    }

    /** O que falta para melhorar. Vazio quando o contrato considera a melhoria disponível. */
    public static List<String> faltas(ProgressoHut.Melhoria m) {
        List<String> faltas = new ArrayList<>();
        if (m.pagamentoPendente()) faltas.add("Há outra melhoria sendo confirmada");
        if (m.nivelReinoAtual() < m.nivelReinoMinimo()) faltas.add("Falta o reino chegar ao nível " + m.nivelReinoMinimo());
        if (m.madeiraDisponivel() < m.custo()) faltas.add("Falta " + m.categoriaCusto() + ": " + (m.custo() - m.madeiraDisponivel()));
        return faltas;
    }

    /** Nome curto do problema e o que fazer. Os motivos vêm da vistoria de moradias. */
    public record Recusa(String problema, String conserto) {}

    public static Recusa recusa(Moradias.Motivo motivo) {
        return switch (motivo) {
            case CAMA_INCOMPLETA -> new Recusa("Cama pela metade", "Recoloque a cama inteira.");
            case SEM_ESPACO -> new Recusa("Sem espaço junto à cama", "Libere um lugar para ficar de pé.");
            case SEM_TETO -> new Recusa("Falta teto", "Cubra o cômodo todo.");
            case ABERTA -> new Recusa("Parede ou piso aberto", "Feche o buraco no contorno.");
            case SEM_ACESSO -> new Recusa("Falta porta com passagem", "Deixe livres os dois lados da porta.");
            case LIMITE -> new Recusa("Cômodo grande demais", "Divida com uma parede e outra porta.");
            case INCOMPLETA -> new Recusa("Área ainda não vistoriada", "Chegue perto e atualize.");
            case FORA_DA_AREA -> new Recusa("Fora do bairro dos cidadãos", "Mude o bairro ou a cama de lugar.");
        };
    }

    /** Uma frase com o próximo passo para a vila crescer. */
    public static String proximoPasso(int moradores, int camas, int limite) {
        if (moradores >= limite) return "Limite do nível atingido. Evolua o reino.";
        if (camas <= moradores) return "Falta cama pronta para o próximo morador.";
        return "Há cama livre. O morador chega aos poucos.";
    }

    private static Situacao pendente(String texto) { return new Situacao(Estado.PENDENTE, texto); }
    private static Situacao emOrdem() { return new Situacao(Estado.EM_ORDEM, "Em ordem"); }
}
