/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Raider;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Vindicator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.StructureSearchResult;

public final class Vida
implements Listener {
    private final ReinosPlugin p;
    public final NamespacedKey kReino;
    public final NamespacedKey kPapel;
    public final NamespacedKey kIndice;
    public final NamespacedKey kRaid;
    public final NamespacedKey kEspiao;
    private final Random rnd = new Random();
    public final Map<String, Raid> raids = new LinkedHashMap<String, Raid>();
    private static final String[] NOMES = new String[]{"Borin", "Hilde", "Tomas", "Maren", "Gunnar", "Ylva", "Ragnar", "Sigrid", "Olaf", "Ingrid", "Bram", "Lena", "Edric", "Nessa", "Halvar", "Tove", "Ulric", "Wenna", "Joran", "Kaia"};
    private static final Structure[] ALDEIAS = new Structure[]{Structure.VILLAGE_PLAINS, Structure.VILLAGE_TAIGA, Structure.VILLAGE_SAVANNA, Structure.VILLAGE_DESERT, Structure.VILLAGE_SNOWY};

    public Vida(ReinosPlugin p) {
        this.p = p;
        this.kReino = new NamespacedKey(p, "reino");
        this.kPapel = new NamespacedKey(p, "papel");
        this.kIndice = new NamespacedKey(p, "indice");
        this.kRaid = new NamespacedKey(p, "raid");
        this.kEspiao = new NamespacedKey(p, "espiao");
    }

    private static String s(PersistentDataContainer c, NamespacedKey k) {
        return c.get(k, PersistentDataType.STRING);
    }

    public String reinoDe(Entity e) {
        return Vida.s(e.getPersistentDataContainer(), this.kReino);
    }

    public String papel(Entity e) {
        return Vida.s(e.getPersistentDataContainer(), this.kPapel);
    }

    public boolean ehEspiao(Entity e) {
        return e.getPersistentDataContainer().has(this.kEspiao, PersistentDataType.STRING);
    }

    private void marcarEspioes(Dados.Reino r, List<Entity> cid) {
        long t = this.p.armazem.agora();
        List<String> ativos = this.p.armazem.espioesEm(r.id).stream().filter(e -> t >= e.chegou && !e.duplo).map(e -> e.id).toList();
        HashMap<String, Entity> usados = new HashMap<String, Entity>();
        for (Entity e2 : cid) {
            String id = Vida.s(e2.getPersistentDataContainer(), this.kEspiao);
            if (id == null) continue;
            if (ativos.contains(id) && !usados.containsKey(id)) {
                usados.put(id, e2);
                continue;
            }
            e2.getPersistentDataContainer().remove(this.kEspiao);
        }
        for (String id : ativos) {
            Entity e3;
            if (usados.containsKey(id) || cid.isEmpty() || this.ehEspiao(e3 = cid.get(Math.floorMod(id.hashCode(), cid.size())))) continue;
            e3.getPersistentDataContainer().set(this.kEspiao, PersistentDataType.STRING, id);
        }
    }

    public Location centro(Dados.Reino r) {
        World w = r.mundo == null ? null : Bukkit.getWorld(r.mundo);
        return w == null ? null : new Location(w, (double)r.x + 0.5, r.y, (double)r.z + 0.5);
    }

    private boolean carregado(Location c) {
        return c != null && c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4);
    }

    private Location chao(Location c, double raio) {
        for (int tent = 0; tent < 40; ++tent) {
            double r = tent < 20 ? raio : raio * 2.0;
            double ang = this.rnd.nextDouble() * Math.PI * 2.0;
            double d = this.rnd.nextDouble() * r;
            int x = (int)Math.floor(c.getX() + Math.cos(ang) * d);
            int z = (int)Math.floor(c.getZ() + Math.sin(ang) * d);
            Location l = this.seco(c.getWorld(), x, z);
            if (l == null) continue;
            return l;
        }
        for (int k = 1; k <= 32; ++k) {
            for (int dx = -k; dx <= k; ++dx) {
                for (int dz = -k; dz <= k; ++dz) {
                    Location l;
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != k || (l = this.seco(c.getWorld(), c.getBlockX() + dx, c.getBlockZ() + dz)) == null) continue;
                    return l;
                }
            }
        }
        return c.clone().add(0.0, 1.0, 0.0);
    }

    private Location seco(World w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        int y = w.getHighestBlockYAt(x, z);
        Material m = w.getBlockAt(x, y, z).getType();
        if (m == Material.WATER || m == Material.LAVA || m.name().endsWith("LEAVES") || !m.isSolid()) {
            return null;
        }
        return new Location(w, (double)x + 0.5, y + 1, (double)z + 0.5);
    }

    public Raca racaDo(Dados.Reino r) {
        if (r.npc) {
            return r.racaNpc;
        }
        Dados.Jogador d = r.dono == null ? null : this.p.armazem.jogadores.get(r.dono);
        return d == null || d.raca == null ? Raca.HUMANO : d.raca;
    }

    public void escalar(LivingEntity le, double escala) {
        AttributeInstance at = le.getAttribute(Attribute.SCALE);
        if (at == null) {
            return;
        }
        NamespacedKey k = new NamespacedKey(this.p, "raca");
        at.getModifiers().stream().filter(m -> m.getKey().equals(k)).forEach(at::removeModifier);
        if (escala != 1.0) {
            at.addModifier(new AttributeModifier(k, escala - 1.0, AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private static Villager.Profession prof(Regras.Profissao pr) {
        return switch (pr) {
            default -> throw new MatchException(null, null);
            case Regras.Profissao.LENHADOR -> Villager.Profession.FLETCHER;
            case Regras.Profissao.COLETOR -> Villager.Profession.SHEPHERD;
            case Regras.Profissao.FAZENDEIRO -> Villager.Profession.FARMER;
            case Regras.Profissao.CACADOR -> Villager.Profession.LEATHERWORKER;
            case Regras.Profissao.MINERADOR -> Villager.Profession.MASON;
            case Regras.Profissao.FERREIRO -> Villager.Profession.ARMORER;
            case Regras.Profissao.GUARDA -> Villager.Profession.NONE;
        };
    }

    private static Villager.Type tipo(Raca r) {
        return switch (r) {
            case Raca.ANAO, Raca.MEIO_GIGANTE -> Villager.Type.TAIGA;
            case Raca.ELFO, Raca.FADA -> Villager.Type.JUNGLE;
            case Raca.ELFO_SOMBRIO, Raca.MORTO_VIVO -> Villager.Type.SWAMP;
            case Raca.ORC, Raca.GOBLIN -> Villager.Type.SAVANNA;
            case Raca.DRACONIANO -> Villager.Type.DESERT;
            case Raca.TRITAO -> Villager.Type.SNOW;
            default -> Villager.Type.PLAINS;
        };
    }

    public int cidadaosFisicos(Dados.Reino r) {
        int base = Math.min(r.cidadaos(), this.p.getConfig().getInt("cidadaos.fisicos-maximo", 10));
        if (!r.npc && this.p.evolucao != null && this.p.getConfig().getBoolean("cidadaos.exigir-casa", true)) {
            return Math.min(base, this.p.evolucao.casasDetectadas(r));
        }
        return base;
    }

    public List<Entity> entidades(Dados.Reino r, String papel) {
        Location c = this.centro(r);
        if (c == null) {
            return List.of();
        }
        double raio = r.raio() + 48;
        ArrayList<Entity> l = new ArrayList<Entity>();
        for (Entity e : c.getWorld().getNearbyEntities(c, raio, 128.0, raio)) {
            if (!r.id.equals(this.reinoDe(e)) || papel != null && !papel.equals(this.papel(e))) continue;
            l.add(e);
        }
        return l;
    }

    public void sincronizar() {
        for (Dados.Reino r : new ArrayList<Dados.Reino>(this.p.armazem.reinos.values())) {
            Location c = this.centro(r);
            if (!this.carregado(c)) continue;
            int alvo = this.cidadaosFisicos(r);
            ArrayList<Entity> cid = new ArrayList<Entity>();
            ArrayList<Entity> guardas = new ArrayList<Entity>();
            ArrayList<Entity> rei = new ArrayList<Entity>();
            ArrayList<Entity> mercadores = new ArrayList<Entity>();
            for (Entity e : this.entidades(r, null)) {
                String pa = this.papel(e);
                if ("cidadao".equals(pa)) {
                    cid.add(e);
                    continue;
                }
                if ("guarda".equals(pa)) {
                    guardas.add(e);
                    continue;
                }
                if ("mercador".equals(pa)) {
                    mercadores.add(e);
                    continue;
                }
                if (!"rei".equals(pa)) continue;
                rei.add(e);
            }
            int qtdGuardas = 0;
            int qtdCid = 0;
            for (int i = 0; i < alvo; ++i) {
                if (Regras.profissaoDoCidadao(i, r.nivel) == Regras.Profissao.GUARDA) {
                    ++qtdGuardas;
                    continue;
                }
                ++qtdCid;
            }
            int minGuardas = Math.max(0, this.p.getConfig().getInt("cidadaos.guardas-minimo", 2));
            int extrasQuartel = this.p.monumentos != null ? this.p.monumentos.guardasExtras(r) : 0;
            int alvoGuardas = Math.max(qtdGuardas, Math.min(4, minGuardas + Math.max(0, (r.nivel - 1) / 2))) + extrasQuartel;
            // Substitui antigos guardas IronGolem pelos novos villagers guardas da raça
            guardas.removeIf(e -> {
                if (e instanceof IronGolem) {
                    e.remove();
                    return true;
                }
                return false;
            });
            HashSet<Integer> existentes = new HashSet<Integer>();
            for (Entity e : cid) {
                existentes.add(e.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1));
            }
            HashSet<Integer> guardasExist = new HashSet<Integer>();
            for (Entity e : guardas) {
                guardasExist.add(e.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1));
            }
            while (cid.size() > qtdCid) {
                ((Entity)cid.remove(cid.size() - 1)).remove();
            }
            while (guardas.size() > alvoGuardas) {
                ((Entity)guardas.remove(guardas.size() - 1)).remove();
            }
            int criados = cid.size();
            for (int i = 0; i < alvo && criados < qtdCid; ++i) {
                Regras.Profissao pr = Regras.profissaoDoCidadao(i, r.nivel);
                if (pr == Regras.Profissao.GUARDA || existentes.contains(i)) continue;
                this.criarCidadao(r, i, pr, c);
                ++criados;
            }
            int gCriados = guardas.size();
            for (int g = 0; g < alvoGuardas && gCriados < alvoGuardas; ++g) {
                int idxG = 100 + g;
                if (guardasExist.contains(idxG)) continue;
                this.criarGuarda(r, idxG, c);
                ++gCriados;
            }
            if (r.npc && rei.isEmpty()) {
                this.criarRei(r, c);
            }
            if (!r.npc) {
                while (mercadores.size() > 1) {
                    mercadores.remove(mercadores.size() - 1).remove();
                }
                if (mercadores.isEmpty()) {
                    this.criarMercador(r, c);
                }
                this.marcarEspioes(r, cid);
            }
            for (Entity e : this.entidades(r, null)) {
                String pa = this.papel(e);
                if (!(e instanceof Mob)) continue;
                Mob mob = (Mob)e;
                if (!"cidadao".equals(pa) && !"rei".equals(pa) && !"mercador".equals(pa) && !"guarda".equals(pa)) continue;
                this.p.corpos.vestir(mob, r, pa, e.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, 0));
            }
            double lim = r.raio();
            for (Entity e : this.entidades(r, null)) {
                String paMob = this.papel(e);
                if ("raid".equals(paMob) || "mercador".equals(paMob) || "rei".equals(paMob) || !(e instanceof Mob)) continue;
                Mob m = (Mob)e;
                double d = Math.hypot(e.getLocation().getX() - c.getX(), e.getLocation().getZ() - c.getZ());
                if (d > lim + 24.0 || e.isInWater() && !(e instanceof IronGolem) && this.racaDo(r) != Raca.TRITAO) {
                    Location retorno=this.chao(c, lim * 0.4);
                    if(p.rotina!=null)retorno=p.rotina.nascimento(r,retorno);
                    if(retorno!=null)m.teleport(retorno);
                    continue;
                }
                if (!(d > lim)) continue;
                Location retorno=this.chao(c, lim * 0.4);
                if(p.rotina!=null)p.rotina.moverEmObra(r,m,retorno);
                else m.getPathfinder().moveTo(retorno,0.6);
            }
        }
    }

    private void marcar(Entity e, Dados.Reino r, String papel, int indice) {
        PersistentDataContainer pdc = e.getPersistentDataContainer();
        pdc.set(this.kReino, PersistentDataType.STRING, r.id);
        pdc.set(this.kPapel, PersistentDataType.STRING, papel);
        pdc.set(this.kIndice, PersistentDataType.INTEGER, indice);
    }

    private void criarCidadao(Dados.Reino r, int i, Regras.Profissao pr, Location c) {
        Raca raca = this.racaDo(r);
        Location l = this.chao(c, Math.max(4.0, (double)r.raio() * 0.5));
        if (p.rotina != null) l = p.rotina.nascimento(r, l);
        if (l == null) return; // falta habitat adequado; não nascer na superfície ou no sol
        c.getWorld().spawn(l, Villager.class, v -> {
            this.marcar((Entity)v, r, "cidadao", i);
            if(p.rotina!=null)p.rotina.preparar(v,raca);
            v.setProfession(Vida.prof(pr));
            v.setVillagerType(Vida.tipo(raca));
            v.setVillagerLevel(Math.min(5, r.nivel));
            v.setRecipes(List.of());
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.customName(Component.text(NOMES[(i + r.id.hashCode() & Integer.MAX_VALUE) % NOMES.length] + " \u00b7 " + pr.nome(), (TextColor)NamedTextColor.YELLOW));
            v.setCustomNameVisible(true);
            this.escalar((LivingEntity)v, raca.escala);
        });
    }

    private void criarGuarda(Dados.Reino r, int indice, Location c) {
        Raca raca = this.racaDo(r);
        Location nascimento = this.chao(c, Math.max(4.0, (double)r.raio() * 0.45));
        if (raca == Raca.TRITAO && this.p.rotina != null) {
            nascimento = this.p.rotina.localSubmerso(r, c);
        }
        if (nascimento == null) return;
        c.getWorld().spawn(nascimento, Villager.class, g -> {
            this.marcar((Entity)g, r, "guarda", indice);
            if (this.p.rotina != null) this.p.rotina.preparar(g, raca);
            AttributeInstance maxHp = g.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(40.0 + Math.max(0.0, raca.vidaExtra));
                g.setHealth(maxHp.getValue());
            }
            g.setProfession(Villager.Profession.WEAPONSMITH);
            g.setVillagerType(Vida.tipo(raca));
            g.setVillagerLevel(Math.min(5, Math.max(2, r.nivel)));
            g.setRecipes(List.of());
            g.setPersistent(true);
            g.setRemoveWhenFarAway(false);
            String nome = NOMES[(indice + r.id.hashCode() & Integer.MAX_VALUE) % NOMES.length];
            g.customName(Component.text("\u26e8 Guarda \u00b7 " + nome, (TextColor)NamedTextColor.AQUA));
            g.setCustomNameVisible(true);
            if (g.getEquipment() != null) {
                g.getEquipment().setItemInMainHand(new org.bukkit.inventory.ItemStack(r.nivel >= 4 ? Material.DIAMOND_SWORD : Material.IRON_SWORD));
            }
            this.escalar((LivingEntity)g, raca.escala);
        });
    }

    private void criarRei(Dados.Reino r, Location c) {
        c.getWorld().spawn(c.clone().add(0.0, 1.0, 0.0), Villager.class, v -> {
            this.marcar((Entity)v, r, "rei", -1);
            v.setProfession(Villager.Profession.CLERIC);
            v.setVillagerType(Vida.tipo(r.racaNpc));
            v.setVillagerLevel(5);
            v.setRecipes(List.of());
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setAI(false);
            v.setInvulnerable(true);
            v.customName(Component.text("\u2654 " + this.p.diplomacia.titulo(r) + " de " + r.nome, (TextColor)NamedTextColor.GOLD));
            v.setCustomNameVisible(true);
            this.escalar((LivingEntity)v, r.racaNpc.escala);
        });
    }

    private Location localMercador(Dados.Reino r, Location c) {
        if (r.mercadorPos != null && !r.mercadorPos.isBlank()) {
            try {
                String[] parts = r.mercadorPos.split(",");
                if (parts.length >= 3) {
                    return new Location(c.getWorld(), Double.parseDouble(parts[0]) + 0.5, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]) + 0.5);
                }
            } catch (RuntimeException ignored) {}
        }
        Raca raca = this.racaDo(r);
        if (raca == Raca.TRITAO && this.p.rotina != null) {
            Location sub = this.p.rotina.localSubmerso(r, c);
            if (sub != null) return sub;
        }
        Location l = this.seco(c.getWorld(), c.getBlockX() + 2, c.getBlockZ() + 2);
        return l != null ? l : c.clone().add(0.0, 1.0, 0.0);
    }

    private void criarMercador(Dados.Reino r, Location c) {
        Raca raca = this.racaDo(r);
        Location l = this.localMercador(r, c);
        if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return;
        c.getWorld().spawn(l, Villager.class, v -> {
            this.marcar((Entity)v, r, "mercador", 99);
            v.setProfession(Villager.Profession.CARTOGRAPHER);
            v.setVillagerType(Vida.tipo(raca));
            v.setVillagerLevel(5);
            v.setRecipes(List.of());
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setAI(false);
            v.setInvulnerable(true);
            v.customName(Component.text("\u2696 Mercador de " + r.nome, (TextColor)NamedTextColor.GOLD));
            v.setCustomNameVisible(true);
            this.escalar((LivingEntity)v, raca.escala);
        });
    }

    /** Move ou invoca o Mercador da Vila exatamente no ponto escolhido pelo soberano. */
    public void posicionarMercador(Dados.Reino r, Location l) {
        r.mercadorPos = l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ();
        List<Entity> existentes = this.entidades(r, "mercador");
        Location destino = new Location(l.getWorld(), l.getBlockX() + 0.5, l.getBlockY(), l.getBlockZ() + 0.5, l.getYaw(), 0f);
        if (existentes.isEmpty()) {
            this.criarMercador(r, this.centro(r));
        } else {
            for (int i = 1; i < existentes.size(); i++) existentes.get(i).remove();
            existentes.get(0).teleport(destino);
        }
        this.p.armazem.salvar();
    }

    public int passear() {
        int movidos = 0;
        if (this.p.rotina != null && this.p.rotina.ativa()) {
            return 0;   // a Rotina decide para onde cada morador vai
        }
        for (Dados.Reino r : this.p.armazem.reinos.values()) {
            Location c = this.centro(r);
            if (!this.carregado(c)) continue;
            if (racaDo(r) == Raca.TRITAO || HabitatCidadao.temeSol(racaDo(r)) && HabitatCidadao.diaSolar(c.getWorld())) continue;
            double raio = Math.max(5.0, (double)r.raio() * 0.6);
            for (Entity e : this.entidades(r, "cidadao")) {
                Villager v;
                if (!(e instanceof Villager) || (v = (Villager)e).isSleeping() || this.rnd.nextDouble() > 0.5 || this.p.construtor.ocupadoEmObra(v.getUniqueId()) || this.p.trabalho.ocupado(v.getUniqueId()) || !v.getPathfinder().moveTo(this.chao(c, raio), 0.55)) continue;
                ++movidos;
            }
        }
        return movidos;
    }

    private static Raca racaDaAldeia(Structure s) {
        if (s == Structure.VILLAGE_TAIGA) {
            return Raca.ANAO;
        }
        if (s == Structure.VILLAGE_SAVANNA) {
            return Raca.ORC;
        }
        if (s == Structure.VILLAGE_DESERT) {
            return Raca.DRACONIANO;
        }
        if (s == Structure.VILLAGE_SNOWY) {
            return Raca.ELFO;
        }
        return Raca.HUMANO;
    }

    public void garantirNpcs(World w, Consumer<Dados.Reino> aoCriar) {
        this.proximoNpc(w, this.p.diplomacia.npcs().size(), 0, 0, aoCriar);
    }

    private void proximoNpc(World w, int i, int tentativas, int extra, Consumer<Dados.Reino> aoCriar) {
        int quer = this.p.getConfig().getInt("npc.quantidade", 4);
        if (this.p.diplomacia.npcs().size() >= quer || tentativas > quer * 10) {
            if (this.p.diplomacia.npcs().size() < quer) {
                this.p.getLogger().warning("S\u00f3 foi poss\u00edvel criar " + this.p.diplomacia.npcs().size() + " reinos NPC.");
            }
            return;
        }
        int dist = this.p.getConfig().getInt("npc.distancia", 700);
        Mundo.Personalidade[] ordem = new Mundo.Personalidade[]{Mundo.Personalidade.MERCADOR, Mundo.Personalidade.EXPANSIONISTA, Mundo.Personalidade.BARBARO, Mundo.Personalidade.MISTICO};
        double ang = Math.PI * 2 * (double)i / (double)quer + 0.3;
        Location alvo = w.getSpawnLocation().clone().add(Math.cos(ang) * (double)(dist + extra), 0.0, Math.sin(ang) * (double)(dist + extra));
        StructureSearchResult melhor = null;
        Structure tipo = null;
        for (Structure st : ALDEIAS) {
            StructureSearchResult res = w.locateNearestStructure(alvo, st, 12, false);
            if (res == null || melhor != null && !(res.getLocation().distanceSquared(alvo) < melhor.getLocation().distanceSquared(alvo))) continue;
            melhor = res;
            tipo = st;
        }
        if (melhor != null && melhor.getLocation().distance(alvo) > (double)dist * 0.6) {
            melhor = null;
        }
        if (melhor != null) {
            for (Dados.Reino o : this.p.armazem.reinos.values()) {
                if (o.mundo == null || !o.mundo.equals(w.getName()) || !(Math.hypot((double)o.x - melhor.getLocation().getX(), (double)o.z - melhor.getLocation().getZ()) < 200.0)) continue;
                melhor = null;
                break;
            }
        }
        if (melhor == null) {
            tipo = null;
        }
        Location loc = melhor != null ? melhor.getLocation() : this.terraFirme(alvo);
        for (Dados.Reino o : this.p.armazem.reinos.values()) {
            if (o.mundo == null || !o.mundo.equals(w.getName()) || !(Math.hypot((double)o.x - loc.getX(), (double)o.z - loc.getZ()) < 250.0)) continue;
            Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.proximoNpc(w, i + 1, tentativas + 1, 0, aoCriar), 5L);
            return;
        }
        Structure tipoF = tipo;
        boolean achou = melhor != null;
        ((CompletableFuture)w.getChunkAtAsync(loc.getBlockX() >> 4, loc.getBlockZ() >> 4, true).thenAccept(ch -> {
            int bx = -1;
            int bz = -1;
            int by = 0;
            double md = Double.MAX_VALUE;
            for (int dx = 0; dx < 16; ++dx) {
                for (int dz = 0; dz < 16; ++dz) {
                    double d;
                    int z;
                    int yy;
                    int x = (ch.getX() << 4) + dx;
                    Material m = w.getBlockAt(x, yy = w.getHighestBlockYAt(x, z = (ch.getZ() << 4) + dz), z).getType();
                    if (m == Material.WATER || m == Material.LAVA || m.name().contains("ICE") || m.name().endsWith("LEAVES") || m == Material.BUBBLE_COLUMN || !((d = Math.hypot((double)x - loc.getX(), (double)z - loc.getZ())) < md)) continue;
                    md = d;
                    bx = x;
                    bz = z;
                    by = yy;
                }
            }
            if (md == Double.MAX_VALUE) {
                Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.proximoNpc(w, i, tentativas + 1, extra + 96, aoCriar), 5L);
                return;
            }
            int y = by;
            loc.setX(bx);
            loc.setZ(bz);
            Raca raca = this.racaVariada(tipoF == null ? Raca.HUMANO : Vida.racaDaAldeia(tipoF));
            HashSet<Mundo.Personalidade> usadas = new HashSet<Mundo.Personalidade>();
            for (Dados.Reino o : this.p.diplomacia.npcs()) {
                usadas.add(o.personalidade);
            }
            Mundo.Personalidade pers = ordem[this.p.diplomacia.npcs().size() % ordem.length];
            for (Mundo.Personalidade cand : ordem) {
                if (usadas.contains((Object)cand)) continue;
                pers = cand;
                break;
            }
            Dados.Reino r = this.p.diplomacia.criarNpc(this.p.diplomacia.nomeLivre(i), raca, pers, w.getName(), loc.getBlockX(), y, loc.getBlockZ());
            r.aldeiaReal = achou;
            if (!achou) {
                r.ambienteBase=AmbienteBase.detectar(loc.getBlock().getBiome().getKey().toString());
                this.p.construtor.construir(r, () -> this.p.getLogger().info("Aldeia de " + r.nome + " constru\u00edda (" + r.casasConstruidas + " casas)."));
            }
            this.p.getLogger().info("Reino NPC " + r.nome + " (" + raca.masculino + ", " + r.personalidade.nome + ") em " + r.x + "," + r.y + "," + r.z + (String)(achou ? " - aldeia " + tipoF.getKey().getKey() : " - sem aldeia por perto"));
            this.p.armazem.salvar();
            if (aoCriar != null) {
                aoCriar.accept(r);
            }
            Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.proximoNpc(w, i + 1, tentativas + 1, 0, aoCriar), 20L);
        })).exceptionally(ex -> {
            this.p.getLogger().log(Level.SEVERE, "Falha ao criar reino NPC", (Throwable)ex);
            return null;
        });
    }

    private Location terraFirme(Location c) {
        World w = c.getWorld();
        for (int raio = 0; raio <= 640; raio += 32) {
            int passos = raio == 0 ? 1 : Math.max(8, raio / 16);
            for (int k = 0; k < passos; ++k) {
                int z;
                double ang = Math.PI * 2 * (double)k / (double)passos;
                int x = (int)(c.getX() + Math.cos(ang) * (double)raio);
                String b = w.getComputedBiome(x, 64, z = (int)(c.getZ() + Math.sin(ang) * (double)raio)).getKey().getKey();
                if (b.contains("ocean") || b.contains("river") || b.contains("beach") || b.contains("swamp")) continue;
                return new Location(w, x, 64.0, z);
            }
        }
        return c;
    }

    private Raca racaVariada(Raca preferida) {
        HashSet<Raca> usadas = new HashSet<Raca>();
        for (Dados.Reino o : this.p.diplomacia.npcs()) {
            usadas.add(o.racaNpc);
        }
        if (!usadas.contains((Object)preferida)) {
            return preferida;
        }
        for (Raca r : new Raca[]{Raca.ANAO, Raca.ORC, Raca.ELFO, Raca.GOBLIN, Raca.DRACONIANO, Raca.HUMANO, Raca.TRITAO, Raca.ELFO_SOMBRIO, Raca.MORTO_VIVO}) {
            if (usadas.contains((Object)r)) continue;
            return r;
        }
        return preferida;
    }

    public String iniciarRaid(Dados.Reino npc, Dados.Reino alvo) {
        Location c = this.centro(alvo);
        if (!this.carregado(c)) {
            return null;
        }
        String id = npc.id + "->" + alvo.id + "@" + System.currentTimeMillis();
        Raid raid = new Raid(id, npc.id, alvo.id, System.currentTimeMillis());
        double lim = alvo.raio();
        Location cn = this.centro(npc);
        double ang = cn == null ? this.rnd.nextDouble() * Math.PI * 2.0 : Math.atan2(cn.getZ() - c.getZ(), cn.getX() - c.getX());
        Location borda = c.clone().add(Math.cos(ang) * lim, 0.0, Math.sin(ang) * lim);
        borda.setY(c.getWorld().getHighestBlockYAt(borda) + 1);
        int n = Mundo.tamanhoRaid(npc.nivel);
        long t0 = this.p.armazem.agora();
        boolean portao = this.p.armazem.espioesEm(alvo.id).stream().anyMatch(e -> e.origem.equals(npc.id) && t0 >= e.chegou && !e.duplo);
        if (portao) {
            n += 2;
            alvo.rumor(t0, "Durante a raid, algu\u00e9m abriu o port\u00e3o por dentro.");
        }
        for (int k = 0; k < n; ++k) {
            Class cls = k % 3 == 0 ? Pillager.class : Vindicator.class;
            Mob m = (Mob)c.getWorld().spawn(borda.clone().add(this.rnd.nextDouble() * 4.0 - 2.0, 0.0, this.rnd.nextDouble() * 4.0 - 2.0), cls, mob -> {
                this.marcar((Entity)mob, npc, "raid", -1);
                mob.getPersistentDataContainer().set(this.kRaid, PersistentDataType.STRING, id);
                mob.customName(Component.text("Saqueador de " + npc.nome, (TextColor)NamedTextColor.RED));
                mob.setCustomNameVisible(true);
                mob.setPersistent(true);
                if (mob instanceof Raider) {
                    Raider rd = (Raider)mob;
                    rd.setPatrolLeader(false);
                }
            });
            raid.mobs.add(m.getUniqueId());
            m.getPathfinder().moveTo(c, 1.0);
        }
        this.raids.put(id, raid);
        Bukkit.broadcast(Component.text("\u2694 Raid! " + n + " saqueadores de " + npc.nome + " atacam " + alvo.nome + "!" + (portao ? " Um traidor abriu o port\u00e3o por dentro!" : ""), (TextColor)NamedTextColor.RED));
        return id;
    }

    public void conferirRaids() {
        for (Raid raid : new ArrayList<Raid>(this.raids.values())) {
            raid.mobs.removeIf(u -> {
                Entity e = Bukkit.getEntity(u);
                return e == null || e.isDead();
            });
            Dados.Reino alvo = this.p.armazem.reinos.get(raid.alvo);
            Dados.Reino npc = this.p.armazem.reinos.get(raid.npc);
            if (alvo == null || npc == null) {
                this.raids.remove(raid.id);
                continue;
            }
            if (raid.mobs.isEmpty()) {
                this.raids.remove(raid.id);
                int premio = 20 * Mundo.tamanhoRaid(npc.nivel);
                alvo.tesouro += (double)premio;
                alvo.raidVencidaEm = this.p.armazem.agora();
                Bukkit.broadcast(Component.text("\u26e8 " + alvo.nome + " repeliu a raid de " + npc.nome + "! +" + premio + " coroas ao tesouro.", (TextColor)NamedTextColor.GREEN));
                continue;
            }
            if (System.currentTimeMillis() - raid.inicio > this.p.getConfig().getLong("guerra.duracao-raid-segundos", 600L) * 1000L) {
                this.raids.remove(raid.id);
                LinkedHashMap levado = new LinkedHashMap();
                alvo.estoque.replaceAll((k, v) -> {
                    int l = v / 10;
                    if (l > 0) {
                        levado.put(k, l);
                    }
                    return v - l;
                });
                alvo.raidPerdidaEm = this.p.armazem.agora();
                for (UUID u2 : raid.mobs) {
                    Entity e = Bukkit.getEntity(u2);
                    if (e == null) continue;
                    e.remove();
                }
                Bukkit.broadcast(Component.text("\u2620 Os saqueadores de " + npc.nome + " fugiram com " + String.valueOf(levado) + " de " + alvo.nome + ".", (TextColor)NamedTextColor.DARK_RED));
                continue;
            }
            Location c = this.centro(alvo);
            for (UUID u2 : raid.mobs) {
                Mob m;
                Entity entity = Bukkit.getEntity(u2);
                if (!(entity instanceof Mob) || (m = (Mob)entity).getTarget() != null || c == null) continue;
                Player perto = null;
                double md = 64.0;
                for (Player pl : c.getWorld().getPlayers()) {
                    if (!alvo.membros.contains(pl.getUniqueId()) || !(pl.getLocation().distance(m.getLocation()) < md)) continue;
                    md = pl.getLocation().distance(m.getLocation());
                    perto = pl;
                }
                if (perto != null) {
                    m.setTarget(perto);
                    continue;
                }
                m.getPathfinder().moveTo(c, 1.0);
            }
        }
    }

    public Set<String> reinosComDefensores() {
        HashSet<String> s = new HashSet<String>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Dados.Reino r = this.p.armazem.reinoDe(player.getUniqueId());
            Location c = r == null ? null : this.centro(r);
            if (c == null || !c.getWorld().equals(player.getWorld()) || !(player.getLocation().distance(c) <= (double)(r.raio() + 16))) continue;
            s.add(r.id);
        }
        return s;
    }

    @EventHandler
    public void interagir(PlayerInteractEntityEvent e) {
        Entity en = e.getRightClicked();
        if (this.papel(en) == null) {
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) {
            return;
        }
        this.interagirCom(e.getPlayer(), en);
    }

    public void interagirCom(Player pl, Entity en) {
        String pa = this.papel(en);
        if (pa == null) {
            return;
        }
        Dados.Reino r = this.p.armazem.reinos.get(this.reinoDe(en));
        if (r == null) {
            return;
        }
        if ("rei".equals(pa)) {
            this.p.menus.abrirDiplomacia(pl, r);
        } else if ("mercador".equals(pa)) {
            if (this.p.mercadorVila != null) {
                this.p.mercadorVila.abrirLoja(pl, r);
            }
        } else if ("guarda".equals(pa)) {
            String st = this.p.guardas != null ? this.p.guardas.status(en) : "Patrulhando a vila.";
            double hp = en instanceof LivingEntity le ? le.getHealth() : 40.0;
            Component nomeExibir = en.customName() != null ? en.customName() : Component.text("Guarda", NamedTextColor.AQUA);
            pl.sendMessage(Component.text("\u00bb ", NamedTextColor.AQUA)
                    .append(nomeExibir)
                    .append(Component.text(" de " + r.nome + " (" + (int) Math.ceil(hp / 2.0) + " ❤) — " + st, NamedTextColor.GRAY)));
        } else if ("cidadao".equals(pa) && en.customName() != null) {
            if (this.p.eventos != null && this.p.eventos.clicouCidadao(pl, en, r)) {
                return;
            }
            boolean olhoTreinado;
            pl.sendMessage((Component)((TextComponent)Component.text("\u00bb ", (TextColor)NamedTextColor.GOLD).append(en.customName())).append(Component.text(" de " + r.nome + " (" + this.racaDo((Dados.Reino)r).masculino + "). " + (this.p.rotina == null ? "Trabalhando para o reino." : this.p.rotina.descricao(en)), (TextColor)NamedTextColor.GRAY)));
            Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
            boolean bl = olhoTreinado = j != null && (j.classe == Classe.LADINO || j.classe == Classe.ASSASSINO);
            if (olhoTreinado && r.membros.contains(pl.getUniqueId())) {
                if (this.ehEspiao(en) && this.rnd.nextDouble() < 0.6) {
                    this.p.intrigas.encontrar(pl.getUniqueId(), r);
                    en.setGlowing(true);
                    pl.sendMessage(Component.text("Seu olho treinado percebeu: esse cidad\u00e3o \u00e9 um espi\u00e3o! Decida: /reino espiao prender | expulsar | executar | duplo", (TextColor)NamedTextColor.RED));
                } else {
                    pl.sendMessage(Component.text("Voc\u00ea observa com aten\u00e7\u00e3o... parece inofensivo.", (TextColor)NamedTextColor.DARK_GRAY));
                }
            }
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void dano(EntityDamageByEntityEvent e) {
                String pa = this.papel(e.getEntity());
        if (pa == null || "raid".equals(pa)) {
            return;
        }
        Dados.Reino dono = this.p.armazem.reinos.get(this.reinoDe(e.getEntity()));
        Player atk = e.getDamager() instanceof Player player ? player
            : e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player ? player : null;
        if(atk==null){Entity agressor=e.getDamager() instanceof Projectile proj&&proj.getShooter() instanceof Entity autor?autor:e.getDamager();UUID invocador=Invocacoes.dono(agressor);if(invocador!=null)atk=Bukkit.getPlayer(invocador);}
        if (atk != null) {
            Dados.Reino meu = this.p.armazem.reinoDe(atk.getUniqueId());
            if (dono == null || meu == null || this.p.armazem.relacao(meu.id, dono.id) != Mundo.Relacao.GUERRA) {
                e.setCancelled(true);
            }
            return;
        }
        Entity agressor = e.getDamager();
        if (agressor instanceof Projectile proj && proj.getShooter() instanceof Entity atirador) agressor = atirador;
        String papelAgressor = this.papel(agressor);
        if (!"raid".equals(papelAgressor)) {
            e.setCancelled(true);
        } else {
            String origem = this.reinoDe(agressor);
            if (dono == null || origem == null || this.p.armazem.relacao(origem, dono.id) != Mundo.Relacao.GUERRA) e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void alvo(EntityTargetLivingEntityEvent e) {
        if (!"guarda".equals(this.papel(e.getEntity())) || e.getTarget() == null) {
            return;
        }
        Dados.Reino dono = this.p.armazem.reinos.get(this.reinoDe(e.getEntity()));
        LivingEntity livingEntity = e.getTarget();
        if (livingEntity instanceof Player) {
            Player pl = (Player)livingEntity;
            Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
            if (dono == null || meu == null || this.p.armazem.relacao(meu.id, dono.id) != Mundo.Relacao.GUERRA) {
                e.setCancelled(true);
            }
        } else if (this.papel(e.getTarget()) != null && !"raid".equals(this.papel(e.getTarget()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void transformar(EntityTransformEvent e) {
        if (this.papel(e.getEntity()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void morte(EntityDeathEvent e) {
        if (this.papel(e.getEntity()) != null && !"raid".equals(this.papel(e.getEntity()))) {
            e.getDrops().clear();
        }
    }

    @EventHandler
    public void reproduzir(EntityBreedEvent e) {
        if (this.papel(e.getMother()) != null || this.papel(e.getFather()) != null) {
            e.setCancelled(true);
        }
    }

    public void limpar() {
        for (Raid raid : this.raids.values()) {
            for (UUID u : raid.mobs) {
                Entity e = Bukkit.getEntity(u);
                if (e == null) continue;
                e.remove();
            }
        }
        this.raids.clear();
    }

    public static final class Raid {
        public final String id;
        public final String npc;
        public final String alvo;
        public final long inicio;
        public final Set<UUID> mobs = new HashSet<UUID>();

        Raid(String id, String npc, String alvo, long inicio) {
            this.id = id;
            this.npc = npc;
            this.alvo = alvo;
            this.inicio = inicio;
        }
    }
}

