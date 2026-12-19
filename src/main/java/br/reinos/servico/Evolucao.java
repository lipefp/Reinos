package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Evolução dos reinos feita pelos jogadores: cada nível pede construções de verdade dentro do território
 * (o plugin examina os blocos) e uma missão do reino. Não dá para pular nível: sempre do atual para o seguinte.
 * Os trabalhadores ajudam de três jeitos: obras de infraestrutura (estradas, luzes, paliçada e fazenda),
 * cópia de moldes que os jogadores constroem e ajudantes de obra (materiais num baú e mais velocidade).
 */
public final class Evolucao implements Listener {
    private final ReinosPlugin p;
    private final File arquivo;
    private final YamlConfiguration y;
    private final Map<String, Exame> exames = new HashMap<>();
    private final Set<String> examinando = new HashSet<>();
    private final Map<String,Integer> revisoes = new HashMap<>();
    private final Map<String, Obra> obras = new HashMap<>();
    private final Map<UUID, Location[]> selecao = new HashMap<>();

    public Evolucao(ReinosPlugin p) {
        this.p = p;
        arquivo = new File(p.getDataFolder(), "evolucao.yml");
        y = YamlConfiguration.loadConfiguration(arquivo);
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::ajudantes, 1200L, 1200L);
        Bukkit.getScheduler().runTaskTimer(p, this::salvar, 6000L, 6000L);
    }

    public void salvar() {
        try { br.reinos.dados.ArquivoAtomico.salvar(y, arquivo); } catch (IOException e) { p.getLogger().log(Level.SEVERE, "Falha ao salvar evolucao.yml", e); }
    }

    // ================================================================ requisitos
    public record Item(String nome, int tem, int precisa) { boolean ok() { return tem >= precisa; } }

    /** Requisitos de construção para chegar ao nível alvo (sempre o nível atual + 1). */
    public static Map<String, Integer> requisitos(int alvo) {
        Map<String, Integer> m = new LinkedHashMap<>();
        switch (alvo) {
            case 2 -> { m.put("casas", 4); m.put("oficinas", 2); m.put("plantacoes", 16); }
            case 3 -> { m.put("casas", 6); m.put("tipos-de-oficina", 5); m.put("trono", 1); m.put("luzes", 20); }
            case 4 -> { m.put("casas", 8); m.put("muralha", 60); m.put("torres", 2); m.put("portao", 1); }
            case 5 -> { m.put("casas", 10); m.put("muralha-de-pedra", 95); m.put("torres", 4); m.put("estandartes-no-trono", 4); }
            default -> { m.put("casas", 10 + 2 * (alvo - 5)); m.put("muralha-de-pedra", 95); m.put("torres", 4 + (alvo - 5)); }
        }
        return m;
    }

    static String rotulo(String k) {
        return switch (k) {
            case "casas" -> "Casas (cama com teto e porta perto)";
            case "oficinas" -> "Oficinas (blocos de trabalho)";
            case "tipos-de-oficina" -> "Tipos diferentes de oficina";
            case "plantacoes" -> "Plantações";
            case "trono" -> "Salão com trono (bloco de ouro e estandarte perto)";
            case "luzes" -> "Pontos de luz";
            case "muralha" -> "Muralha na borda do território (%)";
            case "muralha-de-pedra" -> "Muralha de pedra na borda (%)";
            case "torres" -> "Torres (12+ blocos de altura)";
            case "portao" -> "Portão na muralha (porta ou portão de cerca)";
            case "estandartes-no-trono" -> "Estandartes perto do trono";
            default -> k;
        };
    }

    /** Missão do reino para chegar ao nível alvo: descrição e se está cumprida. */
    public record Missao(String texto, boolean feita) {}

    private int progresso(Dados.Reino r,UUID u,String tipo) {
        return Math.max(0,p.eventos.contador(u,tipo)-r.objetivosBase.getOrDefault(u+":"+tipo,0));
    }
    public void registrarNovaEtapa(Dados.Reino r) {
        if(p.eventos==null)return;
        // Inclui todos os jogadores conhecidos: trocar membros não reaproveita objetivos antigos.
        for(UUID u:p.armazem.jogadores.keySet())for(String tipo:List.of("pedidos","negocios","escoltas","bandidos"))
            r.objetivosBase.put(u+":"+tipo,p.eventos.contador(u,tipo));
    }

    public Missao missao(Dados.Reino r, int alvo) {
        int pedidos = 0, negocios = 0, escoltas = 0, bandidos = 0;
        if (p.eventos != null) for (UUID u : r.membros) {
            pedidos += progresso(r,u,"pedidos"); negocios += progresso(r,u,"negocios");
            escoltas += progresso(r,u,"escoltas"); bandidos += progresso(r,u,"bandidos");
        }
        int aliancas = 0; boolean acordo = false;
        for (Dados.Reino o : p.armazem.reinos.values()) {
            if (o == r) continue;
            Mundo.Relacao rel = p.armazem.relacao(r.id, o.id);
            if (rel == Mundo.Relacao.ALIANCA) { aliancas++; acordo = true; }
            if (rel == Mundo.Relacao.TREGUA) acordo = true;
        }
        return switch (alvo) {
            case 2 -> new Missao("Atender 3 pedidos dos cidadãos (" + Math.min(pedidos, 3) + "/3)", pedidos >= 3);
            case 3 -> new Missao("Negociar nesta etapa ou manter um acordo/aliança com outro reino" + (negocios > 0 || acordo ? " ✔" : ""), negocios > 0 || acordo);
            case 4 -> new Missao("Defesa: 5 patrulhas completas dos guardas ("+Math.min(r.patrulhasEtapa,5)+"/5), vencer invasão nesta etapa ou derrotar 5 salteadores ("+Math.min(bandidos,5)+"/5)", r.patrulhasEtapa>=5 || r.raidVencidaEm>r.nivelDesde || bandidos>=5);
            case 5 -> new Missao("Ter 2 aliados ao mesmo tempo (" + aliancas + "/2) ou escoltar 3 caravanas (" + Math.min(escoltas, 3) + "/3)", aliancas >= 2 || escoltas >= 3);
            default -> new Missao("Ter 2 aliados ao mesmo tempo (" + aliancas + "/2)", aliancas >= 2);
        };
    }

    // ================================================================ exame do território
    /** Resultado de uma varredura do território. */
    public static final class Exame {
        long quando;
        final Map<String, Integer> valores = new LinkedHashMap<>();
        final List<int[]> portasDeCasa = new ArrayList<>();
        int raio;
        int get(String k) { return valores.getOrDefault(k, 0); }
    }

    private static final Set<Material> OFICINAS = EnumSet.of(Material.BLAST_FURNACE, Material.SMOKER, Material.CARTOGRAPHY_TABLE, Material.BREWING_STAND,
            Material.COMPOSTER, Material.BARREL, Material.FLETCHING_TABLE, Material.CAULDRON, Material.LECTERN, Material.STONECUTTER, Material.LOOM,
            Material.SMITHING_TABLE, Material.GRINDSTONE, Material.FURNACE, Material.CRAFTING_TABLE, Material.ANVIL);
    private static final Set<Material> PLANTAS = EnumSet.of(Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.MELON_STEM,
            Material.PUMPKIN_STEM, Material.NETHER_WART, Material.SWEET_BERRY_BUSH, Material.COCOA, Material.ATTACHED_MELON_STEM, Material.ATTACHED_PUMPKIN_STEM, Material.KELP, Material.KELP_PLANT);
    private static final Set<Material> LUZES = EnumSet.of(Material.LANTERN, Material.SOUL_LANTERN, Material.TORCH, Material.WALL_TORCH, Material.SOUL_TORCH,
            Material.SOUL_WALL_TORCH, Material.GLOWSTONE, Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.JACK_O_LANTERN,
            Material.REDSTONE_LAMP, Material.END_ROD, Material.OCHRE_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.COPPER_BULB);

    static boolean feito(Material m) { return !Construtor.natural(m); }
    static boolean madeira(Material m) { String n = m.name(); return n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_PLANKS") || n.endsWith("_FENCE") || n.endsWith("_STEM") || n.endsWith("_HYPHAE"); }
    static boolean pedra(Material m) {
        String n = m.name();
        return m.isSolid() && feito(m) && !madeira(m) && (n.contains("BRICK") || n.contains("COBBLE") || n.contains("STONE") || n.contains("DEEPSLATE") || n.contains("BLACKSTONE")
                || n.contains("SANDSTONE") || n.contains("ANDESITE") || n.contains("GRANITE") || n.contains("DIORITE") || n.contains("TUFF") || n.contains("PRISMARINE")
                || n.contains("BASALT") || n.contains("QUARTZ") || n.contains("CALCITE") || n.contains("TERRACOTTA") || n.contains("CONCRETE") || n.endsWith("_WALL"));
    }
    static boolean muro(Material m) { return (m.isSolid() || m.name().endsWith("_WALL") || m.name().endsWith("_FENCE")) && (feito(m) || madeira(m)) && !m.name().contains("LEAVES"); }

    /** Varre o território em segundo plano e chama o retorno na thread principal. */
    public void examinar(Dados.Reino r, Consumer<Exame> fim) { examinar(r, fim, false); }

    /** Checa se (x,z) está dentro de uma zona no formato "x,y,z,raio". */
    public static boolean dentroDeZona(String zona, int x, int z) {
        if (zona == null || zona.isBlank()) return false;
        String[] pts = zona.split(",");
        if (pts.length < 4) return false;
        try {
            int zx = Integer.parseInt(pts[0].trim());
            int zz = Integer.parseInt(pts[2].trim());
            int zr = Math.max(1, Integer.parseInt(pts[3].trim()));
            return Math.hypot(x - zx, z - zz) <= zr;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Checa se (x,z) está em alguma casa privada de jogador (proibida para cidadãos). */
    public static boolean dentroDeCasaPrivada(Dados.Reino r, int x, int z) {
        if (r == null || r.casasPrivadas.isEmpty()) return false;
        for (String zPriv : r.casasPrivadas) {
            if (dentroDeZona(zPriv, x, z)) return true;
        }
        return false;
    }

    /** Uma casa em (x,z) pode ser usada por cidadãos? Respeita /reino bairro e /reino casaprivada. */
    public static boolean casaPermitidaParaCidadao(Dados.Reino r, int x, int z) {
        if (r == null) return true;
        if (dentroDeCasaPrivada(r, x, z)) return false;
        if (r.bairroCidadaos != null && !r.bairroCidadaos.isBlank()) {
            return dentroDeZona(r.bairroCidadaos, x, z);
        }
        return true;
    }

    /** Força novo exame imediato do território (ex.: após alterar /reino bairro ou /reino casaprivada). */
    public void invalidarExame(Dados.Reino r) {
        if (r == null) return;
        revisoes.merge(r.id, 1, Integer::sum);
        examinar(r, e -> {}, true);
    }

    /** Quantas casas válidas para cidadãos existem no território; agenda nova varredura se desatualizada. */
    public int casasDetectadas(Dados.Reino r) {
        Exame c = exames.get(r.id);
        if (c == null || System.currentTimeMillis() - c.quando > 15000L) {
            examinar(r, e -> {});
        }
        if (c != null) return c.portasDeCasa.size();
        // Enquanto o primeiro exame após reiniciar ainda não terminou, preserva o último número conhecido (nunca zera!)
        return Math.max(0, r.casasConstruidas);
    }

    public boolean examinando(Dados.Reino r) {
        return r != null && examinandosContem(r.id);
    }

    private boolean examinandosContem(String id) {
        return examinando.contains(id);
    }

    /** Retorna a porta de uma das casas válidas do reino para o cidadão nascer abrigado. */
    public Location portaDeCasa(Dados.Reino r, int indice) {
        if (r == null || r.mundo == null) return null;
        Exame c = exames.get(r.id);
        if (c == null || c.portasDeCasa.isEmpty()) return null;
        World w = Bukkit.getWorld(r.mundo);
        if (w == null) return null;
        int[] pos = c.portasDeCasa.get(Math.floorMod(indice, c.portasDeCasa.size()));
        if (!w.isChunkLoaded(pos[0] >> 4, pos[2] >> 4)) return null;
        return new Location(w, pos[0] + 0.5, pos[1] + 0.1, pos[2] + 0.5);
    }

    public void examinar(Dados.Reino r, Consumer<Exame> fim, boolean novo) {
        World w = r.mundo == null ? null : Bukkit.getWorld(r.mundo);
        if (w == null) return;
        Exame c = exames.get(r.id);
        if (!novo && c != null && System.currentTimeMillis() - c.quando < 15000) { fim.accept(c); return; }
        if (!examinando.add(r.id)) return;
        int revisao=revisoes.getOrDefault(r.id,0);
        int R = Math.min(r.raio() + 4, 128);
        int ymin = Math.max(w.getMinHeight(), r.y - 24), ymax = Math.min(w.getMaxHeight() - 1, r.y + 56);
        Map<Long, ChunkSnapshot> fotos = new HashMap<>();
        List<java.util.concurrent.CompletableFuture<Chunk>> fut = new ArrayList<>();
        for (int cx = (r.x - R) >> 4; cx <= (r.x + R) >> 4; cx++)
            for (int cz = (r.z - R) >> 4; cz <= (r.z + R) >> 4; cz++) fut.add(w.getChunkAtAsync(cx, cz, false));
        java.util.concurrent.CompletableFuture.allOf(fut.toArray(new java.util.concurrent.CompletableFuture[0])).whenComplete((v, err) -> Bukkit.getScheduler().runTask(p, () -> {
            for (var f : fut) {
                Chunk ch = f.getNow(null);
                if (ch != null) fotos.put(((long) ch.getX() << 32) ^ (ch.getZ() & 0xffffffffL), ch.getChunkSnapshot(false, false, false));
            }
            Bukkit.getScheduler().runTaskAsynchronously(p, () -> {
                Exame e;
                try { e = analisar(r, fotos, R, ymin, ymax); }
                catch (RuntimeException ex) { p.getLogger().log(Level.WARNING, "Exame do território falhou", ex); e = new Exame(); }
                Exame res = e;
                Bukkit.getScheduler().runTask(p, () -> { examinando.remove(r.id);
                    if(revisoes.getOrDefault(r.id,0)!=revisao){examinar(r,fim,true);return;}
                    res.quando = System.currentTimeMillis();
                    exames.put(r.id, res);
                    if (!fotos.isEmpty()) r.casasConstruidas = res.portasDeCasa.size();
                    fim.accept(res); });
            });
        }));
    }

    private Exame analisar(Dados.Reino r, Map<Long, ChunkSnapshot> fotos, int R, int ymin, int ymax) {
        Exame ex = new Exame();
        ex.raio = R - 4;
        int Rt = R - 4;
        // Raças pequenas (fada, gnomo, anão) usam alçapão como porta pequena: contamos alçapão como porta de casa.
        Dados.Jogador donoJ = r.dono == null ? null : this.p.armazem.jogadores.get(r.dono);
        br.reinos.modelo.Raca racaReino = r.npc ? r.racaNpc : (donoJ == null ? null : donoJ.raca);
        boolean racaPequena = racaReino == br.reinos.modelo.Raca.FADA
                || racaReino == br.reinos.modelo.Raca.GNOMO
                || racaReino == br.reinos.modelo.Raca.ANAO;
        int casas = 0, oficinas = 0, plantas = 0, luzes = 0;
        Set<Material> tipos = EnumSet.noneOf(Material.class);
        List<int[]> camas = new ArrayList<>(), portas = new ArrayList<>(), ouros = new ArrayList<>(), bandeiras = new ArrayList<>();
        Map<Long, Integer> runMuro = new HashMap<>(), runPedra = new HashMap<>();
        List<int[]> altos = new ArrayList<>();
        boolean[] portao = {false};
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > R) continue;
                int x = r.x + dx, z = r.z + dz;
                ChunkSnapshot s = fotos.get(((long) (x >> 4) << 32) ^ ((z >> 4) & 0xffffffffL));
                if (s == null) continue;
                int lx = x & 15, lz = z & 15;
                int minF = Integer.MAX_VALUE, maxF = Integer.MIN_VALUE, nF = 0, run = 0, runP = 0, melhor = 0, melhorP = 0;
                for (int yy = ymin; yy <= ymax; yy++) {
                    Material m = s.getBlockType(lx, yy, lz);
                    if (m.isAir()) { run = 0; runP = 0; continue; }
                    if (m.name().endsWith("_BED")) {
                        BlockData bd = s.getBlockData(lx, yy, lz);
                        if (bd instanceof Bed b && b.getPart() == Bed.Part.HEAD) {
                            boolean teto = false;
                            for (int k = 1; k <= 8 && yy + k <= ymax && !teto; k++) { Material t = s.getBlockType(lx, yy + k, lz); teto = t.isOccluding() || t.name().endsWith("_SLAB") || t.name().endsWith("_STAIRS") || t.name().contains("LEAVES"); }
                            if (teto) camas.add(new int[]{x, yy, z});
                        }
                    }
                    if (m.name().endsWith("_DOOR")) { BlockData bd = s.getBlockData(lx, yy, lz); if (bd instanceof Door dr && dr.getHalf() == org.bukkit.block.data.Bisected.Half.BOTTOM) portas.add(new int[]{x, yy, z}); }
                    else if (racaPequena && m.name().endsWith("_TRAPDOOR")) portas.add(new int[]{x, yy, z});   // porta pequena das raças baixas
                    if (d <= Rt + 3 && d >= Rt * 0.55 && (m.name().endsWith("_DOOR") || m.name().endsWith("_FENCE_GATE"))) portao[0] = true;
                    if (OFICINAS.contains(m) && d <= Rt) { oficinas++; tipos.add(m); }
                    if (PLANTAS.contains(m) && d <= Rt) plantas++;
                    if (LUZES.contains(m) && d <= Rt) luzes++;
                    if (m == Material.GOLD_BLOCK && d <= Rt) ouros.add(new int[]{x, yy, z});
                    if (m.name().endsWith("_BANNER")) bandeiras.add(new int[]{x, yy, z});
                    if (feito(m) && m.isSolid()) { nF++; minF = Math.min(minF, yy); maxF = Math.max(maxF, yy); }
                    if (muro(m)) { run++; melhor = Math.max(melhor, run); } else run = 0;
                    if (pedra(m)) { runP++; melhorP = Math.max(melhorP, runP); } else runP = 0;
                }
                long k = ((long) x << 32) ^ (z & 0xffffffffL);
                if (melhor >= 3) runMuro.put(k, melhor);
                if (melhorP >= 3) runPedra.put(k, melhorP);
                if (nF >= 8 && maxF - minF + 1 >= 12 && d <= Rt + 3) altos.add(new int[]{x, z});
            }
        // casas: cama com teto e uma porta a até 7 blocos
        for (int[] c : camas) {
            for (int[] pt : portas) {
                if (Math.abs(pt[0] - c[0]) <= 7 && Math.abs(pt[2] - c[2]) <= 7 && Math.abs(pt[1] - c[1]) <= 3) {
                    casas++;
                    if (casaPermitidaParaCidadao(r, c[0], c[2]) && casaPermitidaParaCidadao(r, pt[0], pt[2])) {
                        ex.portasDeCasa.add(pt);
                    }
                    break;
                }
            }
        }
        // muralha: setores de 5° na faixa da borda
        int setores = 72, cobertos = 0, cobertosP = 0;
        boolean[] sm = new boolean[setores], sp = new boolean[setores];
        for (var en : runMuro.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = (int) (long) en.getKey().intValue();
            int dx = x - r.x, dz = z - r.z; double d = Math.hypot(dx, dz);
            if (d < Rt * 0.55 || d > Rt + 3) continue;
            boolean vizinho = false;
            for (int[] v : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (runMuro.containsKey(((long) (x + v[0]) << 32) ^ ((z + v[1]) & 0xffffffffL))) vizinho = true;
            if (!vizinho) continue;
            int sIdx = (int) Math.floorMod((int) Math.floor((Math.toDegrees(Math.atan2(dz, dx)) + 360) / 5.0), setores);
            sm[sIdx] = true;
            if (runPedra.containsKey(en.getKey())) sp[sIdx] = true;
        }
        for (int i = 0; i < setores; i++) { if (sm[i]) cobertos++; if (sp[i]) cobertosP++; }
        // torres: colunas altas agrupadas
        List<int[]> torres = new ArrayList<>();
        for (int[] a : altos) {
            boolean nova = true;
            for (int[] t : torres) if (Math.hypot(a[0] - t[0], a[1] - t[1]) < 7) { nova = false; break; }
            if (nova) torres.add(a);
        }
        // trono: bloco de ouro com estandarte perto
        int trono = 0, estandartes = 0;
        for (int[] o : ouros) {
            int n = 0;
            for (int[] b : bandeiras) if (Math.abs(b[0] - o[0]) <= 10 && Math.abs(b[2] - o[2]) <= 10 && Math.abs(b[1] - o[1]) <= 6) n++;
            if (n > 0) { trono = 1; estandartes = Math.max(estandartes, n); }
        }
        ex.valores.put("casas", casas);
        ex.valores.put("oficinas", oficinas);
        ex.valores.put("tipos-de-oficina", tipos.size());
        ex.valores.put("plantacoes", plantas);
        ex.valores.put("trono", trono);
        ex.valores.put("luzes", luzes);
        ex.valores.put("muralha", cobertos * 100 / setores);
        ex.valores.put("muralha-de-pedra", cobertosP * 100 / setores);
        ex.valores.put("torres", torres.size());
        ex.valores.put("portao", portao[0] ? 1 : 0);
        ex.valores.put("estandartes-no-trono", estandartes);
        return ex;
    }

    /** Lista de requisitos do próximo nível com o que já existe. */
    public List<Item> itens(Dados.Reino r, Exame ex) {
        List<Item> l = new ArrayList<>();
        requisitos(r.nivel + 1).forEach((k, v) -> l.add(new Item(rotulo(k), ex.get(k), v)));
        return l;
    }

    public boolean construcoesProntas(Dados.Reino r, Exame ex) { return itens(r, ex).stream().allMatch(Item::ok); }

    /** Pode subir para o próximo nível? (usa o último exame; se estiver velho, pede outro e responde não por enquanto). */
    public boolean liberado(Dados.Reino r) {
        if (r.npc || !ativo()) return true;
        Exame ex = exames.get(r.id);
        if (ex == null || System.currentTimeMillis() - ex.quando > 120000) { examinar(r, e -> {}); return false; }
        return construcoesProntas(r, ex) && missao(r, r.nivel + 1).feita();
    }

    /** Locais reais das casas verificadas: a vistoria da ampliação visita essas entradas. */
    public List<Location> locaisDeObra(Dados.Reino r) {
        Exame ex=exames.get(r.id);
        World w=Bukkit.getWorld(r.mundo);
        if(ex==null||w==null)return List.of();
        List<Location> locais=new ArrayList<>();
        for(int[] xyz:ex.portasDeCasa) locais.add(new Location(w,xyz[0]+.5,xyz[1],xyz[2]+.5));
        return locais;
    }

    public boolean ativo() { return p.getConfig().getBoolean("evolucao.exigir-construcoes", true); }

    public void mostrar(Player pl, Dados.Reino r, Exame ex) {
        int alvo = r.nivel + 1;
        pl.sendMessage(Component.text("── " + r.nome + ": de " + Regras.nomeNivel(r.nivel) + " para " + Regras.nomeNivel(alvo) + " ──", NamedTextColor.GOLD));
        pl.sendMessage(Component.text("Construções (dentro do território, raio " + ex.raio + "):", NamedTextColor.YELLOW));
        for (Item i : itens(r, ex))
            pl.sendMessage(Component.text((i.ok() ? " ✔ " : " ✘ ") + i.nome() + ": " + i.tem() + "/" + i.precisa(), i.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
        Missao m = missao(r, alvo);
        pl.sendMessage(Component.text("Missão do reino:", NamedTextColor.YELLOW));
        pl.sendMessage(Component.text((m.feita() ? " ✔ " : " ✘ ") + m.texto(), m.feita() ? NamedTextColor.GREEN : NamedTextColor.RED));
        pl.sendMessage(Component.text(p.materiais.estado(r), NamedTextColor.AQUA));
        Map<String, Integer> falta = r.ampliacaoAlvo==alvo ? Map.of() : p.materiais.faltamComBau(r, alvo);
        pl.sendMessage(Component.text("Materiais: " + (falta.isEmpty() ? "✔ completos" : "faltam " + falta + " (coloque no Baú de Estoque ou /reino depositar)"), falta.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.RED));
        pl.sendMessage(Component.text("Os níveis sobem um de cada vez. Ajuda dos trabalhadores: /reino obra · /reino molde · /reino ajudantes", NamedTextColor.GRAY));
    }

    // ================================================================ obras dos trabalhadores
    record Op(Location l, BlockData d, String custo) {}

    final class Obra {
        final Dados.Reino r; final String nome; final List<Op> fila; int i; final List<UUID> equipe = new ArrayList<>(); boolean avisouFalta;
        org.bukkit.scheduler.BukkitTask tarefa;
        Obra(Dados.Reino r, String nome, List<Op> fila) { this.r = r; this.nome = nome; this.fila = fila; }
    }

    public boolean emObra(Dados.Reino r) { return obras.containsKey(r.id); }

    private void iniciar(Player pl, Dados.Reino r, String nome, List<Op> fila) {
        if (fila.isEmpty()) { pl.sendMessage(Component.text("Nada para fazer nessa obra (o lugar já está pronto ou ocupado por construções).", NamedTextColor.YELLOW)); return; }
        if (obras.containsKey(r.id)) { pl.sendMessage(Component.text("Os trabalhadores já estão numa obra: " + obras.get(r.id).nome + ".", NamedTextColor.YELLOW)); return; }
        Map<String, Integer> custo = new TreeMap<>();
        for (Op o : fila) if (o.custo != null) custo.merge(o.custo, 1, Integer::sum);
        Obra ob = new Obra(r, nome, fila);
        obras.put(r.id, ob);
        if (p.getConfig().getBoolean("construcoes.moradores-constroem", true))
            for (Entity e : p.vida.entidades(r, "cidadao")) if (e instanceof Mob && ob.equipe.size() < 2 && !p.construtor.ocupadoEmObra(e.getUniqueId())) { ob.equipe.add(e.getUniqueId()); p.construtor.reservar(e.getUniqueId()); }
        pl.sendMessage(Component.text("Obra \"" + nome + "\" começou: " + fila.size() + " blocos" + (custo.isEmpty() ? "" : ", custo " + custo) + ". " + ob.equipe.size() + " trabalhador(es) a caminho.", NamedTextColor.GREEN));
        long periodo = Math.max(1, p.getConfig().getLong("construcoes.intervalo-ticks", 4));
        int limite = Math.max(1, p.getConfig().getInt("construcoes.blocos-por-etapa", 12));
        ob.tarefa = Bukkit.getScheduler().runTaskTimer(p, () -> passo(ob, limite), 20L, periodo);
    }

    private void passo(Obra ob, int limite) {
        try {
            int feitos = 0, visitas = 0;
            while (ob.i < ob.fila.size() && feitos < limite && visitas++ < 400) {
                Op o = ob.fila.get(ob.i);
                Block b = o.l().getBlock();
                if (b.getBlockData().equals(o.d())) { ob.i++; continue; }
                if (!Construtor.natural(b.getType()) && !b.getType().isAir()) { ob.i++; continue; }  // nunca desmancha o que é dos jogadores
                if (o.custo() != null) {
                    int tem = ob.r.estoque.getOrDefault(o.custo(), 0);
                    if (tem <= 0) {
                        if (!ob.avisouFalta) { avisar(ob.r, "Obra \"" + ob.nome + "\" parada: falta " + o.custo() + " no estoque do reino (/reino depositar)."); ob.avisouFalta = true; }
                        return;
                    }
                    ob.r.estoque.put(o.custo(), tem - 1);
                    ob.avisouFalta = false;
                }
                b.setBlockData(o.d(), false);
                ob.i++; feitos++;
            }
            if (feitos > 0 && ob.i < ob.fila.size()) {
                Location alvo = ob.fila.get(Math.min(ob.i, ob.fila.size() - 1)).l().clone().add(0.5, 1, 0.5);
                for (UUID id : ob.equipe) if (Bukkit.getEntity(id) instanceof Mob mob) {
                    if(p.rotina!=null&&!p.rotina.moverEmObra(ob.r,mob,alvo))continue;
                    mob.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
                    if (mob.getLocation().distanceSquared(alvo) < 100) { mob.swingMainHand(); p.corpos.balancar(mob); }
                }
                alvo.getWorld().playSound(alvo, Sound.BLOCK_WOOD_PLACE, 0.4f, 1f);
            }
            if (ob.i >= ob.fila.size()) terminar(ob, true);
        } catch (RuntimeException e) { p.getLogger().log(Level.WARNING, "Obra interrompida", e); terminar(ob, false); }
    }

    private void terminar(Obra ob, boolean ok) {
        if (ob.tarefa != null) ob.tarefa.cancel();
        obras.remove(ob.r.id);
        for (UUID id : ob.equipe) { p.construtor.liberar(id); if (Bukkit.getEntity(id) instanceof Mob m) m.getEquipment().setItemInMainHand(null); }
        exames.remove(ob.r.id);
        p.armazem.salvar();
        if (ok) avisar(ob.r, "Os trabalhadores terminaram a obra \"" + ob.nome + "\".");
    }

    public void pararTudo() { for (Obra o : new ArrayList<>(obras.values())) terminar(o, false); salvar(); }

    private void avisar(Dados.Reino r, String msg) {
        for (UUID u : r.membros) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(Component.text(msg, NamedTextColor.GOLD)); }
    }

    private static String custoDe(Material m) {
        if (m.isAir() || m == Material.WATER || m == Material.DIRT_PATH || m == Material.FARMLAND || m.name().endsWith("_SEEDS") || m == Material.WHEAT) return null;
        return madeira(m) || m.name().contains("OAK") || m.name().contains("SPRUCE") || m.name().contains("BIRCH") || m.name().contains("WOOL") ? "madeira" : "pedra";
    }

    private Block chao(World w, int x, int z) {
        Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        while (b.getY() > w.getMinHeight() && (Tag.LOGS.isTagged(b.getType()) || !b.getType().isSolid() && !b.isLiquid())) b = b.getRelative(BlockFace.DOWN);
        return b;
    }

    private boolean noTerritorio(Dados.Reino r, Location l) {
        return l.getWorld().getName().equals(r.mundo) && Math.hypot(l.getX() - r.x, l.getZ() - r.z) <= r.raio();
    }

    /** A — estradas das casas até o centro, de 3 de largura, seguindo o chão. */
    private List<Op> estradas(Dados.Reino r, Exame ex) {
        World w = Bukkit.getWorld(r.mundo);
        List<Op> fila = new ArrayList<>();
        Set<String> feitos = new HashSet<>();
        for (int[] pt : ex.portasDeCasa) {
            int passos = Math.max(Math.abs(pt[0] - r.x), Math.abs(pt[2] - r.z));
            boolean eixoX = Math.abs(pt[0] - r.x) >= Math.abs(pt[2] - r.z);
            for (int i = 0; i <= passos; i++) {
                int x = r.x + (pt[0] - r.x) * i / Math.max(1, passos), z = r.z + (pt[2] - r.z) * i / Math.max(1, passos);
                for (int s = -1; s <= 1; s++) {
                    int xx = x + (eixoX ? 0 : s), zz = z + (eixoX ? s : 0);
                    if (!feitos.add(xx + "," + zz)) continue;
                    Block c = chao(w, xx, zz);
                    Material m = c.getType();
                    Material novo = switch (m) {
                        case GRASS_BLOCK, DIRT, COARSE_DIRT, PODZOL, MYCELIUM, ROOTED_DIRT -> Material.DIRT_PATH;
                        case SAND, RED_SAND, GRAVEL -> Material.SMOOTH_SANDSTONE;
                        case WATER -> Material.SPRUCE_PLANKS;
                        case STONE, ANDESITE, DIORITE, GRANITE, TUFF, DEEPSLATE -> Material.COBBLESTONE;
                        default -> null;
                    };
                    if (novo == null) continue;
                    fila.add(new Op(c.getLocation(), novo.createBlockData(), novo == Material.COBBLESTONE || novo == Material.SMOOTH_SANDSTONE ? "pedra" : novo == Material.SPRUCE_PLANKS ? "madeira" : null));
                    Block acima = c.getRelative(BlockFace.UP);
                    if (!acima.getType().isAir() && !acima.getType().isSolid() && Construtor.natural(acima.getType())) fila.add(new Op(acima.getLocation(), Material.AIR.createBlockData(), null));
                }
            }
        }
        return fila;
    }

    /** A — postes com lampião ao longo das estradas e num anel em volta do centro. */
    private List<Op> luzes(Dados.Reino r, Exame ex) {
        World w = Bukkit.getWorld(r.mundo);
        List<int[]> pontos = new ArrayList<>();
        for (int[] pt : ex.portasDeCasa) {
            double dist = Math.hypot(pt[0] - r.x, pt[2] - r.z);
            for (double t = 8; t < dist - 3; t += 8) {
                double f = t / dist;
                int x = (int) Math.round(r.x + (pt[0] - r.x) * f), z = (int) Math.round(r.z + (pt[2] - r.z) * f);
                boolean eixoX = Math.abs(pt[0] - r.x) >= Math.abs(pt[2] - r.z);
                pontos.add(new int[]{x + (eixoX ? 0 : 2), z + (eixoX ? 2 : 0)});
            }
        }
        int R = Math.max(8, r.raio() / 2);
        for (int k = 0; k < 360; k += 30) pontos.add(new int[]{r.x + (int) Math.round(Math.cos(Math.toRadians(k)) * R), r.z + (int) Math.round(Math.sin(Math.toRadians(k)) * R)});
        List<Op> fila = new ArrayList<>();
        for (int[] pt : pontos) {
            Block c = chao(w, pt[0], pt[1]);
            if (c.isLiquid()) continue;
            Block b1 = c.getRelative(BlockFace.UP), b2 = b1.getRelative(BlockFace.UP), b3 = b2.getRelative(BlockFace.UP);
            if (!Construtor.natural(b1.getType()) || !Construtor.natural(b2.getType()) || !Construtor.natural(b3.getType())) continue;
            if (b1.getType().isSolid() || b2.getType().isSolid()) continue;
            fila.add(new Op(b1.getLocation(), Material.SPRUCE_FENCE.createBlockData(), "madeira"));
            fila.add(new Op(b2.getLocation(), Material.SPRUCE_FENCE.createBlockData(), "madeira"));
            fila.add(new Op(b3.getLocation(), Material.LANTERN.createBlockData(), "pedra"));
        }
        return fila;
    }

    /** A — paliçada de troncos na borda do território, com passagens onde as estradas cruzam. */
    private List<Op> palicada(Dados.Reino r, Exame ex) {
        World w = Bukkit.getWorld(r.mundo);
        int R = r.raio() - 2;
        List<Double> passagens = new ArrayList<>();
        passagens.add(Math.PI / 2);  // sul
        for (int[] pt : ex.portasDeCasa) passagens.add(Math.atan2(pt[2] - r.z, pt[0] - r.x));
        List<Op> fila = new ArrayList<>();
        Set<String> feitos = new HashSet<>();
        for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = -R - 1; dz <= R + 1; dz++) {
            double d = Math.hypot(dx, dz);
            if (d < R - 0.5 || d > R + 0.5) continue;
            double a = Math.atan2(dz, dx);
            boolean passagem = false;
            for (double pa : passagens) { double dif = Math.abs(Math.atan2(Math.sin(a - pa), Math.cos(a - pa))); if (dif * R < 2.0) passagem = true; }
            if (passagem || !feitos.add(dx + "," + dz)) continue;
            Block c = chao(w, r.x + dx, r.z + dz);
            if (!Construtor.natural(c.getType())) continue;
            Block b = c;
            if (c.isLiquid()) { fila.add(new Op(c.getLocation(), Material.SPRUCE_LOG.createBlockData(), "madeira")); }
            for (int k = 1; k <= 4; k++) {
                b = c.getRelative(BlockFace.UP, k);
                if (!Construtor.natural(b.getType())) break;
                fila.add(new Op(b.getLocation(), (k == 4 ? ((dx + dz) % 2 == 0 ? Material.SPRUCE_FENCE : Material.AIR) : Material.SPRUCE_LOG).createBlockData(), k == 4 && (dx + dz) % 2 != 0 ? null : "madeira"));
            }
        }
        fila.sort(Comparator.comparingDouble(o -> Math.atan2(o.l().getZ() - r.z, o.l().getX() - r.x)));
        return fila;
    }

    /** A — fazenda 9x9 onde o jogador está: terra arada, água no meio, trigo e cerca. */
    private List<Op> fazenda(Dados.Reino r, Location l) {
        World w = l.getWorld();
        int cx = l.getBlockX(), cz = l.getBlockZ(), y0 = chao(w, cx, cz).getY();
        List<Op> fila = new ArrayList<>();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int x = cx + dx, z = cz + dz;
            Block c = w.getBlockAt(x, y0, z);
            if (!Construtor.natural(c.getType())) continue;
            boolean borda = Math.abs(dx) == 4 || Math.abs(dz) == 4;
            for (int k = 1; k <= 3; k++) { Block a = c.getRelative(BlockFace.UP, k); if (!a.getType().isAir() && Construtor.natural(a.getType())) fila.add(new Op(a.getLocation(), Material.AIR.createBlockData(), null)); }
            if (borda) {
                fila.add(new Op(c.getLocation(), Material.COARSE_DIRT.createBlockData(), null));
                boolean entrada = dz == 4 && dx == 0;
                fila.add(new Op(c.getRelative(BlockFace.UP).getLocation(), (entrada ? Material.SPRUCE_FENCE_GATE : Material.SPRUCE_FENCE).createBlockData(), "madeira"));
            } else if (dx == 0 && dz == 0) {
                fila.add(new Op(c.getLocation(), Material.WATER.createBlockData(), null));
                fila.add(new Op(c.getRelative(BlockFace.UP).getLocation(), Material.LILY_PAD.createBlockData(), null));
            } else {
                BlockData terra = Bukkit.createBlockData("farmland[moisture=7]");
                fila.add(new Op(c.getLocation(), terra, null));
                fila.add(new Op(c.getRelative(BlockFace.UP).getLocation(), Bukkit.createBlockData("wheat[age=0]"), "comida"));
            }
        }
        fila.add(new Op(w.getBlockAt(cx + 4, y0 + 2, cz + 4).getLocation(), Material.LANTERN.createBlockData(), "pedra"));
        return fila;
    }

    // ================================================================ B — moldes
    private String pm(Dados.Reino r) { return "reinos." + r.id + ".moldes"; }

    private void moldeSalvar(Player pl, Dados.Reino r, String nome) {
        Location[] s = selecao.get(pl.getUniqueId());
        if (s == null || s[0] == null || s[1] == null) { pl.sendMessage(Component.text("Marque os dois cantos antes: /reino molde canto1 e /reino molde canto2 (em pé nos cantos opostos da construção).", NamedTextColor.RED)); return; }
        if (!s[0].getWorld().equals(s[1].getWorld())) return;
        int x0 = Math.min(s[0].getBlockX(), s[1].getBlockX()), x1 = Math.max(s[0].getBlockX(), s[1].getBlockX());
        int y0 = Math.min(s[0].getBlockY(), s[1].getBlockY()), y1 = Math.max(s[0].getBlockY(), s[1].getBlockY());
        int z0 = Math.min(s[0].getBlockZ(), s[1].getBlockZ()), z1 = Math.max(s[0].getBlockZ(), s[1].getBlockZ());
        y1 = Math.max(y1, y0 + 12);
        int max = p.getConfig().getInt("evolucao.molde-tamanho-maximo", 21);
        if (x1 - x0 + 1 > max || z1 - z0 + 1 > max || y1 - y0 + 1 > 32) { pl.sendMessage(Component.text("Molde grande demais (máximo " + max + "x32x" + max + ").", NamedTextColor.RED)); return; }
        List<String> l = new ArrayList<>();
        int topo = y0;
        for (int x = x0; x <= x1; x++) for (int yy = y0; yy <= y1; yy++) for (int z = z0; z <= z1; z++) {
            Block b = s[0].getWorld().getBlockAt(x, yy, z);
            if (b.getType().isAir() || Construtor.natural(b.getType())) continue;
            if (b.getType().name().contains("SHULKER") || b.getType() == Material.SPAWNER || b.getType() == Material.BEDROCK) continue;
            l.add((x - x0) + "," + (yy - y0) + "," + (z - z0) + "|" + b.getBlockData().getAsString());
            topo = Math.max(topo, yy);
        }
        if (l.size() < 8) { pl.sendMessage(Component.text("Quase nada construído entre os cantos.", NamedTextColor.RED)); return; }
        String chave = pm(r) + "." + nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        y.set(chave + ".tamanho", (x1 - x0 + 1) + "," + (topo - y0 + 1) + "," + (z1 - z0 + 1));
        y.set(chave + ".blocos", l);
        salvar();
        pl.sendMessage(Component.text("Molde \"" + nome + "\" salvo: " + l.size() + " blocos. Para copiar: fique onde quer a frente da nova construção, olhando para onde ela deve ficar, e use /reino molde construir " + nome, NamedTextColor.GREEN));
    }

    private void moldeConstruir(Player pl, Dados.Reino r, String nome) {
        String chave = pm(r) + "." + nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        List<String> l = y.getStringList(chave + ".blocos");
        if (l.isEmpty()) { pl.sendMessage(Component.text("Molde não encontrado. /reino molde lista", NamedTextColor.RED)); return; }
        String[] tam = y.getString(chave + ".tamanho", "1,1,1").split(",");
        int sx = Integer.parseInt(tam[0]), sy = Integer.parseInt(tam[1]), sz = Integer.parseInt(tam[2]);
        Location base = pl.getLocation();
        if (!noTerritorio(r, base)) { pl.sendMessage(Component.text("Fique dentro do território do reino.", NamedTextColor.RED)); return; }
        // giro pelo olhar: a construção fica à frente do jogador
        float yaw = Math.floorMod(Math.round(base.getYaw() / 90f), 4) * 90f;
        int giro = Math.floorMod(Math.round(yaw / 90f), 4);  // 0 sul, 1 oeste, 2 norte, 3 leste
        StructureRotation rot = switch (giro) { case 1 -> StructureRotation.CLOCKWISE_90; case 2 -> StructureRotation.CLOCKWISE_180; case 3 -> StructureRotation.COUNTERCLOCKWISE_90; default -> StructureRotation.NONE; };
        World w = base.getWorld();
        int ox = base.getBlockX(), oz = base.getBlockZ();
        int y0 = chao(w, ox, oz).getY() + 1;
        // origem: a construção começa 2 blocos à frente, centrada no jogador
        int[] frente = switch (giro) { case 1 -> new int[]{-1, 0}; case 2 -> new int[]{0, -1}; case 3 -> new int[]{1, 0}; default -> new int[]{0, 1}; };
        List<Op> fila = new ArrayList<>();
        Map<String, Op> pos = new LinkedHashMap<>();
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (String s : l) {
            String[] a = s.split("\\|", 2);
            String[] c = a[0].split(",");
            int dx = Integer.parseInt(c[0]) - sx / 2, dy = Integer.parseInt(c[1]), dz = Integer.parseInt(c[2]);
            int rx, rz;
            switch (giro) {
                case 1 -> { rx = -dz; rz = dx; }
                case 2 -> { rx = -dx; rz = -dz; }
                case 3 -> { rx = dz; rz = -dx; }
                default -> { rx = dx; rz = dz; }
            }
            int x = ox + frente[0] * 2 + rx + (giro == 1 ? -0 : 0), z = oz + frente[1] * 2 + rz;
            BlockData bd;
            try { bd = Bukkit.createBlockData(a[1]); } catch (IllegalArgumentException ex) { continue; }
            bd.rotate(rot);
            Location loc = new Location(w, x, y0 + dy, z);
            if (!noTerritorio(r, loc)) { pl.sendMessage(Component.text("A cópia sairia do território. Chegue mais para dentro.", NamedTextColor.RED)); return; }
            pos.put(x + "," + (y0 + dy) + "," + z, new Op(loc, bd, custoDe(bd.getMaterial())));
            minX = Math.min(minX, x); maxX = Math.max(maxX, x); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
        }
        // conferir se não há construção de jogador no caminho
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) for (int yy = y0; yy < y0 + sy; yy++) {
            Block b = w.getBlockAt(x, yy, z);
            if (!b.getType().isAir() && !Construtor.natural(b.getType())) { pl.sendMessage(Component.text("Tem construção no caminho em " + x + " " + yy + " " + z + ". Escolha um lugar livre.", NamedTextColor.RED)); return; }
        }
        // fundação e limpeza
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            for (int yy = y0 - 1, k = 0; k < 8; yy--, k++) {
                Block b = w.getBlockAt(x, yy, z);
                if (b.getType().isSolid() && !Tag.LEAVES.isTagged(b.getType()) && !Tag.LOGS.isTagged(b.getType())) break;
                fila.add(new Op(b.getLocation(), Material.COBBLESTONE.createBlockData(), "pedra"));
            }
            for (int yy = y0; yy < y0 + sy + 2; yy++) {
                Block b = w.getBlockAt(x, yy, z);
                if (!b.getType().isAir() && !pos.containsKey(x + "," + yy + "," + z)) fila.add(new Op(b.getLocation(), Material.AIR.createBlockData(), null));
            }
        }
        // de baixo para cima; portas, camas e coisas presas depois
        List<Op> corpo = new ArrayList<>(pos.values());
        corpo.sort(Comparator.comparingInt((Op o) -> o.l().getBlockY()).thenComparingInt(o -> o.d().getMaterial().isSolid() ? 0 : 1));
        fila.addAll(corpo);
        iniciar(pl, r, "molde " + nome, fila);
    }

    // ================================================================ C — ajudantes de obra
    private String pa(Dados.Reino r) { return "reinos." + r.id + ".ajudantes"; }

    private void ajudantes() {
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc || !y.getBoolean(pa(r) + ".ligado", false)) continue;
            String loc = y.getString(pa(r) + ".bau");
            if (loc == null) continue;
            String[] a = loc.split(",");
            World w = Bukkit.getWorld(a[0]);
            if (w == null || !w.isChunkLoaded(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[3]) >> 4)) continue;
            Block b = w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
            if (!(b.getState() instanceof Chest bau)) continue;
            int lote = p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32);
            int[] levar = {Math.min(lote, r.estoque.getOrDefault("madeira", 0)), Math.min(lote, r.estoque.getOrDefault("pedra", 0))};
            Material[] itens = {Material.OAK_PLANKS, Material.COBBLESTONE};
            String[] cat = {"madeira", "pedra"};
            boolean entregou = false;
            for (int i = 0; i < 2; i++) {
                if (levar[i] <= 0) continue;
                var sobra = bau.getInventory().addItem(new ItemStack(itens[i], levar[i]));
                int entregue = levar[i] - sobra.values().stream().mapToInt(ItemStack::getAmount).sum();
                if (entregue > 0) { r.estoque.merge(cat[i], -entregue, Integer::sum); entregou = true; }
            }
            if (entregou) {
                w.playSound(b.getLocation(), Sound.BLOCK_BARREL_CLOSE, 0.6f, 1f);
                for (Entity e : p.vida.entidades(r, "cidadao"))
                    if (e instanceof Mob m && !p.construtor.ocupadoEmObra(e.getUniqueId()) && !p.trabalho.ocupado(e.getUniqueId()) && m.getLocation().distanceSquared(b.getLocation()) < 48 * 48) { p.rotina.moverEmObra(r,m,b.getLocation().add(0.5, 1, 0.5)); break; }
            }
        }
    }

    private void invalidar(Location l) {
        for (Dados.Reino reino : p.armazem.reinos.values()) {
            if (noTerritorio(reino, l)) {
                // Marca o cache como vencido sem apagá-lo: evita casasDetectadas() cair para 0 e deletar trabalhadores!
                Exame atual = exames.get(reino.id);
                if (atual != null) atual.quando = 0L;
                revisoes.merge(reino.id, 1, Integer::sum);
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void quebrar(org.bukkit.event.block.BlockBreakEvent e){invalidar(e.getBlock().getLocation());}

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colocar(BlockPlaceEvent e) {
        invalidar(e.getBlock().getLocation());
        Player pl = e.getPlayer();
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null || !y.getBoolean(pa(r) + ".ligado", false) || !noTerritorio(r, e.getBlock().getLocation())) return;
        pl.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 200, 0, true, false, true));
    }

    // ================================================================ comandos
    /** /reino requisitos | obra | molde | ajudantes */
    public void comando(Player pl, Dados.Reino r, String sub, String[] a) {
        if (r == null) { pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED)); return; }
        boolean rei = pl.getUniqueId().equals(r.dono);
        switch (sub) {
            case "requisitos" -> { pl.sendMessage(Component.text("Examinando o território…", NamedTextColor.GRAY)); examinar(r, ex -> mostrar(pl, r, ex), true); }
            case "obra" -> {
                String tipo = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                if (tipo.equals("parar")) { Obra o = obras.get(r.id); if (o != null) { terminar(o, false); pl.sendMessage(Component.text("Obra parada.", NamedTextColor.YELLOW)); } return; }
                if (!rei) { pl.sendMessage(Component.text("Só o soberano dá ordens de obra.", NamedTextColor.RED)); return; }
                if (r.npc) return;
                switch (tipo) {
                    case "estradas" -> examinar(r, ex -> { if (ex.portasDeCasa.isEmpty()) pl.sendMessage(Component.text("Nenhuma casa encontrada ainda (cama com teto e porta).", NamedTextColor.YELLOW)); else iniciar(pl, r, "estradas", estradas(r, ex)); });
                    case "luzes" -> examinar(r, ex -> iniciar(pl, r, "luzes", luzes(r, ex)));
                    case "palicada" -> examinar(r, ex -> iniciar(pl, r, "paliçada", palicada(r, ex)));
                    case "fazenda" -> { if (!noTerritorio(r, pl.getLocation())) { pl.sendMessage(Component.text("Fique dentro do território.", NamedTextColor.RED)); return; } iniciar(pl, r, "fazenda", fazenda(r, pl.getLocation())); }
                    default -> {
                        pl.sendMessage(Component.text("Obras dos trabalhadores (gastam o estoque do reino):", NamedTextColor.GOLD));
                        pl.sendMessage(Component.text("/reino obra estradas · liga as portas das casas ao centro", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("/reino obra luzes · postes com lampião nas estradas e em volta do centro", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("/reino obra palicada · paliçada de troncos na borda do território", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("/reino obra fazenda · fazenda 9x9 onde você está", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("/reino obra parar · " + (obras.containsKey(r.id) ? "em andamento: " + obras.get(r.id).nome + " (" + obras.get(r.id).i * 100 / Math.max(1, obras.get(r.id).fila.size()) + "%)" : "nenhuma obra agora"), NamedTextColor.GRAY));
                    }
                }
            }
            case "molde" -> {
                String acao = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                switch (acao) {
                    case "canto1", "canto2" -> {
                        if (!noTerritorio(r, pl.getLocation())) { pl.sendMessage(Component.text("Fique dentro do território.", NamedTextColor.RED)); return; }
                        Location[] s = selecao.computeIfAbsent(pl.getUniqueId(), k -> new Location[2]);
                        Location l = pl.getLocation().getBlock().getLocation();
                        if (l.getBlock().getRelative(BlockFace.DOWN).getType().isSolid()) l.add(0, -1, 0);
                        s[acao.equals("canto1") ? 0 : 1] = l;
                        pl.sendMessage(Component.text("Canto " + acao.charAt(5) + " marcado em " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + ".", NamedTextColor.GREEN));
                    }
                    case "salvar" -> { if (!rei) { pl.sendMessage(Component.text("Só o soberano salva moldes.", NamedTextColor.RED)); return; } moldeSalvar(pl, r, a.length > 2 ? a[2] : "casa"); }
                    case "construir" -> { if (!rei) { pl.sendMessage(Component.text("Só o soberano manda construir.", NamedTextColor.RED)); return; } moldeConstruir(pl, r, a.length > 2 ? a[2] : "casa"); }
                    case "apagar" -> { if (!rei) return; y.set(pm(r) + "." + (a.length > 2 ? a[2] : ""), null); salvar(); pl.sendMessage(Component.text("Molde apagado.", NamedTextColor.YELLOW)); }
                    case "lista" -> {
                        ConfigurationSection s = y.getConfigurationSection(pm(r));
                        pl.sendMessage(Component.text("Moldes: " + (s == null || s.getKeys(false).isEmpty() ? "nenhum" : String.join(", ", s.getKeys(false))), NamedTextColor.GOLD));
                    }
                    default -> {
                        pl.sendMessage(Component.text("Moldes: construa uma vez, os trabalhadores copiam.", NamedTextColor.GOLD));
                        pl.sendMessage(Component.text("1) /reino molde canto1 e /reino molde canto2 em cantos opostos do chão da construção", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("2) /reino molde salvar <nome>", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("3) No lugar novo, olhe para onde a construção deve ficar: /reino molde construir <nome>", NamedTextColor.YELLOW));
                        pl.sendMessage(Component.text("/reino molde lista · /reino molde apagar <nome> · baús são copiados vazios", NamedTextColor.GRAY));
                    }
                }
            }
            case "ajudantes" -> {
                String acao = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                if (!rei && !acao.isEmpty()) { pl.sendMessage(Component.text("Só o soberano organiza os ajudantes.", NamedTextColor.RED)); return; }
                switch (acao) {
                    case "bau" -> {
                        Block b = pl.getTargetBlockExact(6);
                        if (b == null || !(b.getState() instanceof Chest) || !noTerritorio(r, b.getLocation())) { pl.sendMessage(Component.text("Olhe para um baú dentro do território.", NamedTextColor.RED)); return; }
                        y.set(pa(r) + ".bau", b.getWorld().getName() + "," + b.getX() + "," + b.getY() + "," + b.getZ());
                        y.set(pa(r) + ".ligado", true); salvar();
                        pl.sendMessage(Component.text("Baú da obra definido. A cada minuto os ajudantes trazem até " + p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32) + " tábuas e " + p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32) + " pedregulhos do estoque do reino. Quem constrói no território ganha Pressa.", NamedTextColor.GREEN));
                    }
                    case "ligar", "desligar" -> { y.set(pa(r) + ".ligado", acao.equals("ligar")); salvar(); pl.sendMessage(Component.text("Ajudantes de obra " + (acao.equals("ligar") ? "ligados." : "desligados."), NamedTextColor.YELLOW)); }
                    default -> {
                        boolean on = y.getBoolean(pa(r) + ".ligado", false);
                        pl.sendMessage(Component.text("Ajudantes de obra: " + (on ? "ligados" : "desligados") + (y.getString(pa(r) + ".bau") == null ? " · sem baú" : " · baú em " + y.getString(pa(r) + ".bau")), NamedTextColor.GOLD));
                        pl.sendMessage(Component.text("/reino ajudantes bau (olhando para um baú) · /reino ajudantes ligar|desligar", NamedTextColor.YELLOW));
                    }
                }
            }
            default -> {}
        }
    }

    public static List<String> sugestoes(String sub, int arg) {
        return switch (sub) {
            case "obra" -> arg == 1 ? List.of("estradas", "luzes", "palicada", "fazenda", "parar") : List.of();
            case "molde" -> arg == 1 ? List.of("canto1", "canto2", "salvar", "construir", "lista", "apagar") : List.of();
            case "ajudantes" -> arg == 1 ? List.of("bau", "ligar", "desligar") : List.of();
            default -> List.of();
        };
    }
}
