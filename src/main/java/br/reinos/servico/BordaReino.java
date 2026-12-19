package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * /reino borda: mostra a borda dos territórios por perto como uma parede de partículas,
 * vista só por quem ligou. O território é um círculo (centro + raio), então a parede segue o arco.
 */
public final class BordaReino implements Listener {
    private final ReinosPlugin p;
    private final Set<UUID> ligados = new HashSet<>();
    private final java.util.Map<UUID, String> dentroDe = new java.util.HashMap<>();
    private final java.util.Map<UUID, Long> entrouEm = new java.util.HashMap<>();
    private long tiques;

    public BordaReino(ReinosPlugin p) { this.p = p; }

    public boolean ligado(Player pl) { return ligados.contains(pl.getUniqueId()); }

    public void comando(Player pl, String[] a) {
        String arg = a.length > 1 ? a[1].toLowerCase(java.util.Locale.ROOT) : "";
        boolean ligar = switch (arg) {
            case "on", "ligar", "sim" -> true;
            case "off", "desligar", "nao", "não" -> false;
            default -> !ligado(pl);
        };
        if (ligar) {
            ligados.add(pl.getUniqueId());
            pl.sendMessage(Component.text("Borda dos reinos visível. Verde: seu reino · Azul: aliado · Amarelo: neutro · Vermelho: inimigo. (/reino borda para esconder)", NamedTextColor.GREEN));
            desenhar(pl);
        } else {
            ligados.remove(pl.getUniqueId());
            pl.sendMessage(Component.text("Borda dos reinos escondida.", NamedTextColor.GRAY));
        }
    }

