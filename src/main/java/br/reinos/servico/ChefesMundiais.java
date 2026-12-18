package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Sistema 4 — Chefes Mundiais & Troféus 3D de Sala do Trono.
 *  - 3 Chefes Mundiais épicos:
 *      1) Lorde Vampiro Ancestral (enxame de morcegos, drenagem sanguínea e investida sombria)
 *      2) Leviatã Atlante         (puxão abissal, relâmpagos marinhos e escudo de bolhas)
 *      3) Colosso da Forja        (terremoto vulcânico, chuva de brasa e aura de fogo)
 *  - Surgem automaticamente em eventos globais anunciados no chat OU podem ser invocados num Altar de Invocação
 *    (clique direito com 1 Estrela do Nether ou 4 Diamantes numa Obsidiana Chorona cercada por 4 Blocos de Ouro).
 *  - Dropam: Troféu 3D do Chefe (aceito no Estágio 4 das armas E colocável na Sala do Trono com animação 3D!),
 *    Pedra Rúnica garantida, diamantes, netherite e coroas para todos que participarem!
 */
public final class ChefesMundiais implements Listener, CommandExecutor, TabCompleter {

    public enum TipoChefe {
        LORDE_VAMPIRO("lorde_vampiro", "Lorde Vampiro Ancestral", "🦇", EntityType.WITHER_SKELETON,
                340.0, 11.0, Material.WITHER_SKELETON_SKULL, Material.NETHERITE_SWORD, BossBar.Color.RED,
                "Troféu: Coroa do Lorde Vampiro"),
        LEVIATA_ATLANTE("leviata_atlante", "Leviatã Atlante", "🔱", EntityType.DROWNED,
                380.0, 12.0, Material.HEART_OF_THE_SEA, Material.TRIDENT, BossBar.Color.BLUE,
                "Troféu: Coração do Leviatã"),
        COLOSSO_FORJA("colosso_forja", "Colosso da Forja", "🔥", EntityType.IRON_GOLEM,
                440.0, 13.0, Material.NETHERITE_INGOT, Material.MACE, BossBar.Color.YELLOW,
                "Troféu: Bigorna do Colosso");

        public final String chave;
        public final String nome;
        public final String icone;
        public final EntityType tipoEntidade;
        public final double vida;
        public final double dano;
        public final Material iconeTrofeu;
        public final Material arma;
        public final BossBar.Color corBarra;
        public final String nomeTrofeu;

        TipoChefe(String chave, String nome, String icone, EntityType tipoEntidade, double vida, double dano,
                  Material iconeTrofeu, Material arma, BossBar.Color corBarra, String nomeTrofeu) {
            this.chave = chave;
            this.nome = nome;
            this.icone = icone;
            this.tipoEntidade = tipoEntidade;
            this.vida = vida;
            this.dano = dano;
            this.iconeTrofeu = iconeTrofeu;
            this.arma = arma;
            this.corBarra = corBarra;
            this.nomeTrofeu = nomeTrofeu;
        }

        public static TipoChefe porChave(String s) {
            if (s == null) return null;
            for (TipoChefe t : values()) {
                if (t.chave.equalsIgnoreCase(s) || t.name().equalsIgnoreCase(s)) return t;
            }
            return null;
        }
    }

    private static final class ChefeAtivo {
        final UUID entidadeId;
        final TipoChefe tipo;
        final BossBar barra;
        final Map<UUID, Double> danoPorJogador = new HashMap<>();
        long proximoPoder;
        final long criadoEm = System.currentTimeMillis();

        ChefeAtivo(UUID entidadeId, TipoChefe tipo, BossBar barra) {
            this.entidadeId = entidadeId;
            this.tipo = tipo;
            this.barra = barra;
            this.proximoPoder = System.currentTimeMillis() + 8000L;
        }
    }

    public static final class TrofeuColocado {
        public final String id;
        public final TipoChefe tipo;
        public final String mundo;
        public final int x, y, z;
        public final String conquistador;
        public UUID itemDisplayId;
        public UUID textDisplayId;

        public TrofeuColocado(String id, TipoChefe tipo, String mundo, int x, int y, int z, String conquistador) {
            this.id = id;
            this.tipo = tipo;
            this.mundo = mundo;
            this.x = x;
            this.y = y;
            this.z = z;
            this.conquistador = conquistador;
        }
    }

