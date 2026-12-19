package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Sistema de Mascotes Raciais Companheiros & Mochila (/pet):
 *  - 20 Mascotes exclusivos — 1 para CADA raça, 100% condizente com o tema e a fantasia da raça!
 *  - Nunca morrem de verdade (se caírem, descansam 60s e voltam!), sobem do Nível 1 ao 10 com você,
 *    concedem bônus reais sinérgicos com a raça e liberam uma Mochila Portátil (9 slots -> 18 no Nv. 5!).
 */
public final class Pets implements Listener, CommandExecutor, TabCompleter {

    public enum TipoPet {
        HUMANO(Raca.HUMANO, "Cão de Guarda Real", "🐕", EntityType.WOLF, Material.BONE, 0,
                "+10% XP de aventura e ajuda fiel contra monstros!"),
        ANAO(Raca.ANAO, "Golem da Forja", "🤖", EntityType.IRON_GOLEM, Material.IRON_BLOCK, 0,
                "Pressa I constante e Visão Noturna automática em cavernas (Y < 50)!"),
        GNOMO(Raca.GNOMO, "Lebre das Colinas", "🐇", EntityType.RABBIT, Material.RABBIT_FOOT, 0,
                "Aura de Sorte I e Velocidade I ao minerar e explorar!"),
        ELFO(Raca.ELFO, "Falcão Silvestre", "🦜", EntityType.PARROT, Material.FEATHER, 0,
                "Velocidade I e -25% dano de queda nas florestas e campos!"),
        ELFO_SOMBRIO(Raca.ELFO_SOMBRIO, "Pantera Umbral", "🐈", EntityType.CAT, Material.ENDER_EYE, 0,
                "Visão Noturna e +8% dano à noite ou sob Obelisco do Eclipse!"),
        GOBLIN(Raca.GOBLIN, "Raposa Ladina", "🦊", EntityType.FOX, Material.GOLD_NUGGET, 0,
                "Sorte I e +4 coroas extras em cada monstro abatido!"),
        ORC(Raca.ORC, "Javali de Guerra", "🐗", EntityType.PIG, Material.PORKCHOP, 0,
                "+6% dano corpo a corpo (escala com o nível do pet)!"),
        MEIO_GIGANTE(Raca.MEIO_GIGANTE, "Urso Titânico", "🐻", EntityType.POLAR_BEAR, Material.SNOW_BLOCK, 0,
                "Resistência I em combate e presença imponente ao seu lado!"),
        DRACONIANO(Raca.DRACONIANO, "Dragãozinho de Brasa", "🔥", EntityType.ALLAY, Material.BLAZE_POWDER, 0,
                "Resistência ao Fogo constante e incendeia inimigos próximos!"),
        MORTO_VIVO(Raca.MORTO_VIVO, "Corcel Espectral", "💀", EntityType.SKELETON_HORSE, Material.BONE_BLOCK, 0,
                "Regeneração I à noite/sombra e +6% dano noturno!"),
        TRITAO(Raca.TRITAO, "Axolote Atlante", "🦎", EntityType.AXOLOTL, Material.AXOLOTL_BUCKET, 0,
                "Respiração Aquática e Regeneração I automática na água!"),
        LICANTROPO(Raca.LICANTROPO, "Lobo Alfa Sombrio", "🐺", EntityType.WOLF, Material.MUTTON, 0,
                "Velocidade I à noite e +8% dano sob a lua!"),
        FADA(Raca.FADA, "Abelhinha Feérica", "✨", EntityType.BEE, Material.HONEYCOMB, 0,
                "Queda Lenta automática ao cair e Regeneração leve fora de combate!"),
        MUMIA(Raca.MUMIA, "Camelo das Dunas", "🐪", EntityType.CAMEL, Material.SANDSTONE, 0,
                "Resistência ao Fogo constante e +4 coroas extras ao abater monstros!"),
        VAMPIRO(Raca.VAMPIRO, "Morcego Carmesim", "🦇", EntityType.BAT, Material.REDSTONE, 0,
                "-15% gasto de sangue (inclusive voando!) e roubo de vida (+1 HP / 5s)!"),
        SACI(Raca.SACI, "Arara do Redemoinho", "🦜", EntityType.PARROT, Material.WIND_CHARGE, 0,
                "Velocidade I e Pulo Turbinado I constantes!"),
        ANANSI(Raca.ANANSI, "Aranhinha Tecelã", "🕷", EntityType.CAVE_SPIDER, Material.COBWEB, 0,
                "Inimigos atingidos sofrem Lentidão I e +6% dano em alvos lentos!"),
        KITSUNE(Raca.KITSUNE, "Raposa Espiritual Branca", "🦊", EntityType.FOX, Material.AMETHYST_SHARD, 0,
                "Sorte I, Velocidade I e +10% XP de aventura!"),
        VALHALLA(Raca.VALHALLA, "Corvo de Odin", "🦅", EntityType.PARROT, Material.GOLDEN_SWORD, 0,
                "+6% dano corpo a corpo e Absorção breve ao abater inimigos!"),
        ARBOREO(Raca.ARBOREO, "Broto Farejador", "🌿", EntityType.SNIFFER, Material.OAK_SAPLING, 0,
                "Regeneração I na natureza e afinidade com a flora!");