    /** Chamado a cada 10 ticks pelo agendador. */
    public void tique() {
        tiques++;
        if (ligados.isEmpty()) return;
        for (UUID id : ligados) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline()) desenhar(pl);
        }
    }

    private void desenhar(Player pl) {
        Location l = pl.getLocation();
        World w = l.getWorld();
        if (w == null) return;
        int alcance = Math.max(8, Math.min(64, p.getConfig().getInt("territorio.borda.alcance", 32)));
        int altura = Math.max(1, Math.min(8, p.getConfig().getInt("territorio.borda.altura", 4)));
        double passo = Math.max(0.5, p.getConfig().getDouble("territorio.borda.espacamento", 1.0));
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Dados.Reino dentro = p.reinos.reinoEm(w.getName(), l.getBlockX(), l.getBlockZ());
        double px = l.getX(), pz = l.getZ();
        Dados.Reino maisPerto = null;
        double distBorda = Double.MAX_VALUE;
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.mundo == null || !r.mundo.equals(w.getName())) continue;
            double cx = r.x + 0.5, cz = r.z + 0.5, raio = r.raio() + 0.5;
            double d = Math.hypot(px - cx, pz - cz);
            double ate = Math.abs(d - raio);
            if (ate < distBorda) { distBorda = ate; maisPerto = r; }
            if (ate > alcance) continue;
            Particle.DustOptions cor = new Particle.DustOptions(cor(meu, r), 1.4f);
            // arco do círculo que cai dentro do alcance do jogador
            double angJog = Math.atan2(pz - cz, px - cx);
            double meia;
            if (d < 1e-6) meia = Math.PI;
            else {
                double c = (d * d + raio * raio - (double) alcance * alcance) / (2 * d * raio);
                meia = c <= -1 ? Math.PI : c >= 1 ? 0 : Math.acos(c);
            }
            double dAng = passo / raio;
            int n = (int) Math.ceil(2 * meia / dAng);
            for (int i = 0; i <= n; i++) {
                double ang = angJog - meia + i * dAng;
                double x = cx + Math.cos(ang) * raio, z = cz + Math.sin(ang) * raio;
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
                double chao = w.getHighestBlockYAt(bx, bz) + 1;
                double base = Math.abs(chao - l.getY()) <= 8 ? chao : Math.floor(l.getY());
                for (int k = 0; k < altura; k++)
                    pl.spawnParticle(Particle.DUST, x, base + 0.3 + k, z, 1, 0, 0, 0, 0, cor);
            }
        }
        // não cobre o aviso de entrada (título + combate) logo depois de cruzar a borda
        String idDentro = dentro == null ? "" : dentro.id;
        if (!idDentro.equals(dentroDe.put(pl.getUniqueId(), idDentro))) entrouEm.put(pl.getUniqueId(), System.currentTimeMillis());
        boolean recente = System.currentTimeMillis() - entrouEm.getOrDefault(pl.getUniqueId(), 0L) < 4000;
        if (!recente && maisPerto != null && distBorda <= alcance * 2 && tiques % 2 == 0) {
            String txt = dentro == maisPerto
                ? "Borda de " + maisPerto.nome + " a " + (int) Math.round(distBorda) + " blocos"
                : maisPerto.nome + " começa a " + (int) Math.round(distBorda) + " blocos";
            pl.sendActionBar(Component.text(txt, NamedTextColor.GOLD));
        }
    }

    /** /reino mapa: mapa em texto no chat, como o /f map do Factions. Norte para cima, você no meio. */
    public void mapa(Player pl) {
        Location l = pl.getLocation();
        World w = l.getWorld();
        if (w == null) return;
        int cel = Math.max(2, Math.min(32, p.getConfig().getInt("territorio.mapa.blocos-por-quadrado", 8)));
        int cols = 33, lins = 11;
        int pcx = Math.floorDiv(l.getBlockX(), cel), pcz = Math.floorDiv(l.getBlockZ(), cel);
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        java.util.Map<Dados.Reino, NamedTextColor> vistos = new java.util.LinkedHashMap<>();
        pl.sendMessage(Component.text("—— Mapa dos reinos · " + cel + " blocos por quadrado · Norte ↑ ——", NamedTextColor.GOLD));
        for (int lz = 0; lz < lins; lz++) {
            net.kyori.adventure.text.TextComponent.Builder linha = Component.text();
            StringBuilder trecho = new StringBuilder();
            NamedTextColor corTrecho = null;
            for (int cx = 0; cx < cols; cx++) {
                int gx = pcx + cx - cols / 2, gz = pcz + lz - lins / 2;
                int bx = gx * cel + cel / 2, bz = gz * cel + cel / 2;
                char ch; NamedTextColor c;
                Dados.Reino r = p.reinos.reinoEm(w.getName(), bx, bz);
                Dados.Reino comCentro = null;
                for (Dados.Reino o : p.armazem.reinos.values())
                    if (w.getName().equals(o.mundo) && Math.floorDiv(o.x, cel) == gx && Math.floorDiv(o.z, cel) == gz) { comCentro = o; break; }
                if (gx == pcx && gz == pcz) { ch = 'X'; c = NamedTextColor.WHITE; }
                else if (comCentro != null) { ch = '+'; c = corNome(meu, comCentro); vistos.put(comCentro, c); }
                else if (r != null) { ch = '#'; c = corNome(meu, r); vistos.put(r, c); }
                else { ch = '-'; c = NamedTextColor.DARK_GRAY; }
                if (c != corTrecho && trecho.length() > 0) { linha.append(Component.text(trecho.toString(), corTrecho)); trecho.setLength(0); }
                corTrecho = c; trecho.append(ch);
            }
            if (trecho.length() > 0) linha.append(Component.text(trecho.toString(), corTrecho));
            pl.sendMessage(linha.build());
        }
        net.kyori.adventure.text.TextComponent.Builder leg = Component.text().append(Component.text("X você  + centro  ", NamedTextColor.GRAY));
        if (vistos.isEmpty()) leg.append(Component.text("Nenhum reino por perto.", NamedTextColor.DARK_GRAY));
        for (var e : vistos.entrySet()) leg.append(Component.text("# " + e.getKey().nome + "  ", e.getValue()));
        pl.sendMessage(leg.build());
    }

    private NamedTextColor corNome(Dados.Reino meu, Dados.Reino r) {
        Mundo.Relacao tratado = meu == null ? Mundo.Relacao.NEUTRO : p.armazem.relacao(meu.id, r.id);
        return switch (Fronteiras.relacao(meu == r, p.reinos.aliados(meu, r), tratado)) {
            case "Seu reino" -> NamedTextColor.GREEN;
            case "Aliado" -> NamedTextColor.AQUA;
            case "Inimigo" -> NamedTextColor.RED;
            default -> NamedTextColor.YELLOW;
        };
    }

    private Color cor(Dados.Reino meu, Dados.Reino r) {
        Mundo.Relacao tratado = meu == null ? Mundo.Relacao.NEUTRO : p.armazem.relacao(meu.id, r.id);
        return switch (Fronteiras.relacao(meu == r, p.reinos.aliados(meu, r), tratado)) {
            case "Seu reino" -> Color.fromRGB(80, 230, 90);
            case "Aliado" -> Color.fromRGB(70, 160, 255);
            case "Inimigo" -> Color.fromRGB(235, 50, 45);
            default -> Color.fromRGB(245, 205, 60);
        };
    }

    @EventHandler public void sair(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId(); ligados.remove(id); dentroDe.remove(id); entrouEm.remove(id);
    }
}