    private final ReinosPlugin p;
    public final NamespacedKey kChefe;
    public final NamespacedKey kTrofeu;
    private final File arqTrofeus;
    private final Map<UUID, ChefeAtivo> ativos = new HashMap<>();
    public final Map<String, TrofeuColocado> trofeus = new LinkedHashMap<>();
    private long ultimoEventoNatural = System.currentTimeMillis();
    private float anguloTrofeu = 0f;

    public ChefesMundiais(ReinosPlugin p) {
        this.p = p;
        this.kChefe = new NamespacedKey(p, "chefe_mundial");
        this.kTrofeu = new NamespacedKey(p, "trofeu_chefe");
        this.arqTrofeus = new File(p.getDataFolder(), "trofeus.yml");
    }

    public void iniciar() {
        carregarTrofeus();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tiqueChefes, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(p, this::animarTrofeus, 10L, 4L);
    }

    public boolean ehTrofeuChefe(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(kTrofeu, PersistentDataType.STRING);
    }

    public ItemStack criarTrofeu(TipoChefe tipo, String heroi) {
        ItemStack it = new ItemStack(tipo.iconeTrofeu);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text("🏆 " + tipo.nomeTrofeu, NamedTextColor.GOLD));
        List<Component> lore = List.of(
                Component.text("Troféu 3D de Chefe Mundial", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false),
                Component.text("Conquistado por: " + heroi, NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                Component.text("• Clique direito num bloco para exibir na Sala do Trono!", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false),
                Component.text("• Também aceito em /arma melhorar (Estágio 4)!", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
        );
        it.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        it.editMeta(m -> m.getPersistentDataContainer().set(kTrofeu, PersistentDataType.STRING, tipo.chave + "|" + heroi));
        return it;
    }

    public LivingEntity invocar(TipoChefe tipo, Location loc) {
        World w = loc.getWorld();
        if (w == null) return null;
        LivingEntity boss = (LivingEntity) w.spawnEntity(loc, tipo.tipoEntidade);
        boss.customName(Component.text(tipo.icone + " " + tipo.nome, NamedTextColor.DARK_RED, TextDecoration.BOLD));
        boss.setCustomNameVisible(true);
        boss.setRemoveWhenFarAway(false);
        boss.setPersistent(true);
        boss.getPersistentDataContainer().set(kChefe, PersistentDataType.STRING, tipo.chave);

        var maxHp = boss.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(tipo.vida);
        boss.setHealth(tipo.vida);
        var atk = boss.getAttribute(Attribute.ATTACK_DAMAGE);
        if (atk != null) atk.setBaseValue(tipo.dano);
        var scale = boss.getAttribute(Attribute.SCALE);
        if (scale != null) scale.setBaseValue(1.35);
        var kb = boss.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (kb != null) kb.setBaseValue(0.8);

        if (boss.getEquipment() != null) {
            boss.getEquipment().setItemInMainHand(new ItemStack(tipo.arma));
            boss.getEquipment().setItemInMainHandDropChance(0f);
            if (tipo == TipoChefe.LORDE_VAMPIRO) {
                boss.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
                boss.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
                boss.getEquipment().setHelmetDropChance(0f);
                boss.getEquipment().setChestplateDropChance(0f);
            } else if (tipo == TipoChefe.LEVIATA_ATLANTE) {
                boss.getEquipment().setHelmet(new ItemStack(Material.DIAMOND_HELMET));
                boss.getEquipment().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
                boss.getEquipment().setHelmetDropChance(0f);
                boss.getEquipment().setChestplateDropChance(0f);
            }
        }

        BossBar bar = BossBar.bossBar(
                Component.text(tipo.icone + " " + tipo.nome + " (" + (int) tipo.vida + "/" + (int) tipo.vida + ")", NamedTextColor.GOLD),
                1.0f, tipo.corBarra, BossBar.Overlay.NOTCHED_10);
        ativos.put(boss.getUniqueId(), new ChefeAtivo(boss.getUniqueId(), tipo, bar));

        w.strikeLightningEffect(loc);
        w.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 1.5f, 0.8f);
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
        Bukkit.broadcast(Component.text(" ☠ CHEFE MUNDIAL SURGIU: " + tipo.icone + " " + tipo.nome + "!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" Coordenadas: " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                + " (" + w.getName() + ") · Drop: Troféu 3D + Pedra Rúnica + Tesouro!", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
        return boss;
    }

    private void tiqueChefes() {
        long agora = System.currentTimeMillis();

        // Evento natural periódico (padrão a cada 90 minutos com pelo menos 1 jogador online)
        long intervaloMs = Math.max(20, p.getConfig().getInt("chefes.intervalo-minutos", 90)) * 60_000L;
        if (ativos.isEmpty() && !Bukkit.getOnlinePlayers().isEmpty() && agora - ultimoEventoNatural >= intervaloMs) {
            ultimoEventoNatural = agora;
            World w = Bukkit.getWorlds().stream().filter(x -> x.getEnvironment() == World.Environment.NORMAL).findFirst().orElse(null);
            if (w != null) {
                Location sp = w.getSpawnLocation();
                double ang = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
                int dist = ThreadLocalRandom.current().nextInt(450, 850);
                int x = sp.getBlockX() + (int) Math.round(Math.cos(ang) * dist);
                int z = sp.getBlockZ() + (int) Math.round(Math.sin(ang) * dist);
                int y = w.getHighestBlockYAt(x, z) + 1;
                TipoChefe tipo = TipoChefe.values()[ThreadLocalRandom.current().nextInt(TipoChefe.values().length)];
                invocar(tipo, new Location(w, x + 0.5, Math.max(64, y), z + 0.5));
            }
        }

        Iterator<Map.Entry<UUID, ChefeAtivo>> it = ativos.entrySet().iterator();
        while (it.hasNext()) {
            ChefeAtivo ca = it.next().getValue();
            Entity en = Bukkit.getEntity(ca.entidadeId);
            if (!(en instanceof LivingEntity boss) || !boss.isValid() || boss.isDead()) {
                for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(ca.barra);
                it.remove();
                continue;
            }
            // Despawn se ficar > 35 min sem morrer
            if (agora - ca.criadoEm > 35 * 60_000L) {
                for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(ca.barra);
                boss.remove();
                it.remove();
                continue;
            }

            double max = boss.getAttribute(Attribute.MAX_HEALTH) == null ? ca.tipo.vida : boss.getAttribute(Attribute.MAX_HEALTH).getValue();
            float prog = (float) Math.max(0.0, Math.min(1.0, boss.getHealth() / Math.max(1.0, max)));
            ca.barra.progress(prog);
            ca.barra.name(Component.text(ca.tipo.icone + " " + ca.tipo.nome
                    + " (" + (int) Math.ceil(boss.getHealth()) + "/" + (int) max + ")", NamedTextColor.GOLD));

            List<Player> perto = new ArrayList<>();
            for (Player pl : Bukkit.getOnlinePlayers()) {
                if (pl.getWorld().equals(boss.getWorld()) && pl.getLocation().distanceSquared(boss.getLocation()) <= 48 * 48) {
                    pl.showBossBar(ca.barra);
                    if (pl.getGameMode() == GameMode.SURVIVAL && !pl.isDead()
                            && pl.getLocation().distanceSquared(boss.getLocation()) <= 20 * 20) {
                        perto.add(pl);
                    }
                } else {
                    pl.hideBossBar(ca.barra);
                }
            }

            // Habilidades especiais do Chefe a cada 10s
            if (!perto.isEmpty() && agora >= ca.proximoPoder) {
                ca.proximoPoder = agora + 10_000L;
                usarPoderChefe(boss, ca.tipo, perto);
            }
        }
    }

    private void usarPoderChefe(LivingEntity boss, TipoChefe tipo, List<Player> alvos) {
        Location loc = boss.getLocation();
        World w = loc.getWorld();
        switch (tipo) {
            case LORDE_VAMPIRO -> {
                w.spawnParticle(Particle.CRIMSON_SPORE, loc.clone().add(0, 1.2, 0), 40, 2.5, 1.2, 2.5, 0.05);
                w.playSound(loc, Sound.ENTITY_PHANTOM_AMBIENT, 1.2f, 0.6f);
                for (Player pl : alvos) {
                    if (pl.getLocation().distanceSquared(loc) <= 10 * 10) {
                        pl.damage(4.0, boss);
                        pl.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
                        double max = boss.getAttribute(Attribute.MAX_HEALTH).getValue();
                        boss.setHealth(Math.min(max, boss.getHealth() + 6.0));
                    }
                }
                // Investida no alvo mais próximo
                Player alvo = alvos.get(0);
                Vector dash = alvo.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(0.9).setY(0.35);
                boss.setVelocity(dash);
            }
            case LEVIATA_ATLANTE -> {
                w.spawnParticle(Particle.SPLASH, loc.clone().add(0, 1, 0), 60, 3, 1, 3, 0.2);
                w.playSound(loc, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f, 0.9f);
                for (Player pl : alvos) {
                    Vector puxa = loc.toVector().subtract(pl.getLocation().toVector()).normalize().multiply(0.75).setY(0.3);
                    pl.setVelocity(puxa);
                    w.strikeLightningEffect(pl.getLocation());
                    pl.damage(5.0, boss);
                }
            }
            case COLOSSO_FORJA -> {
                w.spawnParticle(Particle.LAVA, loc.clone().add(0, 1, 0), 45, 3, 1, 3, 0.1);
                w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f);
                for (Player pl : alvos) {
                    if (pl.getLocation().distanceSquared(loc) <= 9 * 9) {
                        Vector emp = pl.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(1.15).setY(0.55);
                        pl.setVelocity(emp);
                        pl.setFireTicks(80);
                        pl.damage(6.0, boss);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void danoNoChefe(EntityDamageByEntityEvent e) {
        ChefeAtivo ca = ativos.get(e.getEntity().getUniqueId());
        if (ca == null) return;
        Player atk = e.getDamager() instanceof Player pl ? pl
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl ? pl : null;
        if (atk != null) {
            ca.danoPorJogador.merge(atk.getUniqueId(), e.getFinalDamage(), Double::sum);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void morteChefe(EntityDeathEvent e) {
        ChefeAtivo ca = ativos.remove(e.getEntity().getUniqueId());
        if (ca == null) return;
        for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(ca.barra);
        e.getDrops().clear();
        e.setDroppedExp(250);

        Location loc = e.getEntity().getLocation();
        Player killer = e.getEntity().getKiller();
        UUID topId = ca.danoPorJogador.entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(killer == null ? null : killer.getUniqueId());
        Player heroi = topId == null ? killer : Bukkit.getPlayer(topId);
        String nomeHeroi = heroi != null ? heroi.getName() : "Herói do Reino";

        // Drops épicos garantidos!
        loc.getWorld().dropItemNaturally(loc, criarTrofeu(ca.tipo, nomeHeroi));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(Material.DIAMOND, 10));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(Material.NETHERITE_SCRAP, 2));
        if (p.runas != null) {
            loc.getWorld().dropItemNaturally(loc, p.runas.criarPedraAleatoria());
        }
        if (p.reliquias != null && heroi != null) {
            p.reliquias.tentarConcederLivre(heroi);
        }

        // Recompensa todos os participantes com coroas e XP!
        for (UUID u : ca.danoPorJogador.keySet()) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null) continue;
            Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
            j.coroas += 180;
            pl.sendMessage(Component.text("🏆 Vitória contra " + ca.tipo.nome + "! +180 coroas e XP de aventura!", NamedTextColor.GOLD));
            if (p.aventura != null) p.aventura.atividade(pl, "chefe_" + ca.tipo.chave);
        }
        p.armazem.salvar();
        Bukkit.broadcast(Component.text("🏆 " + nomeHeroi + " e seus aliados derrotaram " + ca.tipo.icone + " "
                + ca.tipo.nome + "! O Troféu 3D foi conquistado!", NamedTextColor.GOLD));
    }

    // ------------------------------------------------------------------ Altar de Invocação & Troféu 3D no Trono

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interagir(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Player pl = e.getPlayer();
        ItemStack mao = pl.getInventory().getItemInMainHand();

        // 1. Retirar Troféu 3D colocado (Shift + Clique Direito no pedestal)
        String keyPos = posKey(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        if (pl.isSneaking() && trofeus.containsKey(keyPos)) {
            TrofeuColocado tr = trofeus.remove(keyPos);
            removerEntidadesTrofeu(tr);
            salvarTrofeus();
            pl.getInventory().addItem(criarTrofeu(tr.tipo, tr.conquistador));
            pl.sendMessage(Component.text("🏆 Troféu recolhido: " + tr.tipo.nomeTrofeu, NamedTextColor.GOLD));
            e.setCancelled(true);
            return;
        }

        // 2. Colocar Troféu 3D na Sala do Trono!
        if (ehTrofeuChefe(mao)) {
            e.setCancelled(true);
            if (trofeus.containsKey(keyPos)) {
                pl.sendMessage(Component.text("Já existe um troféu exibido nesse bloco!", NamedTextColor.RED));
                return;
            }
            String raw = mao.getItemMeta().getPersistentDataContainer().get(kTrofeu, PersistentDataType.STRING);
            String[] parts = raw == null ? new String[0] : raw.split("\\|", 2);
            TipoChefe tipo = TipoChefe.porChave(parts.length > 0 ? parts[0] : "");
            if (tipo == null) return;
            String heroi = parts.length > 1 ? parts[1] : pl.getName();

            TrofeuColocado tr = new TrofeuColocado(keyPos, tipo, b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), heroi);
            trofeus.put(keyPos, tr);
            spawnarEntidadesTrofeu(tr);
            salvarTrofeus();
            mao.setAmount(mao.getAmount() - 1);
            pl.sendMessage(Component.text("🏆 " + tipo.nomeTrofeu + " exibido em 3D! (Agache + clique direito no pedestal para recolher)", NamedTextColor.GOLD));
            pl.playSound(b.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
            return;
        }

        // 3. Altar de Invocação (Obsidiana Chorona cercada por 4 Blocos de Ouro + Estrela do Nether na mão)
        if (b.getType() == Material.CRYING_OBSIDIAN && mao.getType() == Material.NETHER_STAR) {
            if (b.getRelative(1, 0, 0).getType() == Material.GOLD_BLOCK
                    && b.getRelative(-1, 0, 0).getType() == Material.GOLD_BLOCK
                    && b.getRelative(0, 0, 1).getType() == Material.GOLD_BLOCK
                    && b.getRelative(0, 0, -1).getType() == Material.GOLD_BLOCK) {
                e.setCancelled(true);
                mao.setAmount(mao.getAmount() - 1);
                TipoChefe tipo = TipoChefe.values()[ThreadLocalRandom.current().nextInt(TipoChefe.values().length)];
                invocar(tipo, b.getLocation().add(0.5, 1.5, 0.5));
            }
        }
    }

    private static String posKey(String m, int x, int y, int z) { return m + "_" + x + "_" + y + "_" + z; }

    private void spawnarEntidadesTrofeu(TrofeuColocado tr) {
        World w = Bukkit.getWorld(tr.mundo);
        if (w == null || !w.isChunkLoaded(tr.x >> 4, tr.z >> 4)) return;
        Location base = new Location(w, tr.x + 0.5, tr.y + 1.55, tr.z + 0.5);
        ItemDisplay id = w.spawn(base, ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(tr.tipo.iconeTrofeu));
            d.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(), new Vector3f(0.85f, 0.85f, 0.85f), new AxisAngle4f()));
            d.setGlowing(true);
            d.addScoreboardTag("reinos_trofeu_" + tr.id);
        });
        TextDisplay td = w.spawn(base.clone().add(0, 0.75, 0), TextDisplay.class, d -> {
            d.text(Component.text("🏆 " + tr.tipo.nomeTrofeu + "\n", NamedTextColor.GOLD)
                    .append(Component.text("Conquistado por " + tr.conquistador, NamedTextColor.YELLOW)));
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.addScoreboardTag("reinos_trofeu_" + tr.id);
        });
        tr.itemDisplayId = id.getUniqueId();
        tr.textDisplayId = td.getUniqueId();
    }

    private void removerEntidadesTrofeu(TrofeuColocado tr) {
        if (tr.itemDisplayId != null && Bukkit.getEntity(tr.itemDisplayId) != null) Bukkit.getEntity(tr.itemDisplayId).remove();
        if (tr.textDisplayId != null && Bukkit.getEntity(tr.textDisplayId) != null) Bukkit.getEntity(tr.textDisplayId).remove();
        World w = Bukkit.getWorld(tr.mundo);
        if (w != null && w.isChunkLoaded(tr.x >> 4, tr.z >> 4)) {
            for (Entity en : w.getNearbyEntities(new Location(w, tr.x + 0.5, tr.y + 1.5, tr.z + 0.5), 2, 3, 2)) {
                if (en.getScoreboardTags().contains("reinos_trofeu_" + tr.id)) en.remove();
            }
        }
    }

    private void animarTrofeus() {
        anguloTrofeu = (anguloTrofeu + 0.14f) % (float) (Math.PI * 2);
        for (TrofeuColocado tr : trofeus.values()) {
            World w = Bukkit.getWorld(tr.mundo);
            if (w == null || !w.isChunkLoaded(tr.x >> 4, tr.z >> 4)) continue;
            Entity en = tr.itemDisplayId == null ? null : Bukkit.getEntity(tr.itemDisplayId);
            if (!(en instanceof ItemDisplay id) || !id.isValid()) {
                removerEntidadesTrofeu(tr);
                spawnarEntidadesTrofeu(tr);
                continue;
            }
            float bob = (float) Math.sin(anguloTrofeu * 2.0) * 0.10f;
            id.setTransformation(new Transformation(
                    new Vector3f(0, bob, 0),
                    new AxisAngle4f(anguloTrofeu, 0f, 1f, 0f),
                    new Vector3f(0.85f, 0.85f, 0.85f),
                    new AxisAngle4f()));
        }
    }

    // ------------------------------------------------------------------ persistência troféus

    private void carregarTrofeus() {
        trofeus.clear();
        if (!arqTrofeus.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arqTrofeus);
        ConfigurationSection sec = y.getConfigurationSection("trofeus");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            TipoChefe t = TipoChefe.porChave(s.getString("tipo"));
            if (t == null) continue;
            trofeus.put(id, new TrofeuColocado(id, t, s.getString("mundo", "world"),
                    s.getInt("x"), s.getInt("y"), s.getInt("z"), s.getString("conquistador", "Herói")));
        }
    }

