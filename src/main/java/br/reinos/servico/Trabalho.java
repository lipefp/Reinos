/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import br.reinos.servico.Racas;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class Trabalho
        implements Listener {
    private final ReinosPlugin p;
    private final Random rnd = new Random();
    private final NamespacedKey kColocados;
    private final Map<UUID, Tarefa> tarefas = new HashMap<UUID, Tarefa>();
    private final Map<Location, Long> inalcancaveis = new HashMap<Location, Long>();
    public final Map<String, Map<String, Integer>> feito = new HashMap<String, Map<String, Integer>>();
    private final Map<String, Map<String, Double>> restosCota = new HashMap<String, Map<String, Double>>();
    private final Map<String, Location> forjas = new HashMap<String, Location>();
    private final Map<String, List<Location>> plantacoes = new HashMap<String, List<Location>>();
    private final Map<String, Long> varridoEm = new HashMap<String, Long>();

    public String estado(UUID u) {
        Tarefa t = this.tarefas.get(u);
        return t == null ? "sem tarefa"
                : String.valueOf((Object) t.tipo) + " em " + t.alvo.getBlockX() + "," + t.alvo.getBlockY() + ","
                        + t.alvo.getBlockZ() + " h\u00e1 " + (System.currentTimeMillis() - t.criada) / 1000L + "s";
    }

    public Trabalho(ReinosPlugin p) {
        this.p = p;
        this.kColocados = new NamespacedKey(p, "troncos_colocados");
    }

    private static long pack(Block b) {
        return (long) (b.getX() & 0xF) << 40 | (long) (b.getZ() & 0xF) << 32 | (long) b.getY() & 0xFFFFFFFFL;
    }

    private Set<Long> colocados(Chunk c) {
        long[] arr = c.getPersistentDataContainer().get(this.kColocados, PersistentDataType.LONG_ARRAY);
        HashSet<Long> s = new HashSet<Long>();
        if (arr != null) {
            for (long v : arr) {
                s.add(v);
            }
        }
        return s;
    }

    private void salvarColocados(Chunk c, Set<Long> s) {
        c.getPersistentDataContainer().set(this.kColocados, PersistentDataType.LONG_ARRAY,
                s.stream().mapToLong(Long::longValue).toArray());
    }

    public boolean colocadoPorJogador(Block b) {
        return this.colocados(b.getChunk()).contains(Trabalho.pack(b));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colocou(BlockPlaceEvent e) {
        if (!Tag.LOGS.isTagged(e.getBlock().getType())) {
            return;
        }
        Chunk c = e.getBlock().getChunk();
        Set<Long> s = this.colocados(c);
        s.add(Trabalho.pack(e.getBlock()));
        this.salvarColocados(c, s);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void quebrou(BlockBreakEvent e) {
        if (!Tag.LOGS.isTagged(e.getBlock().getType())) {
            return;
        }
        Chunk c = e.getBlock().getChunk();
        Set<Long> s = this.colocados(c);
        if (s.remove(Trabalho.pack(e.getBlock()))) {
            this.salvarColocados(c, s);
        }
    }

    private boolean arvoreProtegida(Block b) {
        return colocadoPorJogador(b) || p.construtor.protegidoDaColeta(b);
    }

    public void marcarColocado(Block b) {
        Chunk c = b.getChunk();
        Set<Long> s = this.colocados(c);
        s.add(Trabalho.pack(b));
        this.salvarColocados(c, s);
    }

    private Location centro(Dados.Reino r) {
        return this.p.vida.centro(r);
    }

    private int raio(Dados.Reino r) {
        return r.raio();
    }

    private boolean noTerritorio(Dados.Reino r, Location l) {
        Location c = this.centro(r);
        return Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ()) <= (double) (this.raio(r) - 2);
    }

    private Location ondeFicar(Block alvo) {
        for (int passe = 0; passe < 2; ++passe) {
            for (int raio = 1; raio <= 2; ++raio) {
                for (int dx = -raio; dx <= raio; ++dx) {
                    for (int dz = -raio; dz <= raio; ++dz) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != raio)
                            continue;
                        for (int dy = 0; dy >= -1; --dy) {
                            boolean livre;
                            Block pe = alvo.getRelative(dx, dy, dz);
                            boolean bl = livre = passe == 0 ? pe.getType().isAir() : pe.isPassable();
                            if (!livre || !pe.getRelative(BlockFace.UP).isPassable()
                                    || !pe.getRelative(BlockFace.DOWN).getType().isSolid()
                                    || pe.getRelative(BlockFace.DOWN).getType() == Material.FARMLAND)
                                continue;
                            return pe.getLocation().add(0.5, 0.0, 0.5);
                        }
                    }
                }
            }
        }
        return alvo.getLocation().add(0.5, 0.0, 0.5);
    }

    public Block arvoreNatural(Dados.Reino r, Location perto) {
        World w = perto.getWorld();
        Location c = this.centro(r);
        int rr = Math.max(8, this.raio(r));
        for (int tent = 0; tent < 16; ++tent) {
            Material chao;
            Leaves lv;
            Block topo;
            BlockData blockData;
            int z;
            boolean local = tent % 2 == 0 || c == null;
            int x = local ? perto.getBlockX() + this.rnd.nextInt(33) - 16
                    : c.getBlockX() + this.rnd.nextInt(2 * rr + 1) - rr;
            int n = z = local ? perto.getBlockZ() + this.rnd.nextInt(33) - 16
                    : c.getBlockZ() + this.rnd.nextInt(2 * rr + 1) - rr;
            if (!w.isChunkLoaded(x >> 4, z >> 4)
                    || !((blockData = (topo = w.getHighestBlockAt(x, z)).getBlockData()) instanceof Leaves)
                    || (lv = (Leaves) blockData).isPersistent() || !this.noTerritorio(r, topo.getLocation()))
                continue;
            Block b = topo;
            int lim = 0;
            while (lim++ < 12 && !Tag.LOGS.isTagged(b.getType())
                    && ((b = b.getRelative(BlockFace.DOWN)).getBlockData() instanceof Leaves
                            || Tag.LOGS.isTagged(b.getType()))) {
            }
            if (!Tag.LOGS.isTagged(b.getType())) {
                Block achou = null;
                for (int dx = -2; dx <= 2 && achou == null; ++dx) {
                    for (int dz = -2; dz <= 2 && achou == null; ++dz) {
                        for (int dy = -4; dy <= 0 && achou == null; ++dy) {
                            Block q = topo.getRelative(dx, dy, dz);
                            if (!Tag.LOGS.isTagged(q.getType()))
                                continue;
                            achou = q;
                        }
                    }
                }
                if (achou == null)
                    continue;
                b = achou;
            }
            while (Tag.LOGS.isTagged(b.getRelative(BlockFace.DOWN).getType())) {
                b = b.getRelative(BlockFace.DOWN);
            }
            if (this.arvoreProtegida(b) || (chao = b.getRelative(BlockFace.DOWN).getType()) != Material.DIRT
                    && chao != Material.GRASS_BLOCK && chao != Material.PODZOL && chao != Material.COARSE_DIRT
                    && chao != Material.MYCELIUM && chao != Material.ROOTED_DIRT)
                continue;
            return b;
        }
        return null;
    }

    private List<Location> plantacoes(Dados.Reino r) {
        long agora = System.currentTimeMillis();
        if (agora - this.varridoEm.getOrDefault(r.id, 0L) < 20000L && this.plantacoes.containsKey(r.id)) {
            return this.plantacoes.get(r.id);
        }
        Location c = this.centro(r);
        World w = c.getWorld();
        int rr = this.raio(r);
        ArrayList<Location> l = new ArrayList<Location>();
        for (int x = c.getBlockX() - rr; x <= c.getBlockX() + rr; ++x) {
            block1: for (int z = c.getBlockZ() - rr; z <= c.getBlockZ() + rr; ++z) {
                if (!w.isChunkLoaded(x >> 4, z >> 4))
                    continue;
                int y0 = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                for (int y = y0 + 1; y >= y0 - 2; --y) {
                    Block b = w.getBlockAt(x, y, z);
                    Material m = b.getType();
                    if (m != Material.WHEAT && m != Material.CARROTS && m != Material.POTATOES
                            && m != Material.BEETROOTS && m != Material.SWEET_BERRY_BUSH && m != Material.MELON
                            && m != Material.PUMPKIN)
                        continue;
                    if (!this.noTerritorio(r, b.getLocation()))
                        continue block1;
                    l.add(b.getLocation());
                    continue block1;
                }
            }
        }
        this.plantacoes.put(r.id, l);
        this.varridoEm.put(r.id, agora);
        return l;
    }

    private boolean madura(Block b, boolean fruto) {
        Material m = b.getType();
        if (!fruto) {
            Ageable ag;
            BlockData blockData;
            return (m == Material.WHEAT || m == Material.CARROTS || m == Material.POTATOES || m == Material.BEETROOTS)
                    && (blockData = b.getBlockData()) instanceof Ageable
                    && (ag = (Ageable) blockData).getAge() == ag.getMaximumAge()
                    && b.getRelative(BlockFace.DOWN).getType() == Material.FARMLAND;
        }
        if (m == Material.SWEET_BERRY_BUSH) {
            Ageable ag;
            BlockData blockData = b.getBlockData();
            return blockData instanceof Ageable && (ag = (Ageable) blockData).getAge() >= 2;
        }
        return (m == Material.MELON || m == Material.PUMPKIN) && this.temCaule(b);
    }

    private Block colheitaMadura(Dados.Reino r, Location perto, boolean fruto) {
        HashSet<Location> jaTomadas = new HashSet<Location>();
        for (Tarefa t : this.tarefas.values()) {
            if (t.tipo != Tipo.COLHEITA && t.tipo != Tipo.FRUTO)
                continue;
            jaTomadas.add(t.alvo.getBlock().getLocation());
        }
        Block melhor = null;
        double md = Double.MAX_VALUE;
        for (Location l : this.plantacoes(r)) {
            double d;
            Block b = l.getBlock();
            if (!this.madura(b, fruto) || jaTomadas.contains(l) || this.inalcancavel(l)
                    || !((d = l.distanceSquared(perto)) < md))
                continue;
            md = d;
            melhor = b;
        }
        return melhor;
    }

    private boolean temCaule(Block b) {
        for (BlockFace f : new BlockFace[] { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST }) {
            Material m = b.getRelative(f).getType();
            if (m != Material.ATTACHED_MELON_STEM && m != Material.ATTACHED_PUMPKIN_STEM)
                continue;
            return true;
        }
        return false;
    }

    private int[] pedreira(Dados.Reino r) {
        if (r.pedreira == null) {
            return null;
        }
        String[] v = r.pedreira.split(",");
        return new int[] { Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]) };
    }

    private static boolean cavavel(Material m) {
        return m == Material.STONE || m == Material.COBBLESTONE || m == Material.DEEPSLATE || m == Material.ANDESITE
                || m == Material.DIORITE || m == Material.GRANITE || m == Material.TUFF || m.name().endsWith("_ORE")
                || m == Material.GRAVEL || m == Material.DIRT;
    }

    private Block blocoPedreira(Dados.Reino r, Location perto) {
        int y;
        int[] q = this.pedreira(r);
        if (q == null) {
            return null;
        }
        World w = this.centro(r).getWorld();
        for (y = q[1]; y >= r.pedreiraFundo; --y) {
            Block melhor = null;
            double md = Double.MAX_VALUE;
            boolean camadaTem = false;
            for (int x = q[0]; x < q[0] + 7; ++x) {
                for (int z = q[2]; z < q[2] + 7; ++z) {
                    double d;
                    Block b = w.getBlockAt(x, y, z);
                    if (!Trabalho.cavavel(b.getType()))
                        continue;
                    camadaTem = true;
                    if (this.inalcancavel(b.getLocation()))
                        continue;
                    double d2 = d = perto == null ? 0.0 : b.getLocation().distanceSquared(perto);
                    if (!(d < md))
                        continue;
                    md = d;
                    melhor = b;
                }
            }
            if (melhor != null) {
                return melhor;
            }
            if (!camadaTem)
                continue;
            return null;
        }
        if (r.npc) {
            for (y = r.pedreiraFundo; y < q[1]; ++y) {
                for (int x = q[0]; x < q[0] + 7; ++x) {
                    for (int z = q[2]; z < q[2] + 7; ++z) {
                        w.getBlockAt(x, y, z).setType((x + y + z) % 11 == 0 ? Material.IRON_ORE : Material.STONE,
                                false);
                    }
                }
            }
        }
        return null;
    }

    private LivingEntity presa(Dados.Reino r, Location c) {
        HashMap<EntityType, List> por = new HashMap<EntityType, List>();
        for (Entity e : c.getWorld().getNearbyEntities(c, this.raio(r), 24.0, this.raio(r))) {
            Tameable t;
            if (!(e instanceof Animals))
                continue;
            Animals an = (Animals) e;
            if (!(e instanceof Cow) && !(e instanceof Pig) && !(e instanceof Sheep) && !(e instanceof Chicken)
                    && !(e instanceof Rabbit) || !this.noTerritorio(r, e.getLocation()) || !an.isAdult()
                    || an.customName() != null || an.isLeashed()
                    || (this.p.fazendas != null && this.p.fazendas.ehAnimalDeCurral(e))
                    || an instanceof Tameable && (t = (Tameable) an).isTamed())
                continue;
            por.computeIfAbsent(e.getType(), k -> new ArrayList()).add(an);
        }
        for (List l : por.values()) {
            if (l.size() <= 4)
                continue;
            return (LivingEntity) l.get(this.rnd.nextInt(l.size()));
        }
        return null;
    }

    private Location forja(Dados.Reino r) {
        Location existente=this.forjas.get(r.id);
        if(existente!=null && existente.getWorld().isChunkLoaded(existente.getBlockX()>>4,existente.getBlockZ()>>4)){
            Material material=existente.getBlock().getType();
            if(material==Material.ANVIL||material==Material.SMITHING_TABLE||material==Material.BLAST_FURNACE)return existente;
        }
        this.forjas.remove(r.id);
        Location c = this.centro(r);
        Location achou = null;
        for (int dx = -18; dx <= 18 && achou == null; ++dx) {
            block1: for (int dz = -18; dz <= 18 && achou == null; ++dz) {
                for (int dy = -4; dy <= 6; ++dy) {
                    Material m = c.getWorld().getBlockAt(c.getBlockX() + dx, c.getBlockY() + dy, c.getBlockZ() + dz)
                            .getType();
                    if (m != Material.ANVIL && m != Material.SMITHING_TABLE && m != Material.BLAST_FURNACE)
                        continue;
                    achou = new Location(c.getWorld(), (double) (c.getBlockX() + dx) + 0.5, c.getBlockY() + dy,
                            (double) (c.getBlockZ() + dz) + 0.5);
                    continue block1;
                }
            }
        }
        this.forjas.put(r.id, achou);
        return achou;
    }

    private Block algaCultivada(Dados.Reino r, Mob m) {
        if (r.cultivoMarinho == null) return null;
        String[] xyz = r.cultivoMarinho.split(",");
        try {
            int x = Integer.parseInt(xyz[0]), y = Integer.parseInt(xyz[1]), z = Integer.parseInt(xyz[2]);
            for (int dx=-4; dx<=4; dx++) for (int dz=-4; dz<=4; dz++) {
                if (!m.getWorld().isChunkLoaded((x+dx)>>4,(z+dz)>>4)) continue;
                for (int dy=6; dy>=-6; dy--) {
                    if (y+dy<=m.getWorld().getMinHeight() || y+dy>=m.getWorld().getMaxHeight()-2) continue;
                    Block b = m.getWorld().getBlockAt(x+dx,y+dy,z+dz);
                    if (b.getType()==Material.KELP && b.getRelative(BlockFace.DOWN).getType()==Material.KELP_PLANT
                            && noTerritorio(r,b.getLocation()) && !inalcancavel(b.getLocation())
                            && tarefas.values().stream().noneMatch(t->t.alvo.getBlock().equals(b))) return b;
                }
            }
        } catch (RuntimeException ex) { return null; }
        return null;
    }

    private boolean tritao(Dados.Reino r) { return p.vida.racaDo(r)==br.reinos.modelo.Raca.TRITAO; }
    private Location postoSubmerso(Dados.Reino r, Location alvo) {
        for (int dy=-1;dy<=1;dy++) for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++) {
            Location l=alvo.clone().add(dx+.5,dy+.05,dz+.5);
            if (l.getWorld().isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4) && noTerritorio(r,l) && HabitatCidadao.submerso(l)) return l;
        }
        return null;
    }

    private Tarefa novaTarefa(Dados.Reino r, Mob m) {
        Location f;
        LivingEntity pr;
        Block b;
        String nome;
        String string = nome = m.customName() == null ? ""
                : PlainTextComponentSerializer.plainText().serialize(m.customName());
        if (m instanceof IronGolem) {
            double ang = this.rnd.nextDouble() * Math.PI * 2.0;
            Location c = this.centro(r);
            Location l = c.clone().add(Math.cos(ang) * (double) this.raio(r) * 0.8, 0.0,
                    Math.sin(ang) * (double) this.raio(r) * 0.8);
            l.setY(c.getWorld().getHighestBlockYAt(l) + 1);
            if(tritao(r)){l=p.rotina.localSubmerso(r,l);if(l==null)return null;}
            return new Tarefa(Tipo.PATRULHA, l);
        }
        if (this.p.vida.ehEspiao(m) && Racas.noite(m.getWorld())) {
            double ang = this.rnd.nextDouble() * Math.PI * 2.0;
            Location c = this.centro(r);
            Location l = c.clone().add(Math.cos(ang) * (double) this.raio(r) * 0.95, 0.0,
                    Math.sin(ang) * (double) this.raio(r) * 0.95);
            l.setY(c.getWorld().getHighestBlockYAt(l) + 1);
            return new Tarefa(Tipo.ESPIAR, l);
        }
        if (tritao(r)) {
            if ((nome.contains("Fazendeiro") || nome.contains("Coletor")) && (b=algaCultivada(r,m))!=null)
                return new Tarefa(Tipo.ALGA,b.getLocation());
            if (nome.contains("Minerador") && (b=blocoPedreira(r,m.getLocation()))!=null && postoSubmerso(r,b.getLocation())!=null)
                return new Tarefa(Tipo.PEDREIRA,b.getLocation());
            if (nome.contains("Ferreiro") && (f=forja(r))!=null && postoSubmerso(r,f)!=null) return new Tarefa(Tipo.FORJA,f);
            return null; // não atribuir coleta ou caça terrestre a cidadãos aquáticos
        }
        if (nome.contains("Lenhador") && (b = this.arvoreNatural(r, m.getLocation())) != null
                && !this.inalcancavel(b.getLocation())) {
            return new Tarefa(Tipo.ARVORE, b.getLocation());
        }
        if (nome.contains("Fazendeiro") && (b = this.colheitaMadura(r, m.getLocation(), false)) != null) {
            return new Tarefa(Tipo.COLHEITA, b.getLocation());
        }
        if (nome.contains("Coletor") && ((b = this.colheitaMadura(r, m.getLocation(), true)) != null
                || (b = this.colheitaMadura(r, m.getLocation(), false)) != null)) {
            return new Tarefa(b.getType() == Material.SWEET_BERRY_BUSH || b.getType() == Material.MELON
                    || b.getType() == Material.PUMPKIN ? Tipo.FRUTO : Tipo.COLHEITA, b.getLocation());
        }
        if (nome.contains("Minerador") && (b = this.blocoPedreira(r, m.getLocation())) != null) {
            return new Tarefa(Tipo.PEDREIRA, b.getLocation());
        }
        if (nome.contains("Ca\u00e7ador") && (pr = this.presa(r, this.centro(r))) != null) {
            Tarefa t = new Tarefa(Tipo.CACA, pr.getLocation());
            t.presa = pr;
            return t;
        }
        if (nome.contains("Ferreiro") && (f = this.forja(r)) != null) {
            return new Tarefa(Tipo.FORJA, f);
        }
        return null;
    }

    public void tique() {
        for (Dados.Reino r : this.p.armazem.reinos.values()) {
            Location c = this.centro(r);
            if (c == null || !c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4))
                continue;
            for (Entity e : this.p.vida.entidades(r, null)) {
                Villager v;
                String papel = this.p.vida.papel(e);
                if (!(e instanceof Mob) || this.p.construtor.ocupadoEmObra(e.getUniqueId()))
                    continue;
                Mob m = (Mob) e;
                if (!"cidadao".equals(papel)
                        || m instanceof Villager && (v = (Villager) m).isSleeping())
                    continue;
                if (this.p.rotina != null && !this.p.rotina.podeTrabalhar(m)) {
                    // fora do expediente: larga a tarefa e a ferramenta (a Rotina cuida do resto)
                    if (this.tarefas.remove(e.getUniqueId()) != null)
                        m.getEquipment().setItemInMainHand(null);
                    continue;
                }
                Tarefa t = this.tarefas.get(e.getUniqueId());
                if (t == null || System.currentTimeMillis() - t.criada > 45000L) {
                    t = this.novaTarefa(r, m);
                    if (t == null) {
                        this.tarefas.remove(e.getUniqueId());
                        continue;
                    }
                    this.tarefas.put(e.getUniqueId(), t);
                    this.ferramenta(m, t.tipo);
                }
                this.executar(r, m, t);
            }
        }
    }

    private void ferramenta(Mob m, Tipo t) {
        Material it = switch (t) {
            case ARVORE -> Material.IRON_AXE;
            case COLHEITA, ALGA -> Material.IRON_HOE;
            case FRUTO -> Material.SWEET_BERRIES;
            case PEDREIRA -> Material.IRON_PICKAXE;
            case CACA -> Material.BOW; // besta carregada derrubava clientes 26.3 (pacote set_equipment)
            case FORJA -> Material.IRON_INGOT;
            default -> Material.IRON_SWORD;
        };
        m.getEquipment().setItemInMainHand(new ItemStack(it));
    }

    private double distancia(Mob m, Tarefa t, Location alvo) {
        Block b;
        Location olho = m.getEyeLocation();
        if (t.tipo == Tipo.COLHEITA || t.tipo == Tipo.FRUTO) {
            return olho.distance(alvo.clone().add(0.5, 0.5, 0.5));
        }
        if (t.tipo != Tipo.ARVORE) {
            return m.getLocation().distance(alvo.clone().add(0.5, 0.0, 0.5));
        }
        double min = Double.MAX_VALUE;
        for (int y = 0; y < 10 && Tag.LOGS.isTagged((b = t.alvo.getBlock().getRelative(0, y, 0)).getType()); ++y) {
            min = Math.min(min, olho.distance(b.getLocation().add(0.5, 0.5, 0.5)));
        }
        return min == Double.MAX_VALUE ? olho.distance(alvo.clone().add(0.5, 0.5, 0.5)) : min;
    }

    private boolean inalcancavel(Location l) {
        Long ate = this.inalcancaveis.get(l);
        if (ate == null) {
            return false;
        }
        if (ate < System.currentTimeMillis()) {
            this.inalcancaveis.remove(l);
            return false;
        }
        return true;
    }

    private void executar(Dados.Reino r, Mob m, Tarefa t) {
        double alcance;
        Location alvo = t.presa != null ? t.presa.getLocation() : t.alvo;
        double d = this.distancia(m, t, alvo);
        alcance = t.tipo == Tipo.PEDREIRA ? (tritao(r)?3.0:9.0)
                : (t.tipo == Tipo.PATRULHA || t.tipo == Tipo.ESPIAR ? 2.5
                        : (t.tipo == Tipo.ARVORE ? 4.5
                                : (t.tipo == Tipo.COLHEITA || t.tipo == Tipo.FRUTO ? 4.0 : 2.8)));
        if (!(t.tipo != Tipo.CACA || t.presa != null && t.presa.isValid())) {
            this.tarefas.remove(m.getUniqueId());
            return;
        }
        if (d > alcance) {
            t.inicio = -1L;
            Location destino = t.tipo == Tipo.ARVORE || t.tipo == Tipo.COLHEITA || t.tipo == Tipo.FRUTO
                    ? this.ondeFicar(t.alvo.getBlock())
                    : (t.presa != null ? this.ondeFicar(t.presa.getLocation().getBlock())
                            : alvo.clone().add(0.5, t.tipo == Tipo.PEDREIRA ? 1.0 : 0.0, 0.5));
            if (tritao(r)) {
                destino = postoSubmerso(r, alvo);
                if (destino == null || !p.rotina.moverNaAgua(m,destino)) {
                    inalcancaveis.put(t.alvo.getBlock().getLocation(),System.currentTimeMillis()+30000);
                    tarefas.remove(m.getUniqueId()); return;
                }
            } else m.getPathfinder().moveTo(destino, t.tipo == Tipo.CACA ? 0.8 : 0.6);
            if (d < t.melhorDist - 0.5) {
                t.melhorDist = d;
                t.ultimoAvanco = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - t.ultimoAvanco > 8000L) {
                if(t.presa==null)this.inalcancaveis.put(t.alvo.getBlock().getLocation(),System.currentTimeMillis()+60000);
                m.getPathfinder().stopPathfinding();
                this.tarefas.remove(m.getUniqueId());
                m.getEquipment().setItemInMainHand(null);

            }
            return;
        }
        if (t.tipo == Tipo.PATRULHA || t.tipo == Tipo.ESPIAR) {
            if(t.tipo==Tipo.PATRULHA && r.nivel==3){r.patrulhasEtapa=Math.min(5,r.patrulhasEtapa+1);p.armazem.salvar();}
            this.tarefas.remove(m.getUniqueId());
            return;
        }
        m.getPathfinder().stopPathfinding();
        if (tritao(r)) p.rotina.pararNaAgua(m);
        m.lookAt(alvo.clone().add(0.5, 0.5, 0.5));
        if (t.inicio < 0L) {
            t.inicio = System.currentTimeMillis();
        }
        long dur = switch (t.tipo.ordinal()) {
            case 0 -> 5000L;
            case 3 -> 3000L;
            case 5 -> 8000L;
            case 4 -> 0L;
            default -> 2000L;
        };
        m.swingMainHand();
        this.p.corpos.balancar(m);
        Block b = t.alvo.getBlock();
        if (t.tipo != Tipo.CACA && t.tipo != Tipo.FORJA) {
            float prog = Math.min(0.99f, (float) (System.currentTimeMillis() - t.inicio) / (float) dur);
            for (Player pl : m.getWorld().getPlayers()) {
                if (!(pl.getLocation().distanceSquared(b.getLocation()) < 2304.0))
                    continue;
                pl.sendBlockDamage(b.getLocation(), prog, m);
            }
            b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getHitSound(), 0.6f, 1.0f);
        }
        if (t.tipo == Tipo.FORJA) {
            b.getWorld().playSound(alvo, Sound.BLOCK_ANVIL_USE, 0.4f, 1.2f);
        }
        if (System.currentTimeMillis() - t.inicio < dur) {
            return;
        }
        this.concluir(r, m, t);
        this.tarefas.remove(m.getUniqueId());
    }

    private void ganhar(Dados.Reino r, String cat, int q) {
        this.entregarComCota(r, cat, q);
    }

    /** Divide o recurso produzido entre a vila (r.cotaVila%) e a reserva pessoal dos cidadãos. */
    public void entregarComCota(Dados.Reino r, String cat, int q) {
        if (q <= 0) {
            return;
        }
        if (r.npc) {
            r.estoque.merge(cat, q, Integer::sum);
            this.feito.computeIfAbsent(r.id, k -> new LinkedHashMap<>()).merge(cat, q, Integer::sum);
            return;
        }
        var div = br.reinos.regras.EconomiaVila.dividir(q, r.cotaVila);
        Map<String, Double> restos = this.restosCota.computeIfAbsent(r.id, k -> new HashMap<>());
        double acum = restos.getOrDefault(cat, 0.0) + div.paraVila();
        int paraVila = Math.min(q, (int) Math.floor(acum + 1e-9));
        restos.put(cat, Math.max(0.0, acum - paraVila));
        int paraCid = q - paraVila;
        if (paraVila > 0) {
            if (this.p.estoqueBau != null) {
                this.p.estoqueBau.depositar(r, cat, paraVila);
            } else {
                r.estoque.merge(cat, paraVila, Integer::sum);
            }
            this.feito.computeIfAbsent(r.id, k -> new LinkedHashMap<>()).merge(cat, paraVila, Integer::sum);
        }
        if (paraCid > 0) {
            r.reservaCidadaos.merge(cat, paraCid, Integer::sum);
        }
    }

    private void quebrar(Block b) {
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 25, 0.3, 0.3, 0.3,
                b.getBlockData());
        b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getBreakSound(), 1.0f, 1.0f);
        for (Player pl : b.getWorld().getPlayers()) {
            if (!(pl.getLocation().distanceSquared(b.getLocation()) < 2304.0))
                continue;
            pl.sendBlockDamage(b.getLocation(), 0.0f);
        }
    }

    private void concluir(Dados.Reino r, Mob m, Tarefa t) {
        Block b = t.alvo.getBlock();
        if (t.tipo == Tipo.ALGA) {
            if (b.getType()!=Material.KELP || b.getRelative(BlockFace.DOWN).getType()!=Material.KELP_PLANT) return;
            quebrar(b);
            b.setType(Material.WATER,false);
            // A base volta a ser o topo vivo e pode crescer novamente.
            b.getRelative(BlockFace.DOWN).setType(Material.KELP,false);
            ganhar(r,"comida",1);
            return;
        }
        switch (t.tipo.ordinal()) {
            case 0: {
                if (!Tag.LOGS.isTagged(b.getType()) || this.arvoreProtegida(b)) {
                    return;
                }
                Material tronco = b.getType();
                ArrayDeque<Block> fila = new ArrayDeque<Block>(List.of(b));
                HashSet<Block> vistos = new HashSet<Block>();
                int cortados = 0;
                while (!fila.isEmpty() && cortados < 48) {
                    Block x = (Block) fila.poll();
                    if (!vistos.add(x) || !Tag.LOGS.isTagged(x.getType()) || this.arvoreProtegida(x)
                            || Math.abs(x.getX() - b.getX()) > 2 || Math.abs(x.getZ() - b.getZ()) > 2
                            || x.getY() < b.getY())
                        continue;
                    this.quebrar(x);
                    x.setType(Material.AIR);
                    ++cortados;
                    for (int dx = -1; dx <= 1; ++dx) {
                        for (int dy = 0; dy <= 1; ++dy) {
                            for (int dz = -1; dz <= 1; ++dz) {
                                fila.add(x.getRelative(dx, dy, dz));
                            }
                        }
                    }
                }
                this.ganhar(r, "madeira", cortados);
                Material muda = Material.matchMaterial(tronco.name().replace("STRIPPED_", "")
                        .replace("_LOG", "_SAPLING").replace("_WOOD", "_SAPLING"));
                if (tronco == Material.MANGROVE_LOG) {
                    muda = Material.MANGROVE_PROPAGULE;
                }
                if (tronco == Material.CRIMSON_STEM || tronco == Material.WARPED_STEM) {
                    muda = null;
                }
                if (muda == null || !muda.isBlock())
                    break;
                b.setType(muda);
                break;
            }
            case 1: {
                Ageable ag;
                BlockData fila = b.getBlockData();
                if (!(fila instanceof Ageable) || (ag = (Ageable) fila).getAge() < ag.getMaximumAge()) {
                    return;
                }
                this.quebrar(b);
                ag.setAge(0);
                b.setBlockData(ag);
                this.ganhar(r, "comida", b.getType() == Material.WHEAT ? 1 : 2);
                break;
            }
            case 2: {
                BlockData fila;
                if (b.getType() == Material.SWEET_BERRY_BUSH && (fila = b.getBlockData()) instanceof Ageable) {
                    Ageable ag = (Ageable) fila;
                    ag.setAge(1);
                    b.setBlockData(ag);
                    this.ganhar(r, "comida", 2);
                    b.getWorld().playSound(b.getLocation(), Sound.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, 1.0f, 1.0f);
                    break;
                }
                if (b.getType() != Material.MELON && b.getType() != Material.PUMPKIN)
                    break;
                this.quebrar(b);
                b.setType(Material.AIR);
                this.ganhar(r, "comida", 3);
                break;
            }
            case 3: {
                Material mt = b.getType();
                if (mt.isAir()) {
                    return;
                }
                this.quebrar(b);
                b.setType(tritao(r) ? Material.WATER : Material.AIR);
                if (mt == Material.IRON_ORE || mt == Material.DEEPSLATE_IRON_ORE) {
                    this.ganhar(r, "ferro", 1);
                    break;
                }
                if (mt == Material.GOLD_ORE || mt == Material.DEEPSLATE_GOLD_ORE) {
                    this.ganhar(r, "ouro", 1);
                    break;
                }
                if (mt == Material.DIAMOND_ORE || mt == Material.DEEPSLATE_DIAMOND_ORE) {
                    this.ganhar(r, "diamante", 1);
                    break;
                }
                this.ganhar(r, "pedra", 1);
                break;
            }
            case 4: {
                LivingEntity pr = (LivingEntity) t.presa;
                if (pr == null || !pr.isValid()) {
                    return;
                }
                m.getWorld().playSound(m.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1.0f, 1.0f);
                boolean vaca = pr instanceof Cow;
                pr.damage(1000.0, m);
                this.ganhar(r, "comida", 2);
                if (!vaca)
                    break;
                this.ganhar(r, "couro", 1);
                break;
            }
            case 5: {
                this.ganhar(r, "ferro", this.rnd.nextDouble() < 0.25 ? 1 : 0);
                break;
            }
        }
    }

    public void esquecer(UUID u) {
        this.tarefas.remove(u);
    }

    public boolean ocupado(UUID u) {
        return this.tarefas.containsKey(u);
    }

    @EventHandler
    public void morteCaca(EntityDeathEvent e) {
        EntityDamageByEntityEvent ed;
        EntityDamageEvent entityDamageEvent = e.getEntity().getLastDamageCause();
        if (entityDamageEvent instanceof EntityDamageByEntityEvent
                && this.p.vida.papel((ed = (EntityDamageByEntityEvent) entityDamageEvent).getDamager()) != null) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }

    static final class Tarefa {
        final Tipo tipo;
        final Location alvo;
        Entity presa;
        long inicio = -1L;
        final long criada = System.currentTimeMillis();
        int golpes;
        double melhorDist = Double.MAX_VALUE;
        long ultimoAvanco = System.currentTimeMillis();
        int saltos;

        Tarefa(Tipo t, Location l) {
            this.tipo = t;
            this.alvo = l;
        }
    }

    static enum Tipo {
        ARVORE,
        COLHEITA,
        FRUTO,
        PEDREIRA,
        CACA,
        FORJA,
        PATRULHA,
        ESPIAR,
        ALGA;

    }
}