        public final Raca raca;
        public final String chave;
        public final String nome;
        public final String iconeTxt;
        public final EntityType tipo;
        public final Material icone;
        public final int preco;
        public final String desc;

        TipoPet(Raca raca, String nome, String iconeTxt, EntityType tipo, Material icone, int preco, String desc) {
            this.raca = raca;
            this.chave = raca.chave();
            this.nome = nome;
            this.iconeTxt = iconeTxt;
            this.tipo = tipo;
            this.icone = icone;
            this.preco = preco;
            this.desc = desc;
        }

        public static TipoPet daRaca(Raca r) {
            if (r == null) return null;
            for (TipoPet t : values()) if (t.raca == r) return t;
            return null;
        }

        public static TipoPet porChave(String s) {
            if (s == null) return null;
            for (TipoPet t : values()) if (t.chave.equalsIgnoreCase(s) || t.name().equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    public static final class DadosPet {
        public final EnumSet<TipoPet> desbloqueados = EnumSet.noneOf(TipoPet.class);
        public TipoPet ativo;
        public int xp;
        public ItemStack[] mochila = new ItemStack[18];
        public boolean reembolsoFeito = false;
        public int avisoReembolso = 0;
        public int qtdSalva = 0;
    }

    private static final class HolderMenu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class HolderMochila implements InventoryHolder {
        final UUID dono;
        Inventory inv;
        HolderMochila(UUID dono) { this.dono = dono; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    public final NamespacedKey kPet;
    private final Map<UUID, DadosPet> dados = new HashMap<>();
    private final Map<UUID, UUID> entidadeAtiva = new HashMap<>();
    /** pet -> ItemDisplay com o modelo 3D (reinos:pets/<raça>) que anda no lugar do bicho invisível. */
    private final Map<UUID, UUID> visual = new HashMap<>();
    private final Map<UUID, TipoPet> visualTipo = new HashMap<>();
    private final Map<UUID, double[]> anim = new HashMap<>();   // x, z da última posição e fase da animação
    private final Map<UUID, Long> descansoAte = new HashMap<>();
    private final Map<UUID, Long> cdVampiro = new HashMap<>();

    public Pets(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "pets.yml");
        this.kPet = new NamespacedKey(p, "pet_dono");
    }

    public void iniciar() {
        carregar();
        reembolsarComprasAntigas();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
        Bukkit.getScheduler().runTaskTimer(p, this::moverVisuais, 5L, 2L);
    }

    /** Devolve automaticamente 250 coroas por pet para quem comprou antes de ficarem gratuitos (executa 1 única vez). */
    private void reembolsarComprasAntigas() {
        int totalJogadores = 0;
        for (var e : dados.entrySet()) {
            DadosPet dp = e.getValue();
            if (dp.reembolsoFeito) continue;
            dp.reembolsoFeito = true;
            if (!dp.desbloqueados.isEmpty() || dp.qtdSalva > 0) {
                int qtd = Math.max(dp.desbloqueados.size(), dp.qtdSalva);
                int valor = qtd * 250;
                Dados.Jogador j = p.armazem.jogadores.get(e.getKey());
                if (j != null) {
                    j.coroas += valor;
                    dp.avisoReembolso = valor;
                    totalJogadores++;
                }
            }
        }
        if (totalJogadores > 0) {
            p.armazem.salvar();
            salvar();
            p.getLogger().info("REINOS: Reembolso automático de pets concluído para " + totalJogadores + " jogador(es).");
        } else {
            salvar();
        }
    }

    @EventHandler
    public void entrou(PlayerJoinEvent e) {
        DadosPet dp = dados.get(e.getPlayer().getUniqueId());
        if (dp != null && dp.avisoReembolso > 0) {
            int val = dp.avisoReembolso;
            dp.avisoReembolso = 0;
            salvar();
            Bukkit.getScheduler().runTaskLater(p, () -> {
                if (e.getPlayer().isOnline()) {
                    e.getPlayer().sendMessage(Component.text("💰 Reembolso automático: +" + val
                            + " coroas devolvidas! Agora os Mascotes Raciais em /pet são GRATUITOS!", NamedTextColor.GOLD));
                }
            }, 40L);
        }
    }

    public static int nivelDeXp(int xp) {
        int n = 1;
        while (n < 10 && xp >= n * n * 60) n++;
        return n;
    }

    public DadosPet de(UUID u) {
        return dados.computeIfAbsent(u, k -> new DadosPet());
    }

    public TipoPet petAtivo(Player pl) {
        if (pl == null || !entidadeAtiva.containsKey(pl.getUniqueId())) return null;
        DadosPet dp = dados.get(pl.getUniqueId());
        return dp == null ? null : dp.ativo;
    }

    public double multXpPet(Player pl) {
        TipoPet t = petAtivo(pl);
        return (t == TipoPet.HUMANO || t == TipoPet.KITSUNE) ? 1.10 : 1.0;
    }

    public double multSanguePet(Player pl) {
        return petAtivo(pl) == TipoPet.VAMPIRO ? 0.85 : 1.0;
    }

    private void invocarEntidade(Player dono, TipoPet tipo) {
        dispensarEntidade(dono.getUniqueId());
        DadosPet dp = de(dono.getUniqueId());
        int nv = nivelDeXp(dp.xp);
        Location loc = dono.getLocation().add(1.2, 0.4, 1.2);
        LivingEntity e = (LivingEntity) dono.getWorld().spawnEntity(loc, tipo.tipo);
        e.customName(Component.text(tipo.iconeTxt + " " + tipo.nome + " de " + dono.getName() + " [Nv." + nv + "]", NamedTextColor.GOLD));
        e.setCustomNameVisible(true);
        e.setRemoveWhenFarAway(false);
        e.setPersistent(false);
        e.getPersistentDataContainer().set(kPet, PersistentDataType.STRING, dono.getUniqueId().toString());

        // Aparência temática por raça!
        if (e instanceof Ageable ag && (tipo == TipoPet.MEIO_GIGANTE || tipo == TipoPet.MUMIA
                || tipo == TipoPet.ARBOREO || tipo == TipoPet.MORTO_VIVO)) {
            ag.setBaby();
            ag.setAgeLock(true);
        }
        if (e instanceof Tameable t) {
            t.setOwner(dono);
            t.setTamed(true);
        }
        if (e instanceof Wolf w) {
            w.setCollarColor(tipo == TipoPet.LICANTROPO ? DyeColor.RED : DyeColor.BLUE);
        } else if (e instanceof Cat cat && tipo == TipoPet.ELFO_SOMBRIO) {
            cat.setCatType(Cat.Type.ALL_BLACK);
        } else if (e instanceof Fox fox) {
            fox.setFoxType(tipo == TipoPet.KITSUNE ? Fox.Type.SNOW : Fox.Type.RED);
        } else if (e instanceof Parrot pa) {
            pa.setVariant(tipo == TipoPet.ELFO ? Parrot.Variant.GREEN
                    : (tipo == TipoPet.SACI ? Parrot.Variant.RED : Parrot.Variant.GRAY));
        } else if (e instanceof Axolotl ax) {
            ax.setVariant(Axolotl.Variant.CYAN);
        } else if (e instanceof CaveSpider cs) {
            cs.setTarget(null);
        }

        double esc = switch (tipo) {
            case ANAO -> 0.42;
            case ANANSI -> 0.55;
            case MORTO_VIVO, ARBOREO, MUMIA -> 0.65;
            case VAMPIRO -> 1.15;
            default -> 0.85;
        };
        var sc = e.getAttribute(Attribute.SCALE);
        if (sc != null) sc.setBaseValue(esc);

        entidadeAtiva.put(dono.getUniqueId(), e.getUniqueId());
        criarVisual(e, tipo, dono.getUniqueId());
    }

    // ------------------------------------------------------------------ modelo 3D do pet
    // O bicho do jogo continua fazendo tudo (andar, seguir, voar, hitbox, nome), mas fica invisível.
    // Um ItemDisplay com o modelo reinos:pets/<raça> do pack anda na posição dele e gira com o corpo.
    // config.yml: pets.modelo-3d (liga/desliga) e pets.modelo-giro (se o pet andar de costas, troque 180 por 0).

    /** Tamanho do modelo em blocos (os modelos têm 0,6–0,9 bloco de altura na escala 1). */
    private static float escalaModelo(TipoPet t) {
        return switch (t) {
            case GNOMO, ELFO, SACI, VALHALLA, FADA -> 0.75f;
            case TRITAO, VAMPIRO, GOBLIN, ANANSI -> 0.85f;
            case ORC, LICANTROPO, MORTO_VIVO, ANAO -> 1.1f;
            case MEIO_GIGANTE, MUMIA -> 1.25f;
            default -> 1.0f;
        };
    }

    private void criarVisual(LivingEntity pet, TipoPet tipo, UUID dono) {
        if (!p.getConfig().getBoolean("pets.modelo-3d", true)) return;
        float s = escalaModelo(tipo);
        ItemStack it = new ItemStack(Material.PAPER);
        it.setData(DataComponentTypes.ITEM_MODEL, Key.key("reinos", "pets/" + tipo.name().toLowerCase(Locale.ROOT)));
        Location l = pet.getLocation();
        l.setPitch(0f);
        l.setYaw(l.getYaw() + (float) p.getConfig().getDouble("pets.modelo-giro", 180.0));
        ItemDisplay d = pet.getWorld().spawn(l, ItemDisplay.class, x -> {
            x.setItemStack(it);
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            // o modelo é centrado no meio do bloco do item: sobe meio tamanho para o pé ficar no chão
            x.setTransformation(new Transformation(new Vector3f(0f, 0.5f * s, 0f), new AxisAngle4f(),
                    new Vector3f(s, s, s), new AxisAngle4f()));
            x.setTeleportDuration(2);
            x.setInterpolationDuration(2);
            x.setShadowRadius(0.35f * s);
            x.setShadowStrength(0.6f);
            x.setPersistent(false);
            x.getPersistentDataContainer().set(kPet, PersistentDataType.STRING, dono.toString());
        });
        pet.setInvisible(true);
        pet.setSilent(false);
        visual.put(pet.getUniqueId(), d.getUniqueId());
        visualTipo.put(pet.getUniqueId(), tipo);
    }

    private void removerVisual(UUID petId) {
        UUID vid = visual.remove(petId);
        visualTipo.remove(petId); anim.remove(petId);
        if (vid == null) return;
        Entity v = Bukkit.getEntity(vid);
        if (v != null) v.remove();
    }

    /** A cada 2 ticks o modelo vai para onde o bicho está, virado para onde o corpo dele aponta. */
    private void moverVisuais() {
        if (visual.isEmpty()) return;
        float giro = (float) p.getConfig().getDouble("pets.modelo-giro", 180.0);
        for (Iterator<Map.Entry<UUID, UUID>> itv = visual.entrySet().iterator(); itv.hasNext(); ) {
            Map.Entry<UUID, UUID> en = itv.next();
            Entity pet = Bukkit.getEntity(en.getKey());
            Entity v = Bukkit.getEntity(en.getValue());
            if (pet == null || !pet.isValid() || v == null || !v.isValid()) {
                if (v != null) v.remove();
                itv.remove();
                visualTipo.remove(en.getKey()); anim.remove(en.getKey());
                continue;
            }
            if (v instanceof ItemDisplay d && p.getConfig().getBoolean("pets.animacao", true)) animar(d, pet, visualTipo.get(en.getKey()));
            Location l = pet.getLocation();
            float yaw = pet instanceof LivingEntity le ? le.getBodyYaw() : l.getYaw();
            l.setYaw(yaw + giro);
            l.setPitch(0f);
            if (!v.getWorld().equals(l.getWorld()) || v.getLocation().distanceSquared(l) > 0.0004
                    || Math.abs(v.getLocation().getYaw() - l.getYaw()) > 0.5f) v.teleport(l);
        }
    }

    private static boolean voa(TipoPet t) {
        return t == TipoPet.DRACONIANO || t == TipoPet.ELFO || t == TipoPet.FADA || t == TipoPet.VAMPIRO;
    }

    /**
     * O modelo é uma peça só, então a animação é do corpo inteiro: quem voa flutua e balança;
     * quem anda dá pulinhos e ginga enquanto se mexe e "respira" parado. A interpolação de 2 ticks
     * do ItemDisplay deixa o movimento liso no cliente.
     */
    private void animar(ItemDisplay d, Entity pet, TipoPet tipo) {
        if (tipo == null) return;
        float s = escalaModelo(tipo);
        Location l = pet.getLocation();
        double[] a = anim.computeIfAbsent(pet.getUniqueId(), k -> new double[]{l.getX(), l.getZ(), Math.random() * 6});
        double andou = Math.hypot(l.getX() - a[0], l.getZ() - a[1]);
        a[0] = l.getX(); a[1] = l.getZ();
        boolean andando = andou > 0.03;
        a[2] += voa(tipo) ? (andando ? 0.55 : 0.35) : (andando ? 0.9 : 0.22);
        double f = a[2];
        float dy = 0f, giro = 0f, sx = 1f, sy = 1f;
        if (voa(tipo)) {
            dy = (float) (0.09 * s * Math.sin(f * 0.5) + 0.05 * s);
            giro = (float) Math.toRadians(7 * Math.sin(f * 0.5 + 1.2));
        } else if (andando) {
            dy = (float) (0.07 * s * Math.abs(Math.sin(f)));
            giro = (float) Math.toRadians(5 * Math.sin(f));
        } else {
            sy = (float) (1 + 0.025 * Math.sin(f * 0.6));
            sx = (float) (1 - 0.012 * Math.sin(f * 0.6));
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(2);
        d.setTransformation(new Transformation(new Vector3f(0f, 0.5f * s * sy + dy, 0f), new Quaternionf().rotateZ(giro),
                new Vector3f(s * sx, s * sy, s * sx), new Quaternionf()));
    }

    public void dispensarEntidade(UUID donoId) {
        UUID eid = entidadeAtiva.remove(donoId);
        if (eid != null) {
            removerVisual(eid);
            Entity en = Bukkit.getEntity(eid);
            if (en != null) en.remove();
        }
    }

    private void ganharXp(Player pl, int qtd) {
        DadosPet dp = dados.get(pl.getUniqueId());
        if (dp == null || dp.ativo == null) return;
        int antes = nivelDeXp(dp.xp);
        dp.xp += qtd;
        int depois = nivelDeXp(dp.xp);
        if (depois > antes) {
            pl.sendMessage(Component.text(dp.ativo.iconeTxt + " Seu pet " + dp.ativo.nome
                    + " subiu para o Nível " + depois + "!", NamedTextColor.GOLD));
            if (depois == 5) {
                pl.sendMessage(Component.text("🎒 Mochila do Pet expandida para 18 slots (/pet mochila)!", NamedTextColor.GREEN));
            }
            UUID eid = entidadeAtiva.get(pl.getUniqueId());
            if (eid != null && Bukkit.getEntity(eid) instanceof LivingEntity le) {
                le.customName(Component.text(dp.ativo.iconeTxt + " " + dp.ativo.nome + " de " + pl.getName() + " [Nv." + depois + "]", NamedTextColor.GOLD));
            }
        }
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        for (Player pl : Bukkit.getOnlinePlayers()) {
            DadosPet dp = dados.get(pl.getUniqueId());
            if (dp == null || dp.ativo == null) continue;
            // Mantém o pet sempre alinhado à raça atual do jogador
            Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
            if (j != null && j.raca != null && dp.ativo.raca != j.raca) {
                dispensarEntidade(pl.getUniqueId());
                dp.ativo = null;
                continue;
            }
            if (pl.getGameMode() == GameMode.SPECTATOR || pl.isDead()) {
                dispensarEntidade(pl.getUniqueId());
                continue;
            }
            if (descansoAte.getOrDefault(pl.getUniqueId(), 0L) > agora) continue;

            UUID eid = entidadeAtiva.get(pl.getUniqueId());
            Entity en = eid == null ? null : Bukkit.getEntity(eid);
            if (!(en instanceof LivingEntity pet) || !pet.isValid() || pet.isDead()) {
                invocarEntidade(pl, dp.ativo);
                continue;
            }
            // Segue o dono suavemente
            if (!pet.getWorld().equals(pl.getWorld()) || pet.getLocation().distanceSquared(pl.getLocation()) > 16 * 16) {
                pet.teleport(pl.getLocation().add(1.0, 0.5, 1.0));
            } else if (pet instanceof Mob m && pet.getLocation().distanceSquared(pl.getLocation()) > 10) {
                m.getPathfinder().moveTo(pl.getLocation(), 1.25);
            }

            // Partículas sutis em pets elementais
            if (dp.ativo == TipoPet.DRACONIANO) {
                pet.getWorld().spawnParticle(Particle.FLAME, pet.getLocation().add(0, 0.4, 0), 2, 0.15, 0.15, 0.15, 0.01);
            } else if (dp.ativo == TipoPet.VAMPIRO) {
                pet.getWorld().spawnParticle(Particle.CRIMSON_SPORE, pet.getLocation().add(0, 0.3, 0), 2, 0.15, 0.15, 0.15, 0.01);
            } else if (dp.ativo == TipoPet.FADA) {
                pet.getWorld().spawnParticle(Particle.END_ROD, pet.getLocation().add(0, 0.3, 0), 1, 0.15, 0.15, 0.15, 0.01);
            }

            boolean noite = Racas.noite(pl) || (p.climaLocal != null && p.climaLocal.emNoiteLocal(pl.getLocation()));
            switch (dp.ativo) {
                case ANAO -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, 0, true, false, false));
                    if (pl.getLocation().getBlockY() < 50) pl.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
                }
                case GNOMO -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 80, 0, true, false, false));
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                }
                case ELFO -> pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                case ELFO_SOMBRIO -> pl.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
                case GOBLIN -> pl.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 80, 0, true, false, false));
                case MEIO_GIGANTE -> pl.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0, true, false, false));
                case DRACONIANO -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false, false));
                    for (Entity perto : pet.getNearbyEntities(5, 4, 5)) {
                        if (perto instanceof Monster m && m.getFireTicks() <= 0) { m.setFireTicks(60); break; }
                    }
                }
                case MORTO_VIVO -> {
                    if (noite) pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
                }
                case TRITAO -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 80, 0, true, false, false));
                    if (pl.isInWater()) pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
                }
                case LICANTROPO -> {
                    if (noite) pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                }
                case FADA -> {
                    if (pl.getFallDistance() > 4f) pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false, false));
                    if (p.aventura == null || !p.aventura.emCombate(pl)) pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
                }
                case MUMIA -> pl.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false, false));
                case SACI -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 80, 0, true, false, false));
                }
                case KITSUNE -> {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 80, 0, true, false, false));
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                }
                case ARBOREO -> pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
                default -> {}
            }
        }
    }

    /** Pets NUNCA atacam jogadores (nem mesmo a Aranhinha Tecelã ou o Urso Titânico!). */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void petNaoAtacaJogador(EntityTargetLivingEntityEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(kPet, PersistentDataType.STRING)) return;
        if (e.getTarget() instanceof Player) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void danoComPet(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player pl)) return;
        TipoPet t = petAtivo(pl);
        if (t == null) return;
        int nv = nivelDeXp(de(pl.getUniqueId()).xp);
        double bonusEscala = nv * 0.006;
        boolean noite = Racas.noite(pl) || (p.climaLocal != null && p.climaLocal.emNoiteLocal(pl.getLocation()));

        if (t == TipoPet.ORC || t == TipoPet.VALHALLA) {
            e.setDamage(e.getDamage() * (1.06 + bonusEscala));
        } else if ((t == TipoPet.ELFO_SOMBRIO || t == TipoPet.LICANTROPO || t == TipoPet.MORTO_VIVO) && noite) {
            e.setDamage(e.getDamage() * (1.07 + bonusEscala));
        } else if (t == TipoPet.ANANSI && e.getEntity() instanceof LivingEntity vit) {
            if (vit.hasPotionEffect(PotionEffectType.SLOWNESS)) e.setDamage(e.getDamage() * (1.06 + bonusEscala));
            vit.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 0, true, false, true));
        } else if (t == TipoPet.VAMPIRO) {
            long agora = System.currentTimeMillis();
            if (agora - cdVampiro.getOrDefault(pl.getUniqueId(), 0L) >= 5000L) {
                cdVampiro.put(pl.getUniqueId(), agora);
                var max = pl.getAttribute(Attribute.MAX_HEALTH);
                if (max != null) pl.setHealth(Math.min(max.getValue(), pl.getHealth() + 1.0));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void quedaComPet(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player pl
                && petAtivo(pl) == TipoPet.ELFO) {
            e.setDamage(e.getDamage() * 0.75);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void petNuncaMorre(EntityDamageEvent e) {
        String donoStr = e.getEntity().getPersistentDataContainer().get(kPet, PersistentDataType.STRING);
        if (donoStr == null || !(e.getEntity() instanceof LivingEntity le)) return;
        if (e.getFinalDamage() >= le.getHealth()) {
            e.setCancelled(true);
            try {
                UUID u = UUID.fromString(donoStr);
                dispensarEntidade(u);
                descansoAte.put(u, System.currentTimeMillis() + 60_000L);
                Player pl = Bukkit.getPlayer(u);
                if (pl != null) pl.sendMessage(Component.text("🐾 Seu mascote racial ficou cansado e voltou a descansar (retorna em 60s)!", NamedTextColor.YELLOW));
            } catch (Exception ignored) {}
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void xpAbate(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null || !(e.getEntity() instanceof Monster)) return;
        TipoPet t = petAtivo(killer);
        if (t == null) return;
        ganharXp(killer, 8);
        if (t == TipoPet.GOBLIN || t == TipoPet.MUMIA) {
            Dados.Jogador j = p.armazem.jogador(killer.getUniqueId(), killer.getName());
            j.coroas += 4;
        } else if (t == TipoPet.VALHALLA) {
            killer.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 0, true, false, false));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void xpMinerar(BlockBreakEvent e) {
        if (e.getPlayer().getGameMode() == GameMode.SURVIVAL && e.getBlock().getType().name().endsWith("_ORE")) {
            ganharXp(e.getPlayer(), 4);
        }
    }

    @EventHandler
    public void saiu(PlayerQuitEvent e) {
        dispensarEntidade(e.getPlayer().getUniqueId());
        salvar();
    }

    // ------------------------------------------------------------------ Mochila do Pet & GUI 54 slots /pet

    public void abrirMochila(Player pl) {
        DadosPet dp = de(pl.getUniqueId());
        if (dp.desbloqueados.isEmpty()) {
            pl.sendMessage(Component.text("Adote o mascote da sua raça primeiro em /pet para liberar a Mochila!", NamedTextColor.RED));
            return;
        }
        int slots = nivelDeXp(dp.xp) >= 5 ? 18 : 9;
        HolderMochila h = new HolderMochila(pl.getUniqueId());
        Inventory inv = Bukkit.createInventory(h, slots, Component.text("🎒 Mochila do Pet (" + slots + " slots)"));
        h.inv = inv;
        for (int i = 0; i < slots; i++) {
            if (dp.mochila[i] != null) inv.setItem(i, dp.mochila[i].clone());
        }
        pl.openInventory(inv);
    }

    @EventHandler
    public void fecharMochila(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof HolderMochila h)) return;
        DadosPet dp = de(h.dono);
        int max = Math.min(dp.mochila.length, e.getInventory().getSize());
        for (int i = 0; i < max; i++) {
            ItemStack it = e.getInventory().getItem(i);
            dp.mochila[i] = (it == null || it.getType().isAir()) ? null : it.clone();
        }
        salvar();
    }

    public void abrirMenu(Player pl) {
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        TipoPet meuPet = TipoPet.daRaca(j.raca);
        DadosPet dp = de(pl.getUniqueId());
        int nv = nivelDeXp(dp.xp);

        HolderMenu h = new HolderMenu();
        Inventory inv = Bukkit.createInventory(h, 54, Component.text("Mascotes Raciais · Nv." + nv));
        h.inv = inv;

        // Slot 4: Mascote exclusivo da raça do jogador
        if (meuPet != null) {
            boolean tem = dp.desbloqueados.contains(meuPet);
            boolean ativo = dp.ativo == meuPet;
            List<String> lore = new ArrayList<>();
            lore.add("Raça: " + meuPet.raca.masculino);
            lore.add(meuPet.desc);
            lore.add("");
            if (ativo) lore.add("✔ ATIVO AGORA (clique para guardar)");
            else if (tem) lore.add("▶ Clique para chamar seu mascote!");
            else lore.add("✦ GRATUITO! Clique para adotar agora!");

            ItemStack it = new ItemStack(meuPet.icone);
            it.setData(DataComponentTypes.ITEM_NAME, Component.text("★ SEU MASCOTE: " + meuPet.iconeTxt + " " + meuPet.nome,
                    ativo ? NamedTextColor.GREEN : NamedTextColor.GOLD));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(lore.stream()
                    .map(s -> Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList()));
            it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            inv.setItem(4, it);
        }

        // Slot 8: Mochila do Pet
        ItemStack moc = new ItemStack(Material.CHEST);
        moc.setData(DataComponentTypes.ITEM_NAME, Component.text("🎒 Mochila do Pet", NamedTextColor.AQUA));
        moc.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("Slots: " + (nv >= 5 ? "18" : "9 (18 no Nv. 5!)"), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("▶ Clique para abrir!", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
        )));
        inv.setItem(8, moc);

        // Catálogo dos 20 Mascotes Raciais (slots 19..43)
        int[] slotsCat = {
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                38, 39, 40, 41, 42, 43
        };
        TipoPet[] todos = TipoPet.values();
        for (int i = 0; i < todos.length && i < slotsCat.length; i++) {
            TipoPet t = todos[i];
            boolean ehMeu = t == meuPet;
            boolean tem = dp.desbloqueados.contains(t);
            boolean ativo = dp.ativo == t;
            List<String> lore = new ArrayList<>();
            lore.add("Exclusivo da raça: " + t.raca.masculino);
            lore.add(t.desc);
            lore.add("");
            if (ehMeu) {
                if (ativo) lore.add("✔ ATIVO (clique para guardar)");
                else if (tem) lore.add("▶ Clique para chamar!");
                else lore.add("✦ GRATUITO! Clique para adotar!");
            } else {
                lore.add("🔒 Exclusivo para jogadores da raça " + t.raca.masculino);
            }
            ItemStack it = new ItemStack(t.icone);
            it.setData(DataComponentTypes.ITEM_NAME, Component.text(t.iconeTxt + " " + t.nome,
                    ehMeu ? (ativo ? NamedTextColor.GREEN : NamedTextColor.GOLD) : NamedTextColor.GRAY));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(lore.stream()
                    .map(s -> Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList()));
            if (ativo) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            inv.setItem(slotsCat[i], it);
        }
        pl.openInventory(inv);
    }

    @EventHandler
    public void clicarMenu(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof HolderMenu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        int slot = e.getRawSlot();
        if (slot == 8) { abrirMochila(pl); return; }

        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        TipoPet meuPet = TipoPet.daRaca(j.raca);
        if (meuPet == null) {
            pl.sendMessage(Component.text("Escolha sua raça em /origem primeiro!", NamedTextColor.RED));
            return;
        }
        TipoPet clicado = null;
        if (slot == 4) {
            clicado = meuPet;
        } else {
            int[] slotsCat = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 38, 39, 40, 41, 42, 43};
            for (int i = 0; i < slotsCat.length; i++) if (slotsCat[i] == slot) { clicado = TipoPet.values()[i]; break; }
        }
        if (clicado == null) return;
        if (clicado != meuPet) {
            pl.sendMessage(Component.text("🔒 " + clicado.nome + " é exclusivo da raça " + clicado.raca.masculino
                    + "! Seu mascote racial é: " + meuPet.iconeTxt + " " + meuPet.nome + ".", NamedTextColor.RED));
            return;
        }

        DadosPet dp = de(pl.getUniqueId());
        if (dp.desbloqueados.contains(meuPet)) {
            if (dp.ativo == meuPet) {
                dp.ativo = null;
                dispensarEntidade(pl.getUniqueId());
                pl.sendMessage(Component.text("🐾 " + meuPet.nome + " guardado.", NamedTextColor.YELLOW));
            } else {
                dp.ativo = meuPet;
                invocarEntidade(pl, meuPet);
                pl.sendMessage(Component.text(meuPet.iconeTxt + " " + meuPet.nome + " chamado para sua aventura!", NamedTextColor.GREEN));
            }
            salvar();
            abrirMenu(pl);
            return;
        }
        if (meuPet.preco > 0) {
            if (j.coroas < meuPet.preco) {
                pl.sendMessage(Component.text("Faltam coroas! Precisa de " + meuPet.preco + ".", NamedTextColor.RED));
                return;
            }
            j.coroas -= meuPet.preco;
            p.armazem.salvar();
        }
        dp.reembolsoFeito = true;
        dp.desbloqueados.add(meuPet);
        dp.ativo = meuPet;
        invocarEntidade(pl, meuPet);
        salvar();
        pl.sendMessage(Component.text(meuPet.iconeTxt + " Você adotou seu mascote racial: " + meuPet.nome
                + "! Use /pet mochila para abrir sua mochila portátil!", NamedTextColor.GOLD));
        pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        abrirMenu(pl);
    }

    @EventHandler public void arrastarMenu(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }

    // ------------------------------------------------------------------ persistência

    private void carregar() {
        dados.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        for (String uStr : y.getKeys(false)) {
            try {
                UUID u = UUID.fromString(uStr);
                ConfigurationSection s = y.getConfigurationSection(uStr);
                if (s == null) continue;
                DadosPet dp = new DadosPet();
                dp.xp = s.getInt("xp", 0);
                dp.ativo = TipoPet.porChave(s.getString("ativo"));
                dp.reembolsoFeito = s.getBoolean("reembolsoFeito", false);
                dp.avisoReembolso = s.getInt("avisoReembolso", 0);
                List<String> listaDesb = s.getStringList("desbloqueados");
                dp.qtdSalva = listaDesb.size();
                for (String k : listaDesb) {
                    TipoPet t = TipoPet.porChave(k);
                    if (t != null) dp.desbloqueados.add(t);
                }
                ConfigurationSection ms = s.getConfigurationSection("mochila");
                if (ms != null) {
                    for (String idx : ms.getKeys(false)) {
                        int i = Integer.parseInt(idx);
                        if (i >= 0 && i < dp.mochila.length) dp.mochila[i] = ms.getItemStack(idx);
                    }
                }
                dados.put(u, dp);
            } catch (Exception ignored) {}
        }
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : dados.entrySet()) {
            String k = e.getKey().toString() + ".";
            DadosPet dp = e.getValue();
            y.set(k + "xp", dp.xp);
            y.set(k + "ativo", dp.ativo == null ? null : dp.ativo.chave);
            y.set(k + "reembolsoFeito", dp.reembolsoFeito);
            if (dp.avisoReembolso > 0) y.set(k + "avisoReembolso", dp.avisoReembolso);
            y.set(k + "desbloqueados", dp.desbloqueados.stream().map(t -> t.chave).toList());
            for (int i = 0; i < dp.mochila.length; i++) {
                if (dp.mochila[i] != null) y.set(k + "mochila." + i, dp.mochila[i]);
            }
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        if (args.length >= 1 && args[0].equalsIgnoreCase("mochila")) { abrirMochila(pl); return true; }
        if (args.length >= 1 && args[0].equalsIgnoreCase("guardar")) {
            de(pl.getUniqueId()).ativo = null;
            dispensarEntidade(pl.getUniqueId());
            salvar();
            pl.sendMessage(Component.text("🐾 Mascote guardado.", NamedTextColor.YELLOW));
            return true;
        }
        abrirMenu(pl);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        return args.length == 1 ? List.of("mochila", "guardar") : List.of();
    }
}
