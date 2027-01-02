package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.dados.ArquivoAtomico;
import br.reinos.modelo.Dados;
import br.reinos.regras.Moradias;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.ToIntBiFunction;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Bisected.Half;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Bed.Part;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public final class Evolucao implements Listener {
   public static final long OBRA_PAUSA_LIBERAR_MS = 60000L;
   public static final long OBRA_PAUSA_ENCERRAR_MS = 300000L;
   private final ReinosPlugin p;
   private final File arquivo;
   private final YamlConfiguration y;
   private final Map<String, Evolucao.Exame> exames = new HashMap<>();
   private final Set<String> examinando = new HashSet<>();
   private final Map<String, Integer> revisoes = new HashMap<>();
   private final Map<String, Evolucao.Obra> obras = new HashMap<>();
   private final Map<UUID, Location[]> selecao = new HashMap<>();
   private static final Set<Material> OFICINAS = EnumSet.of(
      Material.BLAST_FURNACE,
      Material.SMOKER,
      Material.CARTOGRAPHY_TABLE,
      Material.BREWING_STAND,
      Material.COMPOSTER,
      Material.BARREL,
      Material.FLETCHING_TABLE,
      Material.CAULDRON,
      Material.LECTERN,
      Material.STONECUTTER,
      Material.LOOM,
      Material.SMITHING_TABLE,
      Material.GRINDSTONE,
      Material.FURNACE,
      Material.CRAFTING_TABLE,
      Material.ANVIL
   );
   private static final Set<Material> PLANTAS = EnumSet.of(
      Material.WHEAT,
      Material.CARROTS,
      Material.POTATOES,
      Material.BEETROOTS,
      Material.MELON_STEM,
      Material.PUMPKIN_STEM,
      Material.NETHER_WART,
      Material.SWEET_BERRY_BUSH,
      Material.COCOA,
      Material.ATTACHED_MELON_STEM,
      Material.ATTACHED_PUMPKIN_STEM,
      Material.KELP,
      Material.KELP_PLANT
   );
   private static final Set<Material> LUZES = EnumSet.of(
      Material.LANTERN,
      Material.SOUL_LANTERN,
      Material.TORCH,
      Material.WALL_TORCH,
      Material.SOUL_TORCH,
      Material.SOUL_WALL_TORCH,
      Material.GLOWSTONE,
      Material.SEA_LANTERN,
      Material.SHROOMLIGHT,
      Material.CAMPFIRE,
      Material.SOUL_CAMPFIRE,
      Material.JACK_O_LANTERN,
      Material.REDSTONE_LAMP,
      Material.END_ROD,
      Material.OCHRE_FROGLIGHT,
      Material.VERDANT_FROGLIGHT,
      Material.PEARLESCENT_FROGLIGHT,
      Material.COPPER_BULB
   );

   public Evolucao(ReinosPlugin p) {
      this.p = p;
      this.arquivo = new File(p.getDataFolder(), "evolucao.yml");
      this.y = YamlConfiguration.loadConfiguration(this.arquivo);
      Bukkit.getPluginManager().registerEvents(this, p);
      Bukkit.getScheduler().runTaskTimer(p, this::ajudantes, 1200L, 1200L);
      Bukkit.getScheduler().runTaskTimer(p, this::salvar, 6000L, 6000L);
   }

   public void salvar() {
      try {
         ArquivoAtomico.salvar(this.y, this.arquivo);
      } catch (IOException var2) {
         this.p.getLogger().log(Level.SEVERE, "Falha ao salvar evolucao.yml", (Throwable)var2);
      }
   }

   public static Map<String, Integer> requisitos(int alvo) {
      Map<String, Integer> m = new LinkedHashMap<>();
      switch (alvo) {
         case 2:
            m.put("casas", 4);
            m.put("oficinas", 2);
            m.put("plantacoes", 16);
            break;
         case 3:
            m.put("casas", 6);
            m.put("tipos-de-oficina", 5);
            m.put("trono", 1);
            m.put("luzes", 20);
            break;
         case 4:
            m.put("casas", 8);
            m.put("muralha", 60);
            m.put("torres", 2);
            m.put("portao", 1);
            break;
         case 5:
            m.put("casas", 10);
            m.put("muralha-de-pedra", 95);
            m.put("torres", 4);
            m.put("estandartes-no-trono", 4);
            break;
         default:
            m.put("casas", 10 + 2 * (alvo - 5));
            m.put("muralha-de-pedra", 95);
            m.put("torres", 4 + (alvo - 5));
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

   private int progresso(Dados.Reino r, UUID u, String tipo) {
      return Math.max(0, this.p.eventos.contador(u, tipo) - r.objetivosBase.getOrDefault(u + ":" + tipo, 0));
   }

   public void registrarNovaEtapa(Dados.Reino r) {
      if (this.p.eventos != null) {
         for (UUID u : this.p.armazem.jogadores.keySet()) {
            for (String tipo : List.of("pedidos", "negocios", "escoltas", "bandidos")) {
               r.objetivosBase.put(u + ":" + tipo, this.p.eventos.contador(u, tipo));
            }
         }
      }
   }

   public Evolucao.Missao missao(Dados.Reino r, int alvo) {
      int pedidos = 0;
      int negocios = 0;
      int escoltas = 0;
      int bandidos = 0;
      if (this.p.eventos != null) {
         for (UUID u : r.membros) {
            pedidos += this.progresso(r, u, "pedidos");
            negocios += this.progresso(r, u, "negocios");
            escoltas += this.progresso(r, u, "escoltas");
            bandidos += this.progresso(r, u, "bandidos");
         }
      }

      int aliancas = 0;
      boolean acordo = false;

      for (Dados.Reino o : this.p.armazem.reinos.values()) {
         if (o != r) {
            Mundo.Relacao rel = this.p.armazem.relacao(r.id, o.id);
            if (rel == Mundo.Relacao.ALIANCA) {
               aliancas++;
               acordo = true;
            }

            if (rel == Mundo.Relacao.TREGUA) {
               acordo = true;
            }
         }
      }
      return switch (alvo) {
         case 2 -> new Evolucao.Missao("Atender 3 pedidos dos cidadãos (" + Math.min(pedidos, 3) + "/3)", pedidos >= 3);
         case 3 -> new Evolucao.Missao(
            "Negociar nesta etapa ou manter um acordo/aliança com outro reino" + (negocios <= 0 && !acordo ? "" : " ✔"), negocios > 0 || acordo
         );
         case 4 -> new Evolucao.Missao(
            "Defesa: 5 patrulhas completas dos guardas ("
               + Math.min(r.patrulhasEtapa, 5)
               + "/5), vencer invasão nesta etapa ou derrotar 5 salteadores ("
               + Math.min(bandidos, 5)
               + "/5)",
            r.patrulhasEtapa >= 5 || r.raidVencidaEm > r.nivelDesde || bandidos >= 5
         );
         case 5 -> new Evolucao.Missao(
            "Ter 2 aliados ao mesmo tempo (" + aliancas + "/2) ou escoltar 3 caravanas (" + Math.min(escoltas, 3) + "/3)", aliancas >= 2 || escoltas >= 3
         );
         default -> new Evolucao.Missao("Ter 2 aliados ao mesmo tempo (" + aliancas + "/2)", aliancas >= 2);
      };
   }

   static boolean feito(Material m) {
      return !Construtor.natural(m);
   }

   static boolean madeira(Material m) {
      String n = m.name();
      return n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_PLANKS") || n.endsWith("_FENCE") || n.endsWith("_STEM") || n.endsWith("_HYPHAE");
   }

   static boolean pedra(Material m) {
      String n = m.name();
      return m.isSolid()
         && feito(m)
         && !madeira(m)
         && (
            n.contains("BRICK")
               || n.contains("COBBLE")
               || n.contains("STONE")
               || n.contains("DEEPSLATE")
               || n.contains("BLACKSTONE")
               || n.contains("SANDSTONE")
               || n.contains("ANDESITE")
               || n.contains("GRANITE")
               || n.contains("DIORITE")
               || n.contains("TUFF")
               || n.contains("PRISMARINE")
               || n.contains("BASALT")
               || n.contains("QUARTZ")
               || n.contains("CALCITE")
               || n.contains("TERRACOTTA")
               || n.contains("CONCRETE")
               || n.endsWith("_WALL")
         );
   }

   static boolean muro(Material m) {
      return (m.isSolid() || m.name().endsWith("_WALL") || m.name().endsWith("_FENCE")) && (feito(m) || madeira(m)) && !m.name().contains("LEAVES");
   }

   public void examinar(Dados.Reino r, Consumer<Evolucao.Exame> fim) {
      this.examinar(r, fim, false);
   }

   public static boolean dentroDeZona(String zona, int x, int z) {
      if (zona != null && !zona.isBlank()) {
         String[] pts = zona.split(",");
         if (pts.length < 4) {
            return false;
         } else {
            try {
               int zx = Integer.parseInt(pts[0].trim());
               int zz = Integer.parseInt(pts[2].trim());
               int zr = Math.max(1, Integer.parseInt(pts[3].trim()));
               return Math.hypot(x - zx, z - zz) <= zr;
            } catch (NumberFormatException var7) {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public static boolean dentroDeCasaPrivada(Dados.Reino r, int x, int z) {
      if (r != null && !r.casasPrivadas.isEmpty()) {
         for (String zPriv : r.casasPrivadas) {
            if (dentroDeZona(zPriv, x, z)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean casaPermitidaParaCidadao(Dados.Reino r, int x, int z) {
      if (r == null) {
         return true;
      } else if (dentroDeCasaPrivada(r, x, z)) {
         return false;
      } else {
         Map<String, String> bairros = r.todosBairrosCidadaos();
         if (bairros.isEmpty()) {
            return true;
         }
         for (String zona : bairros.values()) {
            if (dentroDeZona(zona, x, z)) {
               return true;
            }
         }
         return false;
      }
   }

   public void invalidarExame(Dados.Reino r) {
      if (r != null) {
         this.revisoes.merge(r.id, 1, Integer::sum);
         this.examinar(r, e -> {}, true);
      }
   }

   public int casasDetectadas(Dados.Reino r) {
      Evolucao.Exame c = this.exames.get(r.id);
      if (c == null || System.currentTimeMillis() - c.quando > 15000L) {
         this.examinar(r, e -> {});
      }

      return c != null ? c.portasDeCasa.size() : Math.max(0, r.casasConstruidas);
   }

   /** Fonte única de verdade para moradias válidas dos cidadãos (portas vanilla + todas as portas raciais). */
   public int casasParaCidadaos(Dados.Reino r) {
      if (r == null) {
         return 0;
      }
      return this.casasDetectadas(r);
   }

   public static boolean racaPequena(Raca r) {
      return r == Raca.FADA || r == Raca.GNOMO || r == Raca.ANAO || r == Raca.GOBLIN;
   }

   public static boolean ehTetoValido(Material t) {
      if (t == null || t.isAir()) {
         return false;
      }
      String n = t.name();
      return t.isOccluding()
         || n.endsWith("_SLAB")
         || n.endsWith("_STAIRS")
         || n.contains("LEAVES")
         || n.contains("GLASS")
         || n.endsWith("_TRAPDOOR");
   }

   public static int contarCasasParaCidadaos(Dados.Reino r, List<int[]> camas, List<Evolucao.PortaCustomizada> portas) {
      List<int[]> portasCidadaos = new ArrayList<>();
      contarCasas(r, camas, portas, portasCidadaos);
      return portasCidadaos.size();
   }

   public static int limiteCidadaosPorCasas(int baseCidadaos, boolean npc, boolean exigirCasa, int casasCidadaos) {
      int base = Math.max(0, baseCidadaos);
      return !npc && exigirCasa ? Math.min(base, Math.max(0, casasCidadaos)) : base;
   }

   public static Location pontoSeguroPertoDePorta(World w, int px, int py, int pz, boolean pequena) {
      if (w == null || !w.isChunkLoaded(px >> 4, pz >> 4)) {
         return null;
      }
      int[][] deltas = new int[][]{{0, 1}, {1, 0}, {0, -1}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
      for (int[] d : deltas) {
         int nx = px + d[0];
         int nz = pz + d[1];
         if (!w.isChunkLoaded(nx >> 4, nz >> 4)) {
            continue;
         }
         Block pes = w.getBlockAt(nx, py, nz);
         Block cabeca = w.getBlockAt(nx, py + 1, nz);
         Block chao = w.getBlockAt(nx, py - 1, nz);
         boolean alturaOk = pequena ? pes.isPassable() : (pes.isPassable() && cabeca.isPassable());
         if (alturaOk && chao.getType().isSolid()) {
            return new Location(w, nx + 0.5, py + 0.1, nz + 0.5);
         }
      }
      Block naPorta = w.getBlockAt(px, py, pz);
      if (naPorta.isPassable()) {
         return new Location(w, px + 0.5, py + 0.1, pz + 0.5);
      }
      return new Location(w, px + 0.5, py + 1.1, pz + 0.5);
   }

   public boolean examinando(Dados.Reino r) {
      return r != null && this.examinandosContem(r.id);
   }

   private boolean examinandosContem(String id) {
      return this.examinando.contains(id);
   }

   public record ResumoMoradias(int residencias, int camas, Map<Moradias.Motivo, Integer> recusadas, boolean examinando) {}

   public ResumoMoradias resumoMoradias(Dados.Reino r) {
      var exame = this.exames.get(r.id);
      if (exame == null || System.currentTimeMillis() - exame.quando > 15000L) this.examinar(r, e -> {});
      return exame == null
         ? new ResumoMoradias(0, Math.max(0, r.casasConstruidas), Map.of(), this.examinando(r))
         : new ResumoMoradias(exame.get("casas"), exame.portasDeCasa.size(), exame.moradiasRecusadas, this.examinando(r));
   }

   private static String motivoMoradia(Moradias.Motivo motivo) {
      return switch (motivo) {
         case CAMA_INCOMPLETA -> "cama incompleta";
         case SEM_ESPACO -> "sem espaço livre junto à cama";
         case SEM_TETO -> "sem teto sobre o cômodo";
         case SEM_ACESSO -> "sem porta com passagem livre dos dois lados";
         case ABERTA -> "abertura no contorno ou no piso";
         case LIMITE -> "cômodo excede o limite de vistoria";
         case INCOMPLETA -> "área ainda indisponível para vistoria";
         case FORA_DA_AREA -> "fora da área autorizada para cidadãos";
      };
   }

   /** Coordenadas na mesma ordem do F3: x y z. */
   static String descreverConserto(Moradias.Ponto cama, Moradias.Motivo motivo, List<Moradias.Ponto> pontos) {
      var texto = new StringBuilder("Cama em ").append(coordenada(cama)).append(": ").append(motivoMoradia(motivo));
      if (!pontos.isEmpty()) {
         texto.append(motivo == Moradias.Motivo.ABERTA ? ". Feche em " : ". Falta teto ou parede perto de ")
            .append(pontos.stream().limit(4).map(Evolucao::coordenada).collect(java.util.stream.Collectors.joining(", ")));
         if (pontos.size() > 4) texto.append(" e mais ").append(pontos.size() - 4);
      }
      return texto.append(".").toString();
   }

   private static String coordenada(Moradias.Ponto p) {
      return p.x() + " " + p.y() + " " + p.z();
   }

   public String diagnosticoMoradias(Dados.Reino r) {
      ResumoMoradias resumo = this.resumoMoradias(r);
      var texto = new StringBuilder();
      if (resumo.examinando()) texto.append("Vistoria em andamento. Última leitura. ");
      texto.append(resumo.residencias()).append(" moradia(s), ").append(resumo.camas()).append(" cama(s) para cidadãos.");
      for (var falha : resumo.recusadas().entrySet()) {
         texto.append(" ").append(falha.getValue()).append(" • ").append(motivoMoradia(falha.getKey())).append(".");
      }
      Exame exame = this.exames.get(r.id);
      if (exame != null) exame.consertos.stream().limit(6).forEach(linha -> texto.append("\n").append(linha));
      if (resumo.camas() == 0) texto.append(" Prepare uma cama inteira em um cômodo com teto, piso e porta acessível.");
      return texto.toString();
   }

   public List<Moradias.Leito> leitos(Dados.Reino reino) {
      Exame exame = this.exames.get(reino.id);
      return exame == null ? List.of() : List.copyOf(exame.leitos);
   }

   public Location acessoAoLeito(Dados.Reino reino, Moradias.Ponto cama) {
      Exame exame = this.exames.get(reino.id);
      World mundo = reino.mundo == null ? null : Bukkit.getWorld(reino.mundo);
      if (exame == null || mundo == null || cama == null) return null;
      Moradias.Leito leito = exame.leitosPorCama.get(cama);
      if (leito == null || !mundo.isChunkLoaded(cama.x() >> 4, cama.z() >> 4)
         || !(mundo.getBlockAt(cama.x(), cama.y(), cama.z()).getBlockData() instanceof Bed b && b.getPart() == Part.HEAD)) return null;
      Moradias.Ponto acesso = leito.acesso();
      if (!mundo.isChunkLoaded(acesso.x() >> 4, acesso.z() >> 4)) return null;
      return new Location(mundo, acesso.x() + 0.5, acesso.y() + 0.1, acesso.z() + 0.5);
   }

   public Location portaDeCasa(Dados.Reino r, int indice) {
      if (r != null && r.mundo != null) {
         Evolucao.Exame c = this.exames.get(r.id);
         if (c != null && !c.portasDeCasa.isEmpty()) {
            World w = Bukkit.getWorld(r.mundo);
            if (w == null) {
               return null;
            } else {
               if (!c.leitos.isEmpty()) {
                  if (indice < 0 || indice >= c.leitos.size()) return null;
                  Moradias.Ponto acesso = c.leitos.get(indice).acesso();
                  if (!w.isChunkLoaded(acesso.x() >> 4, acesso.z() >> 4)) return null;
                  return new Location(w, acesso.x() + 0.5, acesso.y() + 0.1, acesso.z() + 0.5);
               }
               int[] pos = c.portasDeCasa.get(Math.floorMod(indice, c.portasDeCasa.size()));
               Raca racaReino = this.p.vida != null ? this.p.vida.racaDo(r) : null;
               return pontoSeguroPertoDePorta(w, pos[0], pos[1], pos[2], racaPequena(racaReino));
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static int raioExame(int raioReino, int raioMaximoConfig) {
      int teto = Math.max(128, Math.max(raioReino, raioMaximoConfig) + 4);
      return Math.min(Math.max(16, raioReino + 4), teto);
   }

   public static int[] faixaVerticalExame(int centroY, int worldMinY, int worldMaxY) {
      int ymin = Math.max(worldMinY, centroY - 64);
      int ymax = Math.min(worldMaxY - 1, centroY + 96);
      return new int[]{ymin, Math.max(ymin, ymax)};
   }

   public void examinar(Dados.Reino r, Consumer<Evolucao.Exame> fim, boolean novo) {
      World w = r.mundo == null ? null : Bukkit.getWorld(r.mundo);
      if (w != null) {
         Evolucao.Exame c = this.exames.get(r.id);
         if (!novo && c != null && System.currentTimeMillis() - c.quando < 15000L) {
            fim.accept(c);
         } else if (this.examinando.add(r.id)) {
            int revisao = this.revisoes.getOrDefault(r.id, 0);
            int raioMaxCfg = this.p.getConfig().getInt("reinos.raio-maximo", 250);
            int R = raioExame(r.raio(), raioMaxCfg);
            int[] faixaY = faixaVerticalExame(r.y, w.getMinHeight(), w.getMaxHeight());
            int ymin = faixaY[0];
            int ymax = faixaY[1];
            Map<Long, ChunkSnapshot> fotos = new HashMap<>();
            List<CompletableFuture<Chunk>> fut = new ArrayList<>();

            for (int cx = r.x - R >> 4; cx <= r.x + R >> 4; cx++) {
               for (int cz = r.z - R >> 4; cz <= r.z + R >> 4; cz++) {
                  double centroChunkX = (cx << 4) + 8.0;
                  double centroChunkZ = (cz << 4) + 8.0;
                  if (Math.hypot(centroChunkX - r.x, centroChunkZ - r.z) <= R + 12.0) {
                     fut.add(w.getChunkAtAsync(cx, cz, false));
                  }
               }
            }

            CompletableFuture.allOf(fut.toArray(new CompletableFuture[0])).whenComplete((v, err) -> {
               int[] idx = new int[]{0};
               final int snapsPorTique = 64;
               BukkitTask[] taskRef = new BukkitTask[1];
               taskRef[0] = Bukkit.getScheduler().runTaskTimer(this.p, () -> {
                  int feitos = 0;
                  while (idx[0] < fut.size() && feitos < snapsPorTique) {
                     Chunk ch = fut.get(idx[0]++).getNow(null);
                     if (ch != null) {
                        fotos.put((long)ch.getX() << 32 ^ ch.getZ() & 4294967295L, ch.getChunkSnapshot(false, false, false));
                        feitos++;
                     }
                  }

                  if (idx[0] < fut.size()) {
                     return;
                  }

                  if (taskRef[0] != null) {
                     taskRef[0].cancel();
                  }

                  Dados.Jogador donoJ = r.dono == null ? null : this.p.armazem.jogadores.get(r.dono);
                  Raca racaReino = r.npc ? r.racaNpc : (donoJ == null ? null : donoJ.raca);
                  List<Evolucao.PortaCustomizada> portasRaciais = this.coletarPortasRaciais(r, fotos, R, ymin, ymax);

                  Bukkit.getScheduler().runTaskAsynchronously(this.p, () -> {
                     Evolucao.Exame e;
                     try {
                        e = this.analisar(r, racaReino, fotos, portasRaciais, R, ymin, ymax);
                     } catch (RuntimeException var10x) {
                        this.p.getLogger().log(Level.WARNING, "Exame do território falhou", (Throwable)var10x);
                        e = new Evolucao.Exame();
                     }

                     Evolucao.Exame res = e;
                     Bukkit.getScheduler().runTask(this.p, () -> {
                        this.examinando.remove(r.id);
                        if (this.revisoes.getOrDefault(r.id, 0) != revisao) {
                           this.examinar(r, fim, true);
                        } else {
                           res.quando = System.currentTimeMillis();
                           this.exames.put(r.id, res);
                           if (!fotos.isEmpty()) {
                              r.casasConstruidas = res.portasDeCasa.size();
                           }

                           fim.accept(res);
                        }
                     });
                  });
               }, 0L, 1L);
            });
         }
      }
   }

   private static BlockFace direcaoLateralPorta(BlockFace face) {
      if (face == null) {
         return BlockFace.EAST;
      }
      return switch (face) {
         case NORTH -> BlockFace.EAST;
         case SOUTH -> BlockFace.WEST;
         case EAST -> BlockFace.SOUTH;
         default -> BlockFace.NORTH;
      };
   }

   private List<Evolucao.PortaCustomizada> coletarPortasRaciais(Dados.Reino r, Map<Long, ChunkSnapshot> fotos, int R, int ymin, int ymax) {
      if (this.p.portasRaciais == null || r == null || r.mundo == null) {
         return List.of();
      }

      List<Evolucao.PortaCustomizada> lista = new ArrayList<>();
      Set<String> vistas = new HashSet<>();

      for (PortasRaciais.PortaInstancia po : this.p.portasRaciais.portas.values()) {
         if (po == null || po.tipo == null || !r.mundo.equals(po.mundo)) {
            continue;
         }

         int alt = Math.max(1, po.tipo.alturaBlocos);
         if (po.y + alt - 1 < ymin || po.y > ymax) {
            continue;
         }

         int larg = Math.max(1, po.tipo.largura);
         BlockFace lat = direcaoLateralPorta(po.face);
         int latX = lat.getModX();
         int latZ = lat.getModZ();

         boolean noAlcance = false;
         for (int i = 0; i < larg; i++) {
            int px = po.x + latX * i;
            int pz = po.z + latZ * i;
            long ck = (long)(px >> 4) << 32 ^ pz >> 4 & 4294967295L;
            if (Math.hypot(px - r.x, pz - r.z) <= R && fotos.containsKey(ck)) {
               noAlcance = true;
               break;
            }
         }

         if (noAlcance && vistas.add(po.x + "," + po.y + "," + po.z)) {
            lista.add(new Evolucao.PortaCustomizada(po.x, po.y, po.z, larg, alt, latX, latZ));
         }
      }

      return lista;
   }

   public static int contarCasas(Dados.Reino r, List<int[]> camas, List<Evolucao.PortaCustomizada> portas, List<int[]> portasDeCasaOut) {
      int casas = 0;

      for (int[] c : camas) {
         for (Evolucao.PortaCustomizada pt : portas) {
            if (pt.proximaDeCama(c[0], c[1], c[2])) {
               casas++;
               int[] ancora = pt.ancora();
               if (casaPermitidaParaCidadao(r, c[0], c[2]) && casaPermitidaParaCidadao(r, ancora[0], ancora[2])) {
                  portasDeCasaOut.add(ancora);
               }
               break;
            }
         }
      }

      return casas;
   }

   private Evolucao.Exame analisar(
      Dados.Reino r,
      Raca racaReino,
      Map<Long, ChunkSnapshot> fotos,
      List<Evolucao.PortaCustomizada> portasRaciais,
      int R,
      int ymin,
      int ymax
   ) {
      Evolucao.Exame ex = new Evolucao.Exame();
      ex.raio = R - 4;
      int Rt = R - 4;
      boolean racaPequena = racaPequena(racaReino);
      int casas = 0;
      int oficinas = 0;
      int plantas = 0;
      int luzes = 0;
      Set<Material> tipos = EnumSet.noneOf(Material.class);
      List<int[]> camas = new ArrayList<>();
      List<Moradias.Cama> camasVistoria = new ArrayList<>();
      List<Evolucao.PortaCustomizada> portas = new ArrayList<>();
      Set<String> chavesPortas = new HashSet<>();
      List<int[]> ouros = new ArrayList<>();
      List<int[]> bandeiras = new ArrayList<>();
      Map<Long, Integer> runMuro = new HashMap<>();
      Map<Long, Integer> runPedra = new HashMap<>();
      List<int[]> altos = new ArrayList<>();
      boolean[] portao = new boolean[]{false};

      for (Evolucao.PortaCustomizada pr : portasRaciais) {
         if (chavesPortas.add(pr.x() + "," + pr.y() + "," + pr.z())) {
            portas.add(pr);
         }

         if (pr.naFaixaMuralha(r.x, r.z, Rt)) {
            portao[0] = true;
         }
      }

      for (int dx = -R; dx <= R; dx++) {
         for (int dz = -R; dz <= R; dz++) {
            double d = Math.hypot(dx, dz);
            if (!(d > R)) {
               int x = r.x + dx;
               int z = r.z + dz;
               ChunkSnapshot s = fotos.get((long)(x >> 4) << 32 ^ z >> 4 & 4294967295L);
               if (s != null) {
                  int lx = x & 15;
                  int lz = z & 15;
                  int minF = Integer.MAX_VALUE;
                  int maxF = Integer.MIN_VALUE;
                  int nF = 0;
                  int run = 0;
                  int runP = 0;
                  int melhor = 0;
                  int melhorP = 0;

                  for (int yy = ymin; yy <= ymax; yy++) {
                     Material m = s.getBlockType(lx, yy, lz);
                     if (m.isAir()) {
                        run = 0;
                        runP = 0;
                     } else {
                        if (m.name().endsWith("_BED") && s.getBlockData(lx, yy, lz) instanceof Bed b && b.getPart() == Part.HEAD) {
                           var cabeca = new Moradias.Ponto(x, yy, z);
                           var pe = cabeca.somar(-b.getFacing().getModX(), 0, -b.getFacing().getModZ());
                           ChunkSnapshot fotoPe = fotos.get(chaveChunk(pe.x(), pe.z()));
                           boolean par = fotoPe != null && fotoPe.getBlockData(pe.x() & 15, yy, pe.z() & 15) instanceof Bed outro
                              && outro.getPart() == Part.FOOT && outro.getFacing() == b.getFacing() && outro.getMaterial() == m;
                           camasVistoria.add(new Moradias.Cama(cabeca, par ? pe : null));
                           boolean teto = false;

                           for (int k = 1; k <= 8 && yy + k <= ymax && !teto; k++) {
                              Material t = s.getBlockType(lx, yy + k, lz);
                              teto = ehTetoValido(t);
                           }

                           if (teto) {
                              camas.add(new int[]{x, yy, z});
                           }
                        }

                        if (m.name().endsWith("_DOOR")) {
                           if (s.getBlockData(lx, yy, lz) instanceof Door dr && dr.getHalf() == Half.BOTTOM) {
                              if (chavesPortas.add(x + "," + yy + "," + z)) {
                                 portas.add(new Evolucao.PortaCustomizada(x, yy, z, 1, 2, 0, 0));
                              }
                           }
                        } else if (racaPequena && m.name().endsWith("_TRAPDOOR")) {
                           if (chavesPortas.add(x + "," + yy + "," + z)) {
                              portas.add(new Evolucao.PortaCustomizada(x, yy, z, 1, 1, 0, 0));
                           }
                        }

                        if (d <= Rt + 3 && d >= Rt * 0.55 && (m.name().endsWith("_DOOR") || m.name().endsWith("_FENCE_GATE"))) {
                           portao[0] = true;
                        }

                        if (OFICINAS.contains(m) && d <= Rt) {
                           oficinas++;
                           tipos.add(m);
                        }

                        if (PLANTAS.contains(m) && d <= Rt) {
                           plantas++;
                        }

                        if (LUZES.contains(m) && d <= Rt) {
                           luzes++;
                        }

                        if (m == Material.GOLD_BLOCK && d <= Rt) {
                           ouros.add(new int[]{x, yy, z});
                        }

                        if (m.name().endsWith("_BANNER")) {
                           bandeiras.add(new int[]{x, yy, z});
                        }

                        if (feito(m) && m.isSolid()) {
                           nF++;
                           minF = Math.min(minF, yy);
                           maxF = Math.max(maxF, yy);
                        }

                        if (muro(m)) {
                           melhor = Math.max(melhor, ++run);
                        } else {
                           run = 0;
                        }

                        if (pedra(m)) {
                           melhorP = Math.max(melhorP, ++runP);
                        } else {
                           runP = 0;
                        }
                     }
                  }

                  long k = (long)x << 32 ^ z & 4294967295L;
                  if (melhor >= 3) {
                     runMuro.put(k, melhor);
                  }

                  if (melhorP >= 3) {
                     runPedra.put(k, melhorP);
                  }

                  if (nF >= 8 && maxF - minF + 1 >= 12 && d <= Rt + 3) {
                     altos.add(new int[]{x, z});
                  }
               }
            }
         }
      }

      casas = r.npc ? contarCasas(r, camas, portas, ex.portasDeCasa)
         : this.vistoriarMoradias(r, racaReino, fotos, ymin, ymax, portas, camasVistoria, ex);

      int setores = 72;
      int cobertos = 0;
      int cobertosP = 0;
      boolean[] sm = new boolean[setores];
      boolean[] sp = new boolean[setores];

      for (Entry<Long, Integer> en : runMuro.entrySet()) {
         int x = (int)(en.getKey() >> 32);
         int z = (int)en.getKey().intValue();
         int dx = x - r.x;
         int dzx = z - r.z;
         double d = Math.hypot(dx, dzx);
         if (!(d < Rt * 0.55) && !(d > Rt + 3)) {
            boolean vizinho = false;

            for (int[] v : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
               if (runMuro.containsKey((long)(x + v[0]) << 32 ^ z + v[1] & 4294967295L)) {
                  vizinho = true;
               }
            }

            if (vizinho) {
               int sIdx = Math.floorMod((int)Math.floor((Math.toDegrees(Math.atan2(dzx, dx)) + 360.0) / 5.0), setores);
               sm[sIdx] = true;
               if (runPedra.containsKey(en.getKey())) {
                  sp[sIdx] = true;
               }
            }
         }
      }

      for (int i = 0; i < setores; i++) {
         if (sm[i]) {
            cobertos++;
         }

         if (sp[i]) {
            cobertosP++;
         }
      }

      List<int[]> torres = new ArrayList<>();

      for (int[] a : altos) {
         boolean nova = true;

         for (int[] t : torres) {
            if (Math.hypot(a[0] - t[0], a[1] - t[1]) < 7.0) {
               nova = false;
               break;
            }
         }

         if (nova) {
            torres.add(a);
         }
      }

      int trono = 0;
      int estandartes = 0;

      for (int[] o : ouros) {
         int n = 0;

         for (int[] b : bandeiras) {
            if (Math.abs(b[0] - o[0]) <= 10 && Math.abs(b[2] - o[2]) <= 10 && Math.abs(b[1] - o[1]) <= 6) {
               n++;
            }
         }

         if (n > 0) {
            trono = 1;
            estandartes = Math.max(estandartes, n);
         }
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

   private static long chaveChunk(int x, int z) {
      return (long) (x >> 4) << 32 ^ (z >> 4) & 4294967295L;
   }

   private int vistoriarMoradias(Dados.Reino reino, Raca raca, Map<Long, ChunkSnapshot> fotos, int ymin, int ymax,
                                List<PortaCustomizada> portas, List<Moradias.Cama> camas, Exame ex) {
      Map<Moradias.Ponto, Moradias.Ponto> vao = new HashMap<>();
      for (PortaCustomizada porta : portas) {
         var ancora = new Moradias.Ponto(porta.x(), porta.y(), porta.z());
         ChunkSnapshot foto = fotos.get(chaveChunk(porta.x(), porta.z()));
         if (foto == null || porta.y() < ymin || porta.y() > ymax) continue;
         Material material = foto.getBlockType(porta.x() & 15, porta.y(), porta.z() & 15);
         if (material == Material.IRON_DOOR || material == Material.IRON_TRAPDOOR) continue;
         if (material.name().endsWith("_DOOR") && (porta.y() >= ymax
            || !(foto.getBlockData(porta.x() & 15, porta.y() + 1, porta.z() & 15) instanceof Door topo)
            || topo.getHalf() != Half.TOP || topo.getMaterial() != material)) continue;
         for (int largura = 0; largura < porta.largura(); largura++) {
            for (int altura = 0; altura < porta.altura(); altura++) {
               vao.put(ancora.somar(porta.latX() * largura, altura, porta.latZ() * largura), ancora);
            }
         }
      }
      Moradias.Exame exame = Moradias.vistoriar(camas, pos -> {
         if (pos.y() < ymin || pos.y() > ymax) return null;
         ChunkSnapshot foto = fotos.get(chaveChunk(pos.x(), pos.z()));
         if (foto == null) return null;
         Material m = foto.getBlockType(pos.x() & 15, pos.y(), pos.z() & 15);
         boolean agua = m == Material.WATER || m == Material.KELP || m == Material.KELP_PLANT
            || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS;
         String nome = m.name();
         boolean obstaculo = m.isSolid() || nome.endsWith("_BED") || nome.endsWith("_FENCE")
            || nome.endsWith("_WALL") || nome.endsWith("_DOOR") || nome.endsWith("_TRAPDOOR") || m == Material.LAVA;
         return new Moradias.Celula(!obstaculo && !agua, agua, m.isSolid() && !nome.endsWith("_BED")
            && !nome.endsWith("_DOOR") && !nome.endsWith("_FENCE") && !nome.endsWith("_WALL"), ehTetoValido(m), m == Material.LADDER);
      }, vao, racaPequena(raca) ? 1 : 2, raca == Raca.TRITAO);
      Map<Moradias.Motivo, Integer> recusadas = new EnumMap<>(Moradias.Motivo.class);
      exame.recusadas().values().forEach(motivo -> recusadas.merge(motivo, 1, Integer::sum));
      for (Moradias.Leito leito : exame.leitos()) {
         var cama = leito.cama();
         var porta = leito.porta();
         if (Math.hypot(cama.x() - reino.x, cama.z() - reino.z) > reino.raio()
            || Math.hypot(porta.x() - reino.x, porta.z() - reino.z) > reino.raio()
            || !casaPermitidaParaCidadao(reino, cama.x(), cama.z()) || !casaPermitidaParaCidadao(reino, porta.x(), porta.z())) {
            recusadas.merge(Moradias.Motivo.FORA_DA_AREA, 1, Integer::sum);
            ex.consertos.add(descreverConserto(cama, Moradias.Motivo.FORA_DA_AREA, List.of()));
            continue;
         }
         ex.leitos.add(leito);
         ex.leitosPorCama.put(cama, leito);
         ex.portasDeCasa.add(new int[]{porta.x(), porta.y(), porta.z()});
      }
      ex.moradiasRecusadas = Map.copyOf(recusadas);
      exame.recusadas().forEach((cama, motivo) ->
         ex.consertos.add(descreverConserto(cama, motivo, exame.pontos().getOrDefault(cama, List.of()))));
      return (int) ex.leitos.stream().map(Moradias.Leito::residencia).distinct().count();
   }

   public List<Evolucao.Item> itens(Dados.Reino r, Evolucao.Exame ex) {
      List<Evolucao.Item> l = new ArrayList<>();
      requisitos(r.nivel + 1).forEach((k, v) -> l.add(new Evolucao.Item(rotulo(k), ex.get(k), v)));
      return l;
   }

   public boolean construcoesProntas(Dados.Reino r, Evolucao.Exame ex) {
      return this.itens(r, ex).stream().allMatch(Evolucao.Item::ok);
   }

   public boolean liberado(Dados.Reino r) {
      if (!r.npc && this.ativo()) {
         Evolucao.Exame ex = this.exames.get(r.id);
         if (ex != null && System.currentTimeMillis() - ex.quando <= 120000L) {
            return this.construcoesProntas(r, ex) && this.missao(r, r.nivel + 1).feita();
         } else {
            this.examinar(r, e -> {});
            return false;
         }
      } else {
         return true;
      }
   }

   public List<Location> locaisDeObra(Dados.Reino r) {
      Evolucao.Exame ex = this.exames.get(r.id);
      World w = Bukkit.getWorld(r.mundo);
      if (ex != null && w != null) {
         List<Location> locais = new ArrayList<>();

         for (int[] xyz : ex.portasDeCasa) {
            locais.add(new Location(w, xyz[0] + 0.5, xyz[1], xyz[2] + 0.5));
         }

         return locais;
      } else {
         return List.of();
      }
   }

   public boolean ativo() {
      return this.p.getConfig().getBoolean("evolucao.exigir-construcoes", true);
   }

   public void mostrar(Player pl, Dados.Reino r, Evolucao.Exame ex) {
      int alvo = r.nivel + 1;
      pl.sendMessage(Component.text("── " + r.nome + ": de " + Regras.nomeNivel(r.nivel) + " para " + Regras.nomeNivel(alvo) + " ──", NamedTextColor.GOLD));
      pl.sendMessage(Component.text("Construções (dentro do território, raio " + ex.raio + "):", NamedTextColor.YELLOW));

      for (Evolucao.Item i : this.itens(r, ex)) {
         pl.sendMessage(
            Component.text((i.ok() ? " ✔ " : " ✘ ") + i.nome() + ": " + i.tem() + "/" + i.precisa(), i.ok() ? NamedTextColor.GREEN : NamedTextColor.RED)
         );
      }

      Evolucao.Missao m = this.missao(r, alvo);
      pl.sendMessage(Component.text("Missão do reino:", NamedTextColor.YELLOW));
      pl.sendMessage(Component.text((m.feita() ? " ✔ " : " ✘ ") + m.texto(), m.feita() ? NamedTextColor.GREEN : NamedTextColor.RED));
      pl.sendMessage(Component.text(this.p.materiais.estado(r), NamedTextColor.AQUA));
      Map<String, Integer> falta = r.ampliacaoAlvo == alvo ? Map.of() : this.p.materiais.faltamComBau(r, alvo);
      pl.sendMessage(
         Component.text(
            "Materiais: " + (falta.isEmpty() ? "✔ completos" : "faltam " + falta + " (coloque no Baú de Estoque ou /reino depositar)"),
            falta.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.RED
         )
      );
      pl.sendMessage(
         Component.text("Os níveis sobem um de cada vez. Ajuda dos trabalhadores: /reino obra · /reino molde · /reino ajudantes", NamedTextColor.GRAY)
      );
   }

   public boolean emObra(Dados.Reino r) {
      return this.obras.containsKey(r.id);
   }

   public boolean estaAcelerada(Dados.Reino r) {
      Evolucao.Obra ob = r == null ? null : this.obras.get(r.id);
      return ob != null && (ob.multiplicador > 1 || ob.instantaneo);
   }

   public boolean estaInstantanea(Dados.Reino r) {
      Evolucao.Obra ob = r == null ? null : this.obras.get(r.id);
      return ob != null && ob.instantaneo;
   }

   public String nomeObra(Dados.Reino r) {
      Evolucao.Obra ob = r == null ? null : this.obras.get(r.id);
      return ob == null ? null : ob.nome;
   }

   public boolean acelerar(Dados.Reino r, int multiplicador, boolean instantaneo) {
      Evolucao.Obra ob = r == null ? null : this.obras.get(r.id);
      if (ob == null) {
         return false;
      }

      if (instantaneo) {
         ob.instantaneo = true;
         if (ob.tarefa != null) {
            ob.tarefa.cancel();
         }
         ob.tarefa = Bukkit.getScheduler().runTaskTimer(this.p, () -> this.passo(ob), 1L, 1L);
         return true;
      } else {
         if (ob.multiplicador > 1 || ob.instantaneo) {
            return false;
         }
         ob.multiplicador = Math.max(2, multiplicador);
         return true;
      }
   }

   private void iniciar(Player pl, Dados.Reino r, String nome, List<Evolucao.Op> fila) {
      if (fila.isEmpty()) {
         pl.sendMessage(Component.text("Nada para fazer nessa obra (o lugar já está pronto ou ocupado por construções).", NamedTextColor.YELLOW));
      } else if (this.obras.containsKey(r.id)) {
         pl.sendMessage(Component.text("Os trabalhadores já estão numa obra: " + this.obras.get(r.id).nome + ".", NamedTextColor.YELLOW));
      } else {
         Map<String, Integer> custo = new TreeMap<>();

         for (Evolucao.Op o : fila) {
            if (o.custo != null) {
               custo.merge(o.custo, 1, Integer::sum);
            }
         }

         Evolucao.Obra ob = new Evolucao.Obra(r, nome, fila);
         this.obras.put(r.id, ob);
         if (this.p.getConfig().getBoolean("construcoes.moradores-constroem", true)) {
            for (Entity e : this.p.vida.entidades(r, "cidadao")) {
               if (e instanceof Mob && ob.equipe.size() < 2 && !this.p.construtor.ocupadoEmObra(e.getUniqueId())) {
                  ob.equipe.add(e.getUniqueId());
                  this.p.construtor.reservar(e.getUniqueId());
               }
            }
         }

         pl.sendMessage(
            Component.text(
               "Obra \""
                  + nome
                  + "\" começou: "
                  + fila.size()
                  + " blocos"
                  + (custo.isEmpty() ? "" : ", custo " + custo)
                  + ". "
                  + ob.equipe.size()
                  + " trabalhador(es) a caminho.",
               NamedTextColor.GREEN
            )
         );
         long periodo = Math.max(1L, this.p.getConfig().getLong("construcoes.intervalo-ticks", 4L));
         ob.tarefa = Bukkit.getScheduler().runTaskTimer(this.p, () -> this.passo(ob), 20L, periodo);
      }
   }

   /** Consome recursos priorizando o Baú de Estoque físico e caindo no estoque virtual. */
   public static int consumirEstoqueCombinado(
      Map<String, Integer> estoqueVirtual,
      ToIntBiFunction<String, Integer> retiradorBau,
      String categoria,
      int qtd
   ) {
      if (categoria == null || qtd <= 0) {
         return 0;
      }

      int retirado = 0;
      if (retiradorBau != null) {
         retirado = Math.max(0, Math.min(qtd, retiradorBau.applyAsInt(categoria, qtd)));
      }

      int falta = qtd - retirado;
      if (falta > 0 && estoqueVirtual != null) {
         int tem = estoqueVirtual.getOrDefault(categoria, 0);
         int tirar = Math.min(falta, Math.max(0, tem));
         if (tirar > 0) {
            int resto = tem - tirar;
            if (resto <= 0) {
               estoqueVirtual.remove(categoria);
            } else {
               estoqueVirtual.put(categoria, resto);
            }

            retirado += tirar;
         }
      }

      return retirado;
   }

   public static boolean deveLiberarEquipePorFalta(long semMaterialDesde, long agora) {
      return semMaterialDesde > 0L && agora - semMaterialDesde >= OBRA_PAUSA_LIBERAR_MS;
   }

   public static boolean deveCancelarObraPorFalta(long semMaterialDesde, long agora) {
      return semMaterialDesde > 0L && agora - semMaterialDesde >= OBRA_PAUSA_ENCERRAR_MS;
   }

   private int disponivelRecurso(Dados.Reino r, String categoria) {
      if (r == null || categoria == null) {
         return 0;
      }
      if (!r.npc && this.p.estoqueBau != null) {
         return this.p.estoqueBau.totalDisponivel(r, categoria);
      }
      return r.estoque.getOrDefault(categoria, 0);
   }

   private int consumirRecurso(Dados.Reino r, String categoria, int qtd) {
      if (r == null || categoria == null || qtd <= 0) {
         return 0;
      }
      if (!r.npc && this.p.estoqueBau != null) {
         // EstoqueBau.retirar já consulta o baú físico primeiro e depois cai no r.estoque
         return this.p.estoqueBau.retirar(r, categoria, qtd);
      }
      return consumirEstoqueCombinado(r.estoque, null, categoria, qtd);
   }

   private void reservarEquipeObra(Evolucao.Obra ob) {
      if (this.p.getConfig().getBoolean("construcoes.moradores-constroem", true)) {
         for (Entity e : this.p.vida.entidades(ob.r, "cidadao")) {
            if (e instanceof Mob && ob.equipe.size() < 2 && !this.p.construtor.ocupadoEmObra(e.getUniqueId())) {
               ob.equipe.add(e.getUniqueId());
               this.p.construtor.reservar(e.getUniqueId());
            }
         }
      }
      ob.equipeLiberada = false;
   }

   private void liberarEquipeObra(Evolucao.Obra ob) {
      for (UUID id : ob.equipe) {
         this.p.construtor.liberar(id);
         if (Bukkit.getEntity(id) instanceof Mob m) {
            m.getEquipment().setItemInMainHand(null);
         }
      }
      ob.equipe.clear();
      ob.equipeLiberada = true;
   }

   private void passo(Evolucao.Obra ob) {
      try {
         int base = Math.max(1, this.p.getConfig().getInt("construcoes.blocos-por-etapa", 12));
         int teto = Math.max(10, Math.min(250, this.p.getConfig().getInt("construcoes.aceleracao.teto-blocos-por-tick", 60)));
         int limite = ob.instantaneo ? Math.max(teto, 250) : Construtor.calcularBlocosPorEtapa(base, ob.multiplicador, teto);
         int maxVisitas = Math.max(400, limite * 6);
         int feitos = 0;
         int visitas = 0;
         long agora = System.currentTimeMillis();

         while (ob.i < ob.fila.size() && feitos < limite && visitas++ < maxVisitas) {
            Evolucao.Op o = ob.fila.get(ob.i);
            Block b = o.l().getBlock();
            if (b.getBlockData().equals(o.d())) {
               ob.i++;
            } else if (!Construtor.natural(b.getType()) && !b.getType().isAir()) {
               ob.i++;
            } else {
               if (o.custo() != null) {
                  int consumido = this.consumirRecurso(ob.r, o.custo(), 1);
                  if (consumido <= 0) {
                     if (ob.semMaterialDesde == 0L) {
                        ob.semMaterialDesde = agora;
                     }

                     if (!ob.avisouFalta) {
                        this.avisar(ob.r, "Obra \"" + ob.nome + "\" parada: falta " + o.custo() + " no estoque ou Baú de Estoque do reino (/reino estoque ou /reino depositar).");
                        ob.avisouFalta = true;
                     }

                     if (!ob.equipeLiberada && deveLiberarEquipePorFalta(ob.semMaterialDesde, agora)) {
                        this.liberarEquipeObra(ob);
                        this.avisar(ob.r, "Os trabalhadores voltaram às tarefas enquanto a obra \"" + ob.nome + "\" aguarda " + o.custo() + ".");
                     }

                     if (deveCancelarObraPorFalta(ob.semMaterialDesde, agora)) {
                        this.avisar(ob.r, "Obra \"" + ob.nome + "\" encerrada após 5 min sem " + o.custo() + " no estoque.");
                        this.terminar(ob, false);
                     }

                     return;
                  }

                  ob.avisouFalta = false;
                  ob.semMaterialDesde = 0L;
                  if (ob.equipeLiberada) {
                     this.reservarEquipeObra(ob);
                  }
               }

               b.setBlockData(o.d(), false);
               ob.blocosColocados++;
               ob.i++;
               feitos++;
            }
         }

         if (feitos > 0 && ob.i < ob.fila.size()) {
            Location alvo = ob.fila.get(Math.min(ob.i, ob.fila.size() - 1)).l().clone().add(0.5, 1.0, 0.5);

            for (UUID id : ob.equipe) {
               if (Bukkit.getEntity(id) instanceof Mob mob && (this.p.rotina == null || this.p.rotina.moverEmObra(ob.r, mob, alvo))) {
                  mob.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
                  if (mob.getLocation().distanceSquared(alvo) < 100.0) {
                     mob.swingMainHand();
                     this.p.corpos.balancar(mob);
                  }
               }
            }

            alvo.getWorld().playSound(alvo, Sound.BLOCK_WOOD_PLACE, 0.4F, 1.0F);
         }

         if (ob.i >= ob.fila.size()) {
            this.terminar(ob, true);
         }
      } catch (RuntimeException var10) {
         this.p.getLogger().log(Level.WARNING, "Obra interrompida", (Throwable)var10);
         this.terminar(ob, false);
      }
   }

   public static int calcularServicosPorObra(int blocos, int divisor, int minimo, int maximo) {
      if (blocos <= 0) return 0;
      int unidades = 1 + (blocos - 1) / Math.max(1, divisor);
      return Math.max(Math.max(1, minimo), Math.min(maximo, unidades));
   }

   private void terminar(Evolucao.Obra ob, boolean ok) {
      if (ob.tarefa != null) {
         ob.tarefa.cancel();
      }

      this.obras.remove(ob.r.id);

      for (UUID id : ob.equipe) {
         this.p.construtor.liberar(id);
         if (Bukkit.getEntity(id) instanceof Mob m) {
            m.getEquipment().setItemInMainHand(null);
         }
      }

      this.exames.remove(ob.r.id);
      if (ok && this.p.materiais != null) {
         this.p.materiais.registrarServicosDeObra(ob.r, ob.nome, ob.blocosColocados);
      }
      this.p.armazem.salvar();
      if (ok) {
         this.avisar(ob.r, "Os trabalhadores terminaram a obra \"" + ob.nome + "\".");
      }
   }

   public void pararTudo() {
      for (Evolucao.Obra o : new ArrayList<>(this.obras.values())) {
         this.terminar(o, false);
      }

      this.salvar();
   }

   private void avisar(Dados.Reino r, String msg) {
      for (UUID u : r.membros) {
         Player pl = Bukkit.getPlayer(u);
         if (pl != null) {
            pl.sendMessage(Component.text(msg, NamedTextColor.GOLD));
         }
      }
   }

   private static String custoDe(Material m) {
      if (!m.isAir() && m != Material.WATER && m != Material.DIRT_PATH && m != Material.FARMLAND && !m.name().endsWith("_SEEDS") && m != Material.WHEAT) {
         return !madeira(m) && !m.name().contains("OAK") && !m.name().contains("SPRUCE") && !m.name().contains("BIRCH") && !m.name().contains("WOOL")
            ? "pedra"
            : "madeira";
      } else {
         return null;
      }
   }

   private Block chao(World w, int x, int z) {
      Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);

      while (b.getY() > w.getMinHeight() && (Tag.LOGS.isTagged(b.getType()) || !b.getType().isSolid() && !b.isLiquid())) {
         b = b.getRelative(BlockFace.DOWN);
      }

      return b;
   }

   private boolean noTerritorio(Dados.Reino r, Location l) {
      return l.getWorld().getName().equals(r.mundo) && Math.hypot(l.getX() - r.x, l.getZ() - r.z) <= r.raio();
   }

   private List<Evolucao.Op> estradas(Dados.Reino r, Evolucao.Exame ex) {
      World w = Bukkit.getWorld(r.mundo);
      List<Evolucao.Op> fila = new ArrayList<>();
      Set<String> feitos = new HashSet<>();

      for (int[] pt : ex.portasDeCasa) {
         int passos = Math.max(Math.abs(pt[0] - r.x), Math.abs(pt[2] - r.z));
         boolean eixoX = Math.abs(pt[0] - r.x) >= Math.abs(pt[2] - r.z);

         for (int i = 0; i <= passos; i++) {
            int x = r.x + (pt[0] - r.x) * i / Math.max(1, passos);
            int z = r.z + (pt[2] - r.z) * i / Math.max(1, passos);

            for (int s = -1; s <= 1; s++) {
               int xx = x + (eixoX ? 0 : s);
               int zz = z + (eixoX ? s : 0);
               if (feitos.add(xx + "," + zz)) {
                  Block c = this.chao(w, xx, zz);
                  Material m = c.getType();

                  Material novo = switch (m) {
                     case GRASS_BLOCK, DIRT, COARSE_DIRT, PODZOL, MYCELIUM, ROOTED_DIRT -> Material.DIRT_PATH;
                     case SAND, RED_SAND, GRAVEL -> Material.SMOOTH_SANDSTONE;
                     case WATER -> Material.SPRUCE_PLANKS;
                     case STONE, ANDESITE, DIORITE, GRANITE, TUFF, DEEPSLATE -> Material.COBBLESTONE;
                     default -> null;
                  };
                  if (novo != null) {
                     fila.add(
                        new Evolucao.Op(
                           c.getLocation(),
                           novo.createBlockData(),
                           novo != Material.COBBLESTONE && novo != Material.SMOOTH_SANDSTONE ? (novo == Material.SPRUCE_PLANKS ? "madeira" : null) : "pedra"
                        )
                     );
                     Block acima = c.getRelative(BlockFace.UP);
                     if (!acima.getType().isAir() && !acima.getType().isSolid() && Construtor.natural(acima.getType())) {
                        fila.add(new Evolucao.Op(acima.getLocation(), Material.AIR.createBlockData(), null));
                     }
                  }
               }
            }
         }
      }

      return fila;
   }

   private List<Evolucao.Op> luzes(Dados.Reino r, Evolucao.Exame ex) {
      World w = Bukkit.getWorld(r.mundo);
      List<int[]> pontos = new ArrayList<>();

      for (int[] pt : ex.portasDeCasa) {
         double dist = Math.hypot(pt[0] - r.x, pt[2] - r.z);

         for (double t = 8.0; t < dist - 3.0; t += 8.0) {
            double f = t / dist;
            int x = (int)Math.round(r.x + (pt[0] - r.x) * f);
            int z = (int)Math.round(r.z + (pt[2] - r.z) * f);
            boolean eixoX = Math.abs(pt[0] - r.x) >= Math.abs(pt[2] - r.z);
            pontos.add(new int[]{x + (eixoX ? 0 : 2), z + (eixoX ? 2 : 0)});
         }
      }

      int R = Math.max(8, r.raio() / 2);

      for (int k = 0; k < 360; k += 30) {
         pontos.add(new int[]{r.x + (int)Math.round(Math.cos(Math.toRadians(k)) * R), r.z + (int)Math.round(Math.sin(Math.toRadians(k)) * R)});
      }

      List<Evolucao.Op> fila = new ArrayList<>();

      for (int[] pt : pontos) {
         Block c = this.chao(w, pt[0], pt[1]);
         if (!c.isLiquid()) {
            Block b1 = c.getRelative(BlockFace.UP);
            Block b2 = b1.getRelative(BlockFace.UP);
            Block b3 = b2.getRelative(BlockFace.UP);
            if (Construtor.natural(b1.getType())
               && Construtor.natural(b2.getType())
               && Construtor.natural(b3.getType())
               && !b1.getType().isSolid()
               && !b2.getType().isSolid()) {
               fila.add(new Evolucao.Op(b1.getLocation(), Material.SPRUCE_FENCE.createBlockData(), "madeira"));
               fila.add(new Evolucao.Op(b2.getLocation(), Material.SPRUCE_FENCE.createBlockData(), "madeira"));
               fila.add(new Evolucao.Op(b3.getLocation(), Material.LANTERN.createBlockData(), "pedra"));
            }
         }
      }

      return fila;
   }

   private List<Evolucao.Op> palicada(Dados.Reino r, Evolucao.Exame ex) {
      World w = Bukkit.getWorld(r.mundo);
      int R = r.raio() - 2;
      List<Double> passagens = new ArrayList<>();
      passagens.add(Math.PI / 2);

      for (int[] pt : ex.portasDeCasa) {
         passagens.add(Math.atan2(pt[2] - r.z, pt[0] - r.x));
      }

      List<Evolucao.Op> fila = new ArrayList<>();
      Set<String> feitos = new HashSet<>();

      for (int dx = -R - 1; dx <= R + 1; dx++) {
         for (int dz = -R - 1; dz <= R + 1; dz++) {
            double d = Math.hypot(dx, dz);
            if (!(d < R - 0.5) && !(d > R + 0.5)) {
               double a = Math.atan2(dz, dx);
               boolean passagem = false;

               for (double pa : passagens) {
                  double dif = Math.abs(Math.atan2(Math.sin(a - pa), Math.cos(a - pa)));
                  if (dif * R < 2.0) {
                     passagem = true;
                  }
               }

               if (!passagem && feitos.add(dx + "," + dz)) {
                  Block c = this.chao(w, r.x + dx, r.z + dz);
                  if (Construtor.natural(c.getType())) {
                     if (c.isLiquid()) {
                        fila.add(new Evolucao.Op(c.getLocation(), Material.SPRUCE_LOG.createBlockData(), "madeira"));
                     }

                     for (int k = 1; k <= 4; k++) {
                        Block var23 = c.getRelative(BlockFace.UP, k);
                        if (!Construtor.natural(var23.getType())) {
                           break;
                        }

                        fila.add(
                           new Evolucao.Op(
                              var23.getLocation(),
                              (k == 4 ? ((dx + dz) % 2 == 0 ? Material.SPRUCE_FENCE : Material.AIR) : Material.SPRUCE_LOG).createBlockData(),
                              k == 4 && (dx + dz) % 2 != 0 ? null : "madeira"
                           )
                        );
                     }
                  }
               }
            }
         }
      }

      fila.sort(Comparator.comparingDouble(o -> Math.atan2(o.l().getZ() - r.z, o.l().getX() - r.x)));
      return fila;
   }

   private List<Evolucao.Op> fazenda(Dados.Reino r, Location l) {
      World w = l.getWorld();
      int cx = l.getBlockX();
      int cz = l.getBlockZ();
      int y0 = this.chao(w, cx, cz).getY();
      List<Evolucao.Op> fila = new ArrayList<>();

      for (int dx = -4; dx <= 4; dx++) {
         for (int dz = -4; dz <= 4; dz++) {
            int x = cx + dx;
            int z = cz + dz;
            Block c = w.getBlockAt(x, y0, z);
            if (Construtor.natural(c.getType())) {
               boolean borda = Math.abs(dx) == 4 || Math.abs(dz) == 4;

               for (int k = 1; k <= 3; k++) {
                  Block a = c.getRelative(BlockFace.UP, k);
                  if (!a.getType().isAir() && Construtor.natural(a.getType())) {
                     fila.add(new Evolucao.Op(a.getLocation(), Material.AIR.createBlockData(), null));
                  }
               }

               if (!borda) {
                  if (dx == 0 && dz == 0) {
                     fila.add(new Evolucao.Op(c.getLocation(), Material.WATER.createBlockData(), null));
                     fila.add(new Evolucao.Op(c.getRelative(BlockFace.UP).getLocation(), Material.LILY_PAD.createBlockData(), null));
                  } else {
                     BlockData terra = Bukkit.createBlockData("farmland[moisture=7]");
                     fila.add(new Evolucao.Op(c.getLocation(), terra, null));
                     fila.add(new Evolucao.Op(c.getRelative(BlockFace.UP).getLocation(), Bukkit.createBlockData("wheat[age=0]"), "comida"));
                  }
               } else {
                  fila.add(new Evolucao.Op(c.getLocation(), Material.COARSE_DIRT.createBlockData(), null));
                  boolean entrada = dz == 4 && dx == 0;
                  fila.add(
                     new Evolucao.Op(
                        c.getRelative(BlockFace.UP).getLocation(), (entrada ? Material.SPRUCE_FENCE_GATE : Material.SPRUCE_FENCE).createBlockData(), "madeira"
                     )
                  );
               }
            }
         }
      }

      fila.add(new Evolucao.Op(w.getBlockAt(cx + 4, y0 + 2, cz + 4).getLocation(), Material.LANTERN.createBlockData(), "pedra"));
      return fila;
   }

   private String pm(Dados.Reino r) {
      return "reinos." + r.id + ".moldes";
   }

   private void moldeSalvar(Player pl, Dados.Reino r, String nome) {
      Location[] s = this.selecao.get(pl.getUniqueId());
      if (s != null && s[0] != null && s[1] != null) {
         if (s[0].getWorld().equals(s[1].getWorld())) {
            int x0 = Math.min(s[0].getBlockX(), s[1].getBlockX());
            int x1 = Math.max(s[0].getBlockX(), s[1].getBlockX());
            int y0 = Math.min(s[0].getBlockY(), s[1].getBlockY());
            int y1 = Math.max(s[0].getBlockY(), s[1].getBlockY());
            int z0 = Math.min(s[0].getBlockZ(), s[1].getBlockZ());
            int z1 = Math.max(s[0].getBlockZ(), s[1].getBlockZ());
            y1 = Math.max(y1, y0 + 12);
            int max = this.p.getConfig().getInt("evolucao.molde-tamanho-maximo", 21);
            if (x1 - x0 + 1 <= max && z1 - z0 + 1 <= max && y1 - y0 + 1 <= 32) {
               List<String> l = new ArrayList<>();
               int topo = y0;

               for (int x = x0; x <= x1; x++) {
                  for (int yy = y0; yy <= y1; yy++) {
                     for (int z = z0; z <= z1; z++) {
                        Block b = s[0].getWorld().getBlockAt(x, yy, z);
                        if (!b.getType().isAir()
                           && !Construtor.natural(b.getType())
                           && !b.getType().name().contains("SHULKER")
                           && b.getType() != Material.SPAWNER
                           && b.getType() != Material.BEDROCK) {
                           l.add(x - x0 + "," + (yy - y0) + "," + (z - z0) + "|" + b.getBlockData().getAsString());
                           topo = Math.max(topo, yy);
                        }
                     }
                  }
               }

               if (l.size() < 8) {
                  pl.sendMessage(Component.text("Quase nada construído entre os cantos.", NamedTextColor.RED));
               } else {
                  String chave = this.pm(r) + "." + nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
                  this.y.set(chave + ".tamanho", x1 - x0 + 1 + "," + (topo - y0 + 1) + "," + (z1 - z0 + 1));
                  this.y.set(chave + ".blocos", l);
                  this.salvar();
                  pl.sendMessage(
                     Component.text(
                        "Molde \""
                           + nome
                           + "\" salvo: "
                           + l.size()
                           + " blocos. Para copiar: fique onde quer a frente da nova construção, olhando para onde ela deve ficar, e use /reino molde construir "
                           + nome,
                        NamedTextColor.GREEN
                     )
                  );
               }
            } else {
               pl.sendMessage(Component.text("Molde grande demais (máximo " + max + "x32x" + max + ").", NamedTextColor.RED));
            }
         }
      } else {
         pl.sendMessage(
            Component.text(
               "Marque os dois cantos antes: /reino molde canto1 e /reino molde canto2 (em pé nos cantos opostos da construção).", NamedTextColor.RED
            )
         );
      }
   }

   private void moldeConstruir(Player pl, Dados.Reino r, String nome) {
      String chave = this.pm(r) + "." + nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
      List<String> l = this.y.getStringList(chave + ".blocos");
      if (l.isEmpty()) {
         pl.sendMessage(Component.text("Molde não encontrado. /reino molde lista", NamedTextColor.RED));
      } else {
         String[] tam = this.y.getString(chave + ".tamanho", "1,1,1").split(",");
         int sx = Integer.parseInt(tam[0]);
         int sy = Integer.parseInt(tam[1]);
         int sz = Integer.parseInt(tam[2]);
         Location base = pl.getLocation();
         if (!this.noTerritorio(r, base)) {
            pl.sendMessage(Component.text("Fique dentro do território do reino.", NamedTextColor.RED));
         } else {
            float yaw = Math.floorMod(Math.round(base.getYaw() / 90.0F), 4) * 90.0F;
            int giro = Math.floorMod(Math.round(yaw / 90.0F), 4);

            StructureRotation rot = switch (giro) {
               case 1 -> StructureRotation.CLOCKWISE_90;
               case 2 -> StructureRotation.CLOCKWISE_180;
               case 3 -> StructureRotation.COUNTERCLOCKWISE_90;
               default -> StructureRotation.NONE;
            };
            World w = base.getWorld();
            int ox = base.getBlockX();
            int oz = base.getBlockZ();
            int y0 = this.chao(w, ox, oz).getY() + 1;

            int[] frente = switch (giro) {
               case 1 -> new int[]{-1, 0};
               case 2 -> new int[]{0, -1};
               case 3 -> new int[]{1, 0};
               default -> new int[]{0, 1};
            };
            List<Evolucao.Op> fila = new ArrayList<>();
            Map<String, Evolucao.Op> pos = new LinkedHashMap<>();
            int minX = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxZ = Integer.MIN_VALUE;

            for (String s : l) {
               String[] a = s.split("\\|", 2);
               String[] c = a[0].split(",");
               int dx = Integer.parseInt(c[0]) - sx / 2;
               int dy = Integer.parseInt(c[1]);
               int dz = Integer.parseInt(c[2]);
               int rx;
               int rz;
               switch (giro) {
                  case 1:
                     rx = -dz;
                     rz = dx;
                     break;
                  case 2:
                     rx = -dx;
                     rz = -dz;
                     break;
                  case 3:
                     rx = dz;
                     rz = -dx;
                     break;
                  default:
                     rx = dx;
                     rz = dz;
               }

               int x = ox + frente[0] * 2 + rx + (giro == 1 ? 0 : 0);
               int z = oz + frente[1] * 2 + rz;

               BlockData bd;
               try {
                  bd = Bukkit.createBlockData(a[1]);
               } catch (IllegalArgumentException var38) {
                  continue;
               }

               bd.rotate(rot);
               Location loc = new Location(w, x, y0 + dy, z);
               if (!this.noTerritorio(r, loc)) {
                  pl.sendMessage(Component.text("A cópia sairia do território. Chegue mais para dentro.", NamedTextColor.RED));
                  return;
               }

               pos.put(x + "," + (y0 + dy) + "," + z, new Evolucao.Op(loc, bd, custoDe(bd.getMaterial())));
               minX = Math.min(minX, x);
               maxX = Math.max(maxX, x);
               minZ = Math.min(minZ, z);
               maxZ = Math.max(maxZ, z);
            }

            for (int x = minX; x <= maxX; x++) {
               for (int z = minZ; z <= maxZ; z++) {
                  for (int yy = y0; yy < y0 + sy; yy++) {
                     Block b = w.getBlockAt(x, yy, z);
                     if (!b.getType().isAir() && !Construtor.natural(b.getType())) {
                        pl.sendMessage(
                           Component.text("Tem construção no caminho em " + x + " " + yy + " " + z + ". Escolha um lugar livre.", NamedTextColor.RED)
                        );
                        return;
                     }
                  }
               }
            }

            for (int x = minX; x <= maxX; x++) {
               for (int z = minZ; z <= maxZ; z++) {
                  int yyx = y0 - 1;

                  for (int k = 0; k < 8; k++) {
                     Block b = w.getBlockAt(x, yyx, z);
                     if (b.getType().isSolid() && !Tag.LEAVES.isTagged(b.getType()) && !Tag.LOGS.isTagged(b.getType())) {
                        break;
                     }

                     fila.add(new Evolucao.Op(b.getLocation(), Material.COBBLESTONE.createBlockData(), "pedra"));
                     yyx--;
                  }

                  for (int yyxx = y0; yyxx < y0 + sy + 2; yyxx++) {
                     Block b = w.getBlockAt(x, yyxx, z);
                     if (!b.getType().isAir() && !pos.containsKey(x + "," + yyxx + "," + z)) {
                        fila.add(new Evolucao.Op(b.getLocation(), Material.AIR.createBlockData(), null));
                     }
                  }
               }
            }

            List<Evolucao.Op> corpo = new ArrayList<>(pos.values());
            corpo.sort(Comparator.<Evolucao.Op>comparingInt(o -> o.l().getBlockY()).thenComparingInt(o -> o.d().getMaterial().isSolid() ? 0 : 1));
            fila.addAll(corpo);
            this.iniciar(pl, r, "molde " + nome, fila);
         }
      }
   }

   private String pa(Dados.Reino r) {
      return "reinos." + r.id + ".ajudantes";
   }

   private void ajudantes() {
      for (Dados.Reino r : this.p.armazem.reinos.values()) {
         if (!r.npc && this.y.getBoolean(this.pa(r) + ".ligado", false)) {
            String loc = this.y.getString(this.pa(r) + ".bau");
            if (loc != null) {
               String[] a = loc.split(",");
               World w = Bukkit.getWorld(a[0]);
               if (w != null && w.isChunkLoaded(Integer.parseInt(a[1]) >> 4, Integer.parseInt(a[3]) >> 4)) {
                  Block b = w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                  String coordsBau = b.getX() + "," + b.getY() + "," + b.getZ();
                  if (b.getState() instanceof Chest bau && !coordsBau.equals(r.bauEstoque)) {
                     int lote = this.p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32);
                     int[] levar = new int[]{
                        Math.min(lote, this.disponivelRecurso(r, "madeira")),
                        Math.min(lote, this.disponivelRecurso(r, "pedra"))
                     };
                     Material[] itens = new Material[]{Material.OAK_PLANKS, Material.COBBLESTONE};
                     String[] cat = new String[]{"madeira", "pedra"};
                     boolean entregou = false;

                     for (int i = 0; i < 2; i++) {
                        if (levar[i] > 0) {
                           HashMap<Integer, ItemStack> sobra = bau.getInventory().addItem(new ItemStack(itens[i], levar[i]));
                           int entregue = levar[i] - sobra.values().stream().mapToInt(ItemStack::getAmount).sum();
                           if (entregue > 0) {
                              this.consumirRecurso(r, cat[i], entregue);
                              entregou = true;
                           }
                        }
                     }

                     if (entregou) {
                        w.playSound(b.getLocation(), Sound.BLOCK_BARREL_CLOSE, 0.6F, 1.0F);

                        for (Entity e : this.p.vida.entidades(r, "cidadao")) {
                           if (e instanceof Mob m
                              && !this.p.construtor.ocupadoEmObra(e.getUniqueId())
                              && !this.p.trabalho.ocupado(e.getUniqueId())
                              && m.getLocation().distanceSquared(b.getLocation()) < 2304.0) {
                              this.p.rotina.moverEmObra(r, m, b.getLocation().add(0.5, 1.0, 0.5));
                              break;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void invalidar(Location l) {
      for (Dados.Reino reino : this.p.armazem.reinos.values()) {
         if (this.noTerritorio(reino, l)) {
            Evolucao.Exame atual = this.exames.get(reino.id);
            if (atual != null) {
               atual.quando = 0L;
            }

            this.revisoes.merge(reino.id, 1, Integer::sum);
         }
      }
   }

   /** Invalida o cache e dispara reexame imediato (usado ao colocar/remover portas raciais). */
   public void invalidarEReexaminar(Location l) {
      if (l == null || l.getWorld() == null) {
         return;
      }
      String mundo = l.getWorld().getName();
      int raioMaxCfg = this.p.getConfig().getInt("reinos.raio-maximo", 250);
      for (Dados.Reino reino : this.p.armazem.reinos.values()) {
         if (mundo.equals(reino.mundo) && Math.hypot(l.getX() - reino.x, l.getZ() - reino.z) <= raioExame(reino.raio(), raioMaxCfg)) {
            this.invalidarExame(reino);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void quebrar(BlockBreakEvent e) {
      this.invalidar(e.getBlock().getLocation());
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void colocar(BlockPlaceEvent e) {
      this.invalidar(e.getBlock().getLocation());
      Player pl = e.getPlayer();
      Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
      if (r != null && this.y.getBoolean(this.pa(r) + ".ligado", false) && this.noTerritorio(r, e.getBlock().getLocation())) {
         pl.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 200, 0, true, false, true));
      }
   }

   public void comando(Player pl, Dados.Reino r, String sub, String[] a) {
      if (r == null) {
         pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED));
      } else {
         boolean rei = pl.getUniqueId().equals(r.dono);
         switch (sub) {
            case "requisitos":
               pl.sendMessage(Component.text("Examinando o território…", NamedTextColor.GRAY));
               this.examinar(r, ex -> this.mostrar(pl, r, ex), true);
               break;
            case "obra":
               String tipo = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
               if (tipo.equals("parar")) {
                  Evolucao.Obra o = this.obras.get(r.id);
                  if (o != null) {
                     this.terminar(o, false);
                     pl.sendMessage(Component.text("Obra parada.", NamedTextColor.YELLOW));
                  }

                  return;
               }

               if (!rei) {
                  pl.sendMessage(Component.text("Só o soberano dá ordens de obra.", NamedTextColor.RED));
                  return;
               }

               if (r.npc) {
                  return;
               }

               switch (tipo) {
                  case "estradas":
                     this.examinar(r, ex -> {
                        if (ex.portasDeCasa.isEmpty()) {
                           pl.sendMessage(Component.text("Nenhuma casa encontrada ainda (cama com teto e porta).", NamedTextColor.YELLOW));
                        } else {
                           this.iniciar(pl, r, "estradas", this.estradas(r, ex));
                        }
                     });
                     return;
                  case "luzes":
                     this.examinar(r, ex -> this.iniciar(pl, r, "luzes", this.luzes(r, ex)));
                     return;
                  case "palicada":
                     this.examinar(r, ex -> this.iniciar(pl, r, "paliçada", this.palicada(r, ex)));
                     return;
                  case "fazenda":
                     if (!this.noTerritorio(r, pl.getLocation())) {
                        pl.sendMessage(Component.text("Fique dentro do território.", NamedTextColor.RED));
                        return;
                     }

                     this.iniciar(pl, r, "fazenda", this.fazenda(r, pl.getLocation()));
                     return;
                  default:
                     pl.sendMessage(Component.text("Obras dos trabalhadores (gastam o estoque do reino):", NamedTextColor.GOLD));
                     pl.sendMessage(Component.text("/reino obra estradas · liga as portas das casas ao centro", NamedTextColor.YELLOW));
                     pl.sendMessage(Component.text("/reino obra luzes · postes com lampião nas estradas e em volta do centro", NamedTextColor.YELLOW));
                     pl.sendMessage(Component.text("/reino obra palicada · paliçada de troncos na borda do território", NamedTextColor.YELLOW));
                     pl.sendMessage(Component.text("/reino obra fazenda · fazenda 9x9 onde você está", NamedTextColor.YELLOW));
                     pl.sendMessage(
                        Component.text(
                           "/reino obra parar · "
                              + (
                                 this.obras.containsKey(r.id)
                                    ? "em andamento: "
                                       + this.obras.get(r.id).nome
                                       + " ("
                                       + this.obras.get(r.id).i * 100 / Math.max(1, this.obras.get(r.id).fila.size())
                                       + "%)"
                                    : "nenhuma obra agora"
                              ),
                           NamedTextColor.GRAY
                        )
                     );
                     return;
               }
            case "molde":
               String acao = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
               switch (acao) {
                  case "canto1":
                  case "canto2":
                     if (!this.noTerritorio(r, pl.getLocation())) {
                        pl.sendMessage(Component.text("Fique dentro do território.", NamedTextColor.RED));
                        return;
                     }

                     Location[] s = this.selecao.computeIfAbsent(pl.getUniqueId(), k -> new Location[2]);
                     Location l = pl.getLocation().getBlock().getLocation();
                     if (l.getBlock().getRelative(BlockFace.DOWN).getType().isSolid()) {
                        l.add(0.0, -1.0, 0.0);
                     }

                     s[acao.equals("canto1") ? 0 : 1] = l;
                     pl.sendMessage(
                        Component.text(
                           "Canto " + acao.charAt(5) + " marcado em " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + ".", NamedTextColor.GREEN
                        )
                     );
                     return;
                  case "salvar":
                     if (!rei) {
                        pl.sendMessage(Component.text("Só o soberano salva moldes.", NamedTextColor.RED));
                        return;
                     }

                     this.moldeSalvar(pl, r, a.length > 2 ? a[2] : "casa");
                     return;
                  case "construir":
                     if (!rei) {
                        pl.sendMessage(Component.text("Só o soberano manda construir.", NamedTextColor.RED));
                        return;
                     }

                     this.moldeConstruir(pl, r, a.length > 2 ? a[2] : "casa");
                     return;
                  case "apagar":
                     if (!rei) {
                        return;
                     }

                     this.y.set(this.pm(r) + "." + (a.length > 2 ? a[2] : ""), null);
                     this.salvar();
                     pl.sendMessage(Component.text("Molde apagado.", NamedTextColor.YELLOW));
                     return;
                  case "lista":
                     ConfigurationSection sec = this.y.getConfigurationSection(this.pm(r));
                     pl.sendMessage(
                        Component.text(
                           "Moldes: " + (sec != null && !sec.getKeys(false).isEmpty() ? String.join(", ", sec.getKeys(false)) : "nenhum"), NamedTextColor.GOLD
                        )
                     );
                     return;
                  default:
                     pl.sendMessage(Component.text("Moldes: construa uma vez, os trabalhadores copiam.", NamedTextColor.GOLD));
                     pl.sendMessage(
                        Component.text("1) /reino molde canto1 e /reino molde canto2 em cantos opostos do chão da construção", NamedTextColor.YELLOW)
                     );
                     pl.sendMessage(Component.text("2) /reino molde salvar <nome>", NamedTextColor.YELLOW));
                     pl.sendMessage(
                        Component.text("3) No lugar novo, olhe para onde a construção deve ficar: /reino molde construir <nome>", NamedTextColor.YELLOW)
                     );
                     pl.sendMessage(Component.text("/reino molde lista · /reino molde apagar <nome> · baús são copiados vazios", NamedTextColor.GRAY));
                     return;
               }
            case "ajudantes":
               String acaoAj = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
               if (!rei && !acaoAj.isEmpty()) {
                  pl.sendMessage(Component.text("Só o soberano organiza os ajudantes.", NamedTextColor.RED));
                  return;
               }

               switch (acaoAj) {
                  case "bau":
                     Block b = pl.getTargetBlockExact(6);
                     if (b == null || !(b.getState() instanceof Chest) || !this.noTerritorio(r, b.getLocation())) {
                        pl.sendMessage(Component.text("Olhe para um baú dentro do território.", NamedTextColor.RED));
                        return;
                     }

                     this.y.set(this.pa(r) + ".bau", b.getWorld().getName() + "," + b.getX() + "," + b.getY() + "," + b.getZ());
                     this.y.set(this.pa(r) + ".ligado", true);
                     this.salvar();
                     pl.sendMessage(
                        Component.text(
                           "Baú da obra definido. A cada minuto os ajudantes trazem até "
                              + this.p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32)
                              + " tábuas e "
                              + this.p.getConfig().getInt("evolucao.ajudantes-por-minuto", 32)
                              + " pedregulhos do estoque do reino. Quem constrói no território ganha Pressa.",
                           NamedTextColor.GREEN
                        )
                     );
                     break;
                  case "ligar":
                  case "desligar":
                     this.y.set(this.pa(r) + ".ligado", acaoAj.equals("ligar"));
                     this.salvar();
                     pl.sendMessage(Component.text("Ajudantes de obra " + (acaoAj.equals("ligar") ? "ligados." : "desligados."), NamedTextColor.YELLOW));
                     break;
                  default:
                     boolean on = this.y.getBoolean(this.pa(r) + ".ligado", false);
                     pl.sendMessage(
                        Component.text(
                           "Ajudantes de obra: "
                              + (on ? "ligados" : "desligados")
                              + (this.y.getString(this.pa(r) + ".bau") == null ? " · sem baú" : " · baú em " + this.y.getString(this.pa(r) + ".bau")),
                           NamedTextColor.GOLD
                        )
                     );
                     pl.sendMessage(Component.text("/reino ajudantes bau (olhando para um baú) · /reino ajudantes ligar|desligar", NamedTextColor.YELLOW));
               }
         }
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

   public static final class Exame {
      long quando;
      final Map<String, Integer> valores = new LinkedHashMap<>();
      final List<int[]> portasDeCasa = new ArrayList<>();
      final List<Moradias.Leito> leitos = new ArrayList<>();
      final Map<Moradias.Ponto, Moradias.Leito> leitosPorCama = new HashMap<>();
      Map<Moradias.Motivo, Integer> moradiasRecusadas = Map.of();
      final List<String> consertos = new ArrayList<>();
      int raio;

      int get(String k) {
         return this.valores.getOrDefault(k, 0);
      }
   }

   public record Item(String nome, int tem, int precisa) {
      boolean ok() {
         return this.tem >= this.precisa;
      }
   }

   public record Missao(String texto, boolean feita) {
   }

   final class Obra {
      int blocosColocados;
      final Dados.Reino r;
      final String nome;
      final List<Evolucao.Op> fila;
      int i;
      final List<UUID> equipe = new ArrayList<>();
      int multiplicador = 1;
      boolean instantaneo;
      boolean avisouFalta;
      long semMaterialDesde;
      boolean equipeLiberada;
      BukkitTask tarefa;

      Obra(Dados.Reino r, String nome, List<Evolucao.Op> fila) {
         this.r = r;
         this.nome = nome;
         this.fila = fila;
      }
   }

   public record PortaCustomizada(int x, int y, int z, int largura, int altura, int latX, int latZ) {
      public boolean proximaDeCama(int cx, int cy, int cz) {
         int alt = Math.max(1, this.altura);
         if (cy < this.y - 3 || cy > this.y + alt - 1 + 3) {
            return false;
         }

         int larg = Math.max(1, this.largura);
         for (int i = 0; i < larg; i++) {
            int px = this.x + this.latX * i;
            int pz = this.z + this.latZ * i;
            if (Math.abs(px - cx) <= 7 && Math.abs(pz - cz) <= 7) {
               return true;
            }
         }

         return false;
      }

      public boolean naFaixaMuralha(int centroX, int centroZ, int raioTerritorio) {
         int larg = Math.max(1, this.largura);
         for (int i = 0; i < larg; i++) {
            int px = this.x + this.latX * i;
            int pz = this.z + this.latZ * i;
            double d = Math.hypot(px - centroX, pz - centroZ);
            if (d <= raioTerritorio + 3 && d >= raioTerritorio * 0.55) {
               return true;
            }
         }

         return false;
      }

      public int[] ancora() {
         return new int[]{this.x, this.y, this.z};
      }
   }

   record Op(Location l, BlockData d, String custo) {
   }
}
