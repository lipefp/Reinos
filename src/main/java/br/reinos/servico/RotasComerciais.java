package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Sistema de Rotas Comerciais & Caravanas entre Reinos de Jogadores (/rotas):
 *  - Dois reinos não inimigos podem abrir uma Rota Comercial (/rotas propor <reino> -> /rotas aceitar <reino>).
 *  - A cada 15 min (com membros online), uma Caravana física (Lhama Mercadora brilhante) parte entre os reinos por 2 min!
 *  - Se a caravana sobreviver à viagem: AMBOS os reinos recebem +120 coroas no tesouro e recursos no Baú de Estoque!
 *  - Reinos EM GUERRA recebem aviso das coordenadas e podem emboscar a caravana para saquear +150 coroas e ouro!
 */
public final class RotasComerciais implements Listener, CommandExecutor, TabCompleter {

    public static final class Rota {
        public final String id;
        public final String reinoA;
        public final String reinoB;
        public long ultimaCaravanaMs;

        public Rota(String id, String reinoA, String reinoB, long ultimaCaravanaMs) {
            this.id = id;
            this.reinoA = reinoA;
            this.reinoB = reinoB;
            this.ultimaCaravanaMs = ultimaCaravanaMs;
        }
    }

    private static final class CaravanaAtiva {
        final Rota rota;
        final UUID entidadeId;
        final long terminaEm;
        CaravanaAtiva(Rota rota, UUID entidadeId, long terminaEm) {
            this.rota = rota;
            this.entidadeId = entidadeId;
            this.terminaEm = terminaEm;
        }
    }

    private static final long INTERVALO_CARAVANA_MS = 15L * 60_000L;
    private static final long DURACAO_VIAGEM_MS = 120_000L;

    private final ReinosPlugin p;
    private final File arquivo;
    public final NamespacedKey kCaravana;
    public final Map<String, Rota> rotas = new LinkedHashMap<>();
    private final Map<String, String> propostas = new HashMap<>(); // destinatarioId -> proponenteId
    private final Map<UUID, CaravanaAtiva> caravanas = new HashMap<>();