    private void salvarTrofeus() {
        YamlConfiguration y = new YamlConfiguration();
        for (TrofeuColocado tr : trofeus.values()) {
            String k = "trofeus." + tr.id + ".";
            y.set(k + "tipo", tr.tipo.chave);
            y.set(k + "mundo", tr.mundo);
            y.set(k + "x", tr.x);
            y.set(k + "y", tr.y);
            y.set(k + "z", tr.z);
            y.set(k + "conquistador", tr.conquistador);
        }
        try { y.save(arqTrofeus); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ comando /chefe

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("gerar")) {
            if (!(s instanceof Player pl) || !pl.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores podem gerar chefes por comando.", NamedTextColor.RED));
                return true;
            }
            TipoChefe tipo = args.length >= 2 ? TipoChefe.porChave(args[1]) : TipoChefe.LORDE_VAMPIRO;
            if (tipo == null) {
                pl.sendMessage(Component.text("Tipos válidos: lorde_vampiro, leviata_atlante, colosso_forja.", NamedTextColor.RED));
                return true;
            }
            invocar(tipo, pl.getLocation().add(pl.getLocation().getDirection().multiply(4)));
            return true;
        }

        s.sendMessage(Component.text("━━━━ ☠ Chefes Mundiais & Troféus 3D ━━━━", NamedTextColor.GOLD));
        if (ativos.isEmpty()) {
            s.sendMessage(Component.text("Nenhum Chefe Mundial vivo no momento.", NamedTextColor.GRAY));
        } else {
            for (ChefeAtivo ca : ativos.values()) {
                Entity e = Bukkit.getEntity(ca.entidadeId);
                if (e != null) {
                    Location l = e.getLocation();
                    s.sendMessage(Component.text(" " + ca.tipo.icone + " " + ca.tipo.nome + " em "
                            + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ(), NamedTextColor.RED));
                }
            }
        }
        s.sendMessage(Component.text("Altar de Invocação: coloque 1 Obsidiana Chorona cercada por 4 Blocos de Ouro em cruz e clique direito com 1 Estrela do Nether!", NamedTextColor.AQUA));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (args.length == 1) return List.of("gerar", "status");
        if (args.length == 2 && args[0].equalsIgnoreCase("gerar")) {
            return Arrays.stream(TipoChefe.values()).map(t -> t.chave).toList();
        }
        return List.of();
    }
}
