import br.reinos.ReinosPlugin;
import br.reinos.colonia.*;
import br.reinos.modelo.Dados;
import java.lang.reflect.Proxy;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Que som sai, para quem e com que intervalo. O jogador é sintético; ouvir de verdade só num cliente. */
public final class SonsHomologacao extends JavaPlugin {
    private ReinosPlugin plugin;
    private World mundo;
    private RegistroHuts registro;

    private final class Ouvinte {
        final UUID id = UUID.randomUUID();
        final List<String> ouviu = new ArrayList<>();
        final Location onde;
        final Player jogador;

        Ouvinte(double x, boolean pack) {
            onde = new Location(mundo, x, 70, 0);
            jogador = (Player)Proxy.newProxyInstance(getClassLoader(), new Class[]{Player.class}, (o, m, a) -> switch (m.getName()) {
                case "getUniqueId" -> id;
                case "getWorld" -> mundo;
                case "getLocation" -> onde;
                case "hasResourcePack" -> pack;
                case "playSound" -> { ouviu.add((a[1] instanceof String s ? s : "jogo") + " " + a[2] + " " + a[3]); yield null; }
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }
    }

    @Override public void onEnable() { Bukkit.getScheduler().runTaskLater(this, () -> executar(this::rodar), 20); }

    private interface Caso { void rodar() throws Exception; }

    private void executar(Caso c) {
        try { c.rodar(); }
        catch (Throwable e) {
            getLogger().log(java.util.logging.Level.SEVERE, "SONS FAIL", e);
            Bukkit.shutdown();
        }
    }

    private static void exigir(boolean ok, String erro) { if (!ok) throw new IllegalStateException(erro); }
    private void ok(String nome) { getLogger().info("SONS PASS " + nome); }

    private void rodar() throws Exception {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        mundo = Bukkit.getWorlds().getFirst();
        SonsReino s = plugin.sons;
        var cfg = plugin.getConfig();
        Ouvinte perto = new Ouvinte(3, true), semPack = new Ouvinte(4, false), longe = new Ouvinte(40, true);
        List<Player> todos = List.of(perto.jogador, semPack.jogador, longe.jogador);
        Location obra = new Location(mundo, 0, 70, 0);
        UUID ana = UUID.randomUUID(), rui = UUID.randomUUID();
        long t = 1_000_000;

        exigir(!s.ligado() && !s.trabalho(ana, "lenhador", obra, Sound.BLOCK_WOOD_HIT, todos, t) && !s.alerta(perto.jogador, t), "deveria nascer desligado");
        s.clique(perto.jogador);
        exigir(perto.ouviu.isEmpty(), "tocou desligado: " + perto.ouviu);
        ok("desligado por padrao, sem som novo");

        cfg.set("interface.sons.ativo", true);
        cfg.set("renaissance.ativo", "sim");
        exigir(s.trabalho(ana, "lenhador", obra, Sound.BLOCK_WOOD_HIT, todos, t), "ligado");
        exigir(perto.ouviu.equals(List.of("reinos_sons:trabalho.lenhador NEUTRAL 0.45")), "com pack: " + perto.ouviu);
        exigir(semPack.ouviu.equals(List.of("jogo NEUTRAL 0.45")) && longe.ouviu.isEmpty(), "sem pack " + semPack.ouviu + ", longe " + longe.ouviu);
        ok("som proprio com pack, som do jogo sem pack, nada para quem esta longe");

        // 60 s de duas pessoas batendo a cada segundo.
        perto.ouviu.clear();
        for (int i = 1; i <= 60; i++) { s.trabalho(ana, "lenhador", obra, null, todos, t + i * 1000L); s.trabalho(rui, "ferreiro", obra, null, todos, t + i * 1000L + 100); }
        exigir(perto.ouviu.size() >= 30 && perto.ouviu.size() <= 42, "em 60 s: " + perto.ouviu.size() + " de 120");
        cfg.set("interface.sons.volume.trabalho", 0);
        perto.ouviu.clear();
        s.trabalho(ana, "lenhador", obra, null, todos, t + 90_000);
        exigir(perto.ouviu.isEmpty(), "volume 0 tocou");
        cfg.set("interface.sons.volume.trabalho", 7.5);
        s.trabalho(ana, "lenhador", obra, null, todos, t + 99_000);
        exigir(perto.ouviu.equals(List.of("reinos_sons:trabalho.lenhador NEUTRAL 1.0")), "volume acima do limite: " + perto.ouviu);
        ok("frequencia e volume seguem a configuracao");

        perto.ouviu.clear();
        for (int i = 0; i < 90; i++) s.alerta(perto.jogador, t + i * 1000L);
        exigir(perto.ouviu.equals(List.of("reinos_sons:alerta HOSTILE 0.6", "reinos_sons:alerta HOSTILE 0.6")), "alerta em 90 s: " + perto.ouviu);
        ok("alerta toca duas vezes em 90 s");

        var campo = plugin.huts.getClass().getDeclaredField("registro");
        campo.setAccessible(true);
        registro = (RegistroHuts)campo.get(plugin.huts);
        var r = new Dados.Reino("teste-sons", "Sons");
        r.nivel = 5; r.mundo = mundo.getName(); r.x = 5000; r.y = 70; r.z = 0; r.ultimaProducao = plugin.armazem.agora();
        plugin.armazem.reinos.put(r.id, r);
        hut("a", 1);
        s.tique();
        exigir(s.ultimaConstrucao().isEmpty(), "primeira leitura anunciou: " + s.ultimaConstrucao());
        hut("b", 1);
        s.tique();
        exigir(s.ultimaConstrucao().equals("registro b"), "registro: " + s.ultimaConstrucao());
        registro.apagar("a");
        hut("a", 2);
        s.tique();
        exigir(s.ultimaConstrucao().equals("melhoria a"), "melhoria: " + s.ultimaConstrucao());
        ok("registro e melhoria reconhecidos, sem tocar na partida");
        Bukkit.shutdown();
    }

    private void hut(String id, int nivel) {
        int x = 5000 + id.charAt(0) * 4;
        registro.registrar(new Hut(id, "teste-sons", mundo.getName(), Hut.Tipo.RESIDENCIA, x, 64, 20, nivel, Area.entre(x, 64, 20, x + 2, 70, 22), List.of(), List.of()));
    }
}