    public RotasComerciais(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "rotas.yml");
        this.kCaravana = new NamespacedKey(p, "rota_caravana");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 60L, 40L);
    }

    private static String chaveRota(String a, String b) {
        return a.compareTo(b) < 0 ? a + "__" + b : b + "__" + a;
    }

    private void tique() {
        long agora = System.currentTimeMillis();

        // 1. Conclui caravanas que chegaram com segurança
        Iterator<Map.Entry<UUID, CaravanaAtiva>> it = caravanas.entrySet().iterator();
        while (it.hasNext()) {
            CaravanaAtiva ca = it.next().getValue();
            Entity en = Bukkit.getEntity(ca.entidadeId);
            if (agora >= ca.terminaEm) {
                if (en != null && en.isValid() && !en.isDead()) {
                    en.remove();
                    entregarLucro(ca.rota);
                }
                it.remove();
            } else if (en == null || !en.isValid() || en.isDead()) {
                it.remove();
            }
        }

        // 2. Dispara novas caravanas nas rotas ativas
        for (Rota r : new ArrayList<>(rotas.values())) {
            Dados.Reino ra = p.armazem.reinos.get(r.reinoA);
            Dados.Reino rb = p.armazem.reinos.get(r.reinoB);
            if (ra == null || rb == null || p.diplomacia.relacao(ra, rb) == Mundo.Relacao.GUERRA) {
                rotas.remove(r.id);
                salvar();
                continue;
            }
            if (agora - r.ultimaCaravanaMs < INTERVALO_CARAVANA_MS) continue;
            boolean temOnline = ra.membros.stream().anyMatch(u -> Bukkit.getPlayer(u) != null)
                    || rb.membros.stream().anyMatch(u -> Bukkit.getPlayer(u) != null);
            if (!temOnline) continue;

            r.ultimaCaravanaMs = agora;
            salvar();
            iniciarCaravana(r, ra, rb);
        }
    }

    private void iniciarCaravana(Rota r, Dados.Reino ra, Dados.Reino rb) {
        Location la = p.vida.centro(ra);
        Location lb = p.vida.centro(rb);
        if (la == null || lb == null || !la.getWorld().equals(lb.getWorld())) {
            entregarLucro(r);
            return;
        }
        World w = la.getWorld();
        int mx = (la.getBlockX() + lb.getBlockX()) / 2;
        int mz = (la.getBlockZ() + lb.getBlockZ()) / 2;
        int my = w.getHighestBlockYAt(mx, mz) + 1;
        Location meio = new Location(w, mx + 0.5, Math.max(64, my), mz + 0.5);

        TraderLlama lhama = w.spawn(meio, TraderLlama.class, l -> {
            l.customName(Component.text("🐪 Caravana: " + ra.nome + " ↔ " + rb.nome, NamedTextColor.GOLD));
            l.setCustomNameVisible(true);
            l.setGlowing(true);
            l.setRemoveWhenFarAway(false);
            l.getPersistentDataContainer().set(kCaravana, PersistentDataType.STRING, r.id);
        });
        caravanas.put(lhama.getUniqueId(), new CaravanaAtiva(r, lhama.getUniqueId(), System.currentTimeMillis() + DURACAO_VIAGEM_MS));

        Component aviso = Component.text("🐪 Caravana Comercial " + ra.nome + " ↔ " + rb.nome
                + " em trânsito próximo a [" + mx + ", " + my + ", " + mz + "]! (2 min até entrega)", NamedTextColor.GOLD);
        for (UUID u : ra.membros) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(aviso); }
        for (UUID u : rb.membros) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(aviso); }

        // Avisa reinos em guerra que podem emboscar!
        for (Dados.Reino inim : p.armazem.reinos.values()) {
            if (inim.npc || inim.id.equals(ra.id) || inim.id.equals(rb.id)) continue;
            if (p.diplomacia.relacao(inim, ra) == Mundo.Relacao.GUERRA || p.diplomacia.relacao(inim, rb) == Mundo.Relacao.GUERRA) {
                Component emb = Component.text("⚔ ESPIONAGEM: Caravana inimiga (" + ra.nome + " ↔ " + rb.nome
                        + ") passando por [" + mx + ", " + my + ", " + mz + "]! Embosque em 2 min para saquear!", NamedTextColor.RED);
                for (UUID u : inim.membros) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(emb); }
            }
        }
    }

    private void entregarLucro(Rota r) {
        Dados.Reino ra = p.armazem.reinos.get(r.reinoA);
        Dados.Reino rb = p.armazem.reinos.get(r.reinoB);
        double multEst = p.estacoes != null ? p.estacoes.multComercio() : 1.0;
        int coroas = (int) Math.round(120 * multEst);
        for (Dados.Reino rk : new Dados.Reino[]{ra, rb}) {
            if (rk == null) continue;
            rk.tesouro += coroas;
            if (p.estoqueBau != null && p.estoqueBau.temBau(rk)) {
                p.estoqueBau.depositarItem(rk, new ItemStack(Material.GOLD_INGOT, 4));
                p.estoqueBau.depositarItem(rk, new ItemStack(Material.EMERALD, 3));
            }
            for (UUID u : rk.membros) {
                Player pl = Bukkit.getPlayer(u);
                if (pl != null) {
                    pl.sendMessage(Component.text("🐪 Caravana chegou com sucesso! +" + coroas
                            + " coroas no tesouro e carga no Baú de Estoque!", NamedTextColor.GREEN));
                }
            }
        }
        p.armazem.salvar();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void emboscar(EntityDeathEvent e) {
        CaravanaAtiva ca = caravanas.remove(e.getEntity().getUniqueId());
        if (ca == null) return;
        e.getDrops().clear();
        Player killer = e.getEntity().getKiller();
        if (killer != null) {
            Dados.Jogador j = p.armazem.jogador(killer.getUniqueId(), killer.getName());
            j.coroas += 150;
            p.armazem.salvar();
            e.getEntity().getWorld().dropItemNaturally(e.getEntity().getLocation(), new ItemStack(Material.GOLD_INGOT, 8));
            e.getEntity().getWorld().dropItemNaturally(e.getEntity().getLocation(), new ItemStack(Material.EMERALD, 5));
            Bukkit.broadcast(Component.text("⚔ EMBOSCADA! " + killer.getName()
                    + " saqueou a Caravana Comercial e levou +150 coroas e ouro!", NamedTextColor.RED));
        }
    }

    // ------------------------------------------------------------------ persistência

    private void carregar() {
        rotas.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        ConfigurationSection sec = y.getConfigurationSection("rotas");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            rotas.put(id, new Rota(id, s.getString("a"), s.getString("b"), s.getLong("ultima", 0L)));
        }
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (Rota r : rotas.values()) {
            String k = "rotas." + r.id + ".";
            y.set(k + "a", r.reinoA);
            y.set(k + "b", r.reinoB);
            y.set(k + "ultima", r.ultimaCaravanaMs);
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ comando /rotas

    private Dados.Reino acharReino(String nome) {
        if (nome == null) return null;
        for (Dados.Reino r : p.armazem.reinos.values()) if (r.nome.equalsIgnoreCase(nome)) return r;
        return null;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        if (meu == null) { pl.sendMessage(Component.text("Você precisa de um reino.", NamedTextColor.RED)); return true; }

        if (args.length >= 2 && (args[0].equalsIgnoreCase("abrir") || args[0].equalsIgnoreCase("propor"))) {
            if (!pl.getUniqueId().equals(meu.dono)) { pl.sendMessage(Component.text("Apenas o soberano pode abrir rotas comerciais.", NamedTextColor.RED)); return true; }
            Dados.Reino alvo = acharReino(args[1]);
            if (alvo == null || alvo.npc || alvo.id.equals(meu.id)) { pl.sendMessage(Component.text("Escolha outro reino de jogadores.", NamedTextColor.RED)); return true; }
            if (p.diplomacia.relacao(meu, alvo) == Mundo.Relacao.GUERRA) { pl.sendMessage(Component.text("Não dá para abrir rota em guerra!", NamedTextColor.RED)); return true; }
            String cid = chaveRota(meu.id, alvo.id);
            if (rotas.containsKey(cid)) { pl.sendMessage(Component.text("Essa rota comercial já existe!", NamedTextColor.YELLOW)); return true; }
            propostas.put(alvo.id, meu.id);
            pl.sendMessage(Component.text("🐪 Proposta de Rota Comercial enviada para " + alvo.nome + "!", NamedTextColor.GOLD));
            Player reiAlvo = Bukkit.getPlayer(alvo.dono);
            if (reiAlvo != null) {
                reiAlvo.sendMessage(Component.text("🐪 " + meu.nome + " propôs uma Rota Comercial! Use /rotas aceitar " + meu.nome, NamedTextColor.GOLD));
            }
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("aceitar")) {
            if (!pl.getUniqueId().equals(meu.dono)) { pl.sendMessage(Component.text("Apenas o soberano.", NamedTextColor.RED)); return true; }
            String propId = propostas.remove(meu.id);
            Dados.Reino prop = propId == null ? null : p.armazem.reinos.get(propId);
            if (prop == null) { pl.sendMessage(Component.text("Nenhuma proposta de rota pendente.", NamedTextColor.RED)); return true; }
            String cid = chaveRota(meu.id, prop.id);
            rotas.put(cid, new Rota(cid, meu.id, prop.id, System.currentTimeMillis() - INTERVALO_CARAVANA_MS + 60_000L));
            salvar();
            Bukkit.broadcast(Component.text("🐪 Nova Rota Comercial inaugurada entre " + meu.nome + " e " + prop.nome + "!", NamedTextColor.GOLD));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("encerrar")) {
            if (!pl.getUniqueId().equals(meu.dono)) { pl.sendMessage(Component.text("Apenas o soberano.", NamedTextColor.RED)); return true; }
            Dados.Reino alvo = acharReino(args[1]);
            if (alvo != null && rotas.remove(chaveRota(meu.id, alvo.id)) != null) {
                salvar();
                pl.sendMessage(Component.text("Rota comercial com " + alvo.nome + " encerrada.", NamedTextColor.YELLOW));
            } else pl.sendMessage(Component.text("Rota não encontrada.", NamedTextColor.RED));
            return true;
        }

        pl.sendMessage(Component.text("━━━━ 🐪 Rotas Comerciais de " + meu.nome + " ━━━━", NamedTextColor.GOLD));
        int count = 0;
        for (Rota r : rotas.values()) {
            if (!r.reinoA.equals(meu.id) && !r.reinoB.equals(meu.id)) continue;
            String outroId = r.reinoA.equals(meu.id) ? r.reinoB : r.reinoA;
            Dados.Reino outro = p.armazem.reinos.get(outroId);
            if (outro == null) continue;
            count++;
            pl.sendMessage(Component.text(" • " + meu.nome + " ↔ " + outro.nome + " (+120 coroas e ouro a cada 15 min)", NamedTextColor.YELLOW));
        }
        if (count == 0) pl.sendMessage(Component.text("Nenhuma rota ativa. Use /rotas propor <reino>!", NamedTextColor.GRAY));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (args.length == 1) return List.of("propor", "aceitar", "encerrar");
        if (args.length == 2) return p.armazem.reinos.values().stream().filter(r -> !r.npc).map(r -> r.nome).toList();
        return List.of();
    }
}
