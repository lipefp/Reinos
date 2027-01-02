package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.colonia.Hut;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.ArvoreInteira;
import br.reinos.regras.EconomiaVila;
import br.reinos.regras.Moradias;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.FluidCollisionMode;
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
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Trabalho implements Listener {
   public static final List<String> ATIVIDADES = List.of("lenhador", "colheita", "frutos", "minerador", "cacador", "forja");
   public static final int MARGEM_EXTERNA_PADRAO = 28;
   public static final long COOLDOWN_FORJA_VAZIA_MS = 45000L;
   public static final int COLUNAS_PLANTACOES_POR_TIQUE = 512;
   public static final int COLUNAS_FORJA_POR_TIQUE = 256;
   public static final int MIN_ANIMAIS_CACA = 2;
   public static final long COOLDOWN_AVISO_PEDREIRA_MS = 600000L;
   private static final double TRECHO_MINIMO = 24.0;
   private static final double AVANCO_MINIMO_TRECHO = 4.0;
   private static final NamespacedKey K_MUNDO_SPAWN_X = new NamespacedKey("reinosmundo", "spawn_x");
   private static final NamespacedKey K_MUNDO_SPAWN_Z = new NamespacedKey("reinosmundo", "spawn_z");
   private final ReinosPlugin p;
   private final Random rnd = new Random();
   private final NamespacedKey kColocados;
   private final NamespacedKey kCargaColheita;
   private final NamespacedKey kCargaPostoAgricola;
   private final NamespacedKey kCargaMadeira;
   private final NamespacedKey kCargaMinerio;
   private final NamespacedKey kCategoriaMinerio;
   private final NamespacedKey kSeqMinerio;
   private final NamespacedKey kSeqMadeira;
   private final NamespacedKey kTipoMadeira;
   private final NamespacedKey kSeqColheita;
   private final Map<UUID, Long> retomarEntrega = new HashMap<>();
   private final Map<UUID, Trabalho.Tarefa> tarefas = new HashMap<>();
   private final Set<Location> alvosReservados = new HashSet<>();
   private final Set<UUID> presasReservadas = new HashSet<>();
   private final Map<UUID, Long> proximaBusca = new HashMap<>();
   private final Map<Motivo, Long> ocorrencias = new EnumMap<>(Motivo.class);
   private int cursor;
   static final int ROTAS_TERRESTRES_POR_TIQUE = 4;
   private final FilaRotasTrabalho rotasTerrestres = new FilaRotasTrabalho();
   private int picoRotasTerrestres;
   private final Map<UUID, RotaEntrega> rotasEntrega = new HashMap<>();
   private int orcamentoEntregas;
   private int passosVarredura;

   private final EnumMap<BloqueioRota, Long> bloqueiosRota = new EnumMap<>(BloqueioRota.class);

   public enum BloqueioRota { SEM_MOVIMENTO, SEM_APROXIMACAO }

   public Map<BloqueioRota, Long> diagnosticoRotas() {
      return Map.copyOf(this.bloqueiosRota);
   }

   public enum Motivo {
      CONCLUIDA, ALVO_INVALIDO, SEM_ROTA, PRAZO, EXPEDIENTE, INDISPONIVEL, RECONFIGURADA, ENTREGA_PENDENTE
   }

   public Map<Motivo, Long> diagnostico() {
      return Map.copyOf(this.ocorrencias);
   }

   private void contar(Motivo motivo) {
      this.ocorrencias.merge(motivo, 1L, Long::sum);
   }

   private void liberar(UUID id, Motivo motivo) {
      this.rotasTerrestres.cancelar(id);
      Tarefa t = this.tarefas.remove(id);
      if (t != null) {
         if (reservaBloco(t.tipo)) {
            this.alvosReservados.remove(t.alvo);
         }
         if (t.presa != null) {
            this.presasReservadas.remove(t.presa.getUniqueId());
         }
         this.contar(motivo);
      }
   }

   private static boolean reservaBloco(Tipo tipo) {
      return tipo != Tipo.FORJA && tipo != Tipo.CACA && tipo != Tipo.ESPIAR;
   }

   private boolean reservar(Tarefa t) {
      if (t.presa != null) {
         return this.presasReservadas.add(t.presa.getUniqueId());
      }
      return !reservaBloco(t.tipo) || this.alvosReservados.add(t.alvo);
   }
   private final Map<Location, Long> inalcancaveis = new HashMap<>();
   public final Map<String, Map<String, Integer>> feito = new HashMap<>();
   private final Map<String, Map<String, Double>> restosCota = new HashMap<>();
   private final Map<String, Location> forjas = new HashMap<>();
   private final Map<String, Long> forjaBuscadaEm = new HashMap<>();
   private final Map<String, Trabalho.VarreduraForja> varredurasForja = new HashMap<>();
   private final Map<String, Long> forjaAvancadaEm = new HashMap<>();
   private final Map<String, List<Location>> plantacoes = new HashMap<>();
   private final Map<String, Long> varridoEm = new HashMap<>();
   private final Map<String, Trabalho.VarreduraPlantacoes> varredurasPlantacoes = new HashMap<>();
   private final Map<String, Long> plantacoesAvancadasEm = new HashMap<>();
   private final Map<String, Long> avisoPedreiraEsgotada = new HashMap<>();

   public String estado(UUID u) {
      Trabalho.Tarefa t = this.tarefas.get(u);
      return t == null
         ? "sem tarefa"
         : t.tipo
            + " em "
            + t.alvo.getBlockX()
            + ","
            + t.alvo.getBlockY()
            + ","
            + t.alvo.getBlockZ()
            + " há "
            + (System.currentTimeMillis() - t.criada) / 1000L
            + "s";
   }

   public Trabalho(ReinosPlugin p) {
      this.p = p;
      this.kColocados = new NamespacedKey(p, "troncos_colocados");
      this.kCargaPostoAgricola = new NamespacedKey(p, "carga_posto_agricola");
      this.kCargaColheita = new NamespacedKey(p, "carga_colheita");
      this.kCargaMadeira = new NamespacedKey(p, "carga_madeira");
      this.kCargaMinerio = new NamespacedKey(p, "carga_minerio");
      this.kCategoriaMinerio = new NamespacedKey(p, "carga_minerio_categoria");
      this.kSeqMinerio = new NamespacedKey(p, "carga_minerio_sequencia");
      this.kSeqMadeira = new NamespacedKey(p, "carga_madeira_sequencia");
      this.kTipoMadeira = new NamespacedKey(p, "carga_madeira_tipo");
      this.kSeqColheita = new NamespacedKey(p, "carga_colheita_sequencia");
   }

   private static long pack(Block b) {
      return (long)(b.getX() & 15) << 40 | (long)(b.getZ() & 15) << 32 | b.getY() & 4294967295L;
   }

   private Set<Long> colocados(Chunk c) {
      long[] arr = c.getPersistentDataContainer().get(this.kColocados, PersistentDataType.LONG_ARRAY);
      HashSet<Long> s = new HashSet<>();
      if (arr != null) {
         for (long v : arr) {
            s.add(v);
         }
      }

      return s;
   }

   private void salvarColocados(Chunk c, Set<Long> s) {
      c.getPersistentDataContainer().set(this.kColocados, PersistentDataType.LONG_ARRAY, s.stream().mapToLong(Long::longValue).toArray());
   }

   public boolean colocadoPorJogador(Block b) {
      return this.colocados(b.getChunk()).contains(pack(b));
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void colocou(BlockPlaceEvent e) {
      Material tipo = e.getBlock().getType();
      if (Tag.LOGS.isTagged(tipo)) {
         Chunk c = e.getBlock().getChunk();
         Set<Long> s = this.colocados(c);
         s.add(pack(e.getBlock()));
         this.salvarColocados(c, s);
      } else if (ehBlocoForja(tipo)) {
         Location loc = e.getBlock().getLocation();
         for (Dados.Reino r : this.p.armazem.reinos.values()) {
            Location c = this.centro(r);
            if (c != null && c.getWorld().equals(loc.getWorld()) && Math.hypot(loc.getX() - c.getX(), loc.getZ() - c.getZ()) <= this.raio(r) + this.margemExterna() + 2) {
               this.forjaBuscadaEm.remove(r.id);
               this.varredurasForja.remove(r.id);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void quebrou(BlockBreakEvent e) {
      if (Tag.LOGS.isTagged(e.getBlock().getType())) {
         Chunk c = e.getBlock().getChunk();
         Set<Long> s = this.colocados(c);
         if (s.remove(pack(e.getBlock()))) {
            this.salvarColocados(c, s);
         }
      }
   }

   private boolean arvoreProtegida(Block b) {
      return this.colocadoPorJogador(b) || this.p.construtor.protegidoDaColeta(b);
   }

   public void marcarColocado(Block b) {
      Chunk c = b.getChunk();
      Set<Long> s = this.colocados(c);
      s.add(pack(b));
      this.salvarColocados(c, s);
   }

   private Location centro(Dados.Reino r) {
      return this.p.vida.centro(r);
   }

   private int raio(Dados.Reino r) {
      return r.raio();
   }

   public static String normalizarAtividade(String entrada) {
      if (entrada == null) {
         return null;
      }

      return switch (entrada.trim().toLowerCase(Locale.ROOT)) {
         case "lenhador", "arvore", "arvores", "árvore", "árvores", "madeira" -> "lenhador";
         case "colheita", "fazendeiro", "plantacao", "plantacoes", "plantação", "plantações", "alga", "algas" -> "colheita";
         case "frutos", "fruto", "coletor", "bagas" -> "frutos";
         case "minerador", "pedreira", "minerar" -> "minerador";
         case "cacador", "caçador", "caca", "caça" -> "cacador";
         case "forja", "ferreiro" -> "forja";
         default -> null;
      };
   }

   public static String rotuloAtividade(String atividade) {
      return switch (atividade) {
         case "lenhador" -> "Lenhador (árvores)";
         case "colheita" -> "Colheita (plantações/algas)";
         case "frutos" -> "Frutos (bagas/melancia/abóbora)";
         case "minerador" -> "Minerador (pedreira)";
         case "cacador" -> "Caçador (animais)";
         case "forja" -> "Forja (bigorna/fornalha)";
         default -> atividade;
      };
   }

   public static boolean apenasFora(Dados.Reino r, String atividade) {
      return r != null && atividade != null && r.trabalhoFora.contains(atividade);
   }

   public static boolean alvoPermitidoNaZona(double distCentro, int raioReino, boolean apenasFora, int margemExterna) {
      int raio = Math.max(1, raioReino);
      if (apenasFora) {
         return distCentro > raio && distCentro <= raio + Math.max(8, margemExterna);
      } else {
         return distCentro <= raio;
      }
   }

   public int margemExterna() {
      return Math.max(8, Math.min(64, this.p.getConfig().getInt("cidadaos.margem-trabalho-fora", MARGEM_EXTERNA_PADRAO)));
   }

   public boolean trabalhandoFora(UUID u) {
      Trabalho.Tarefa t = this.tarefas.get(u);
      return t != null && t.externa;
   }

   public void reconfigurar(Dados.Reino r) {
      if (r != null) {
         this.varridoEm.remove(r.id);
         this.plantacoes.remove(r.id);
         this.varredurasPlantacoes.remove(r.id);
         this.plantacoesAvancadasEm.remove(r.id);
         this.forjas.remove(r.id);
         this.forjaBuscadaEm.remove(r.id);
         this.varredurasForja.remove(r.id);
         this.forjaAvancadaEm.remove(r.id);
         for (Entity e : this.p.vida.entidades(r, "cidadao")) {
            Trabalho.Tarefa t = this.tarefas.get(e.getUniqueId());
            if (t != null && !this.alvoValidoParaAtividade(r, atividadeDe(t.tipo), t.alvo)) {
               this.liberar(e.getUniqueId(), Motivo.RECONFIGURADA);
               if (e instanceof Mob m) {
                  m.getPathfinder().stopPathfinding();
                  m.getEquipment().setItemInMainHand(null);
               }
            }
         }
      }
   }

   public static double raioBuscaEntidades(int raioReino, int margemTrabalhoFora) {
      return Math.max(0, raioReino) + Math.max(48, Math.max(0, margemTrabalhoFora) + 16);
   }

   public static boolean devePularBuscaForja(boolean temForjaEmCache, long ultimaBuscaVazia, long agora) {
      return !temForjaEmCache && ultimaBuscaVazia > 0L && agora - ultimaBuscaVazia < COOLDOWN_FORJA_VAZIA_MS;
   }

   public static int limparTarefasOrfas(Map<UUID, ?> tarefas, Set<UUID> cidadaosAtivos) {
      if (tarefas == null || tarefas.isEmpty()) {
         return 0;
      }
      int antes = tarefas.size();
      if (cidadaosAtivos == null || cidadaosAtivos.isEmpty()) {
         tarefas.clear();
      } else {
         tarefas.keySet().retainAll(cidadaosAtivos);
      }
      return antes - tarefas.size();
   }

   public static long timeoutTarefaMs(double distanciaInicial, boolean externa) {
      long base = externa ? 60000L : 45000L;
      long deslocamento = Math.round(Math.max(0.0, distanciaInicial) * 800.0);
      return Math.max(base, Math.min(180000L, 45000L + deslocamento));
   }

   public static boolean tarefaTravada(long agora, long ultimoAvanco, long ultimoMovimento, boolean externa) {
      return bloqueioRota(agora, ultimoAvanco, ultimoMovimento, externa) != null;
   }

   public static BloqueioRota bloqueioRota(long agora, long ultimoAvanco, long ultimoMovimento, boolean externa) {
      if (agora - ultimoMovimento > 10000L) return BloqueioRota.SEM_MOVIMENTO;
      long limiteDesvio = externa ? 20000L : 15000L;
      return agora - ultimoAvanco > limiteDesvio ? BloqueioRota.SEM_APROXIMACAO : null;
   }

   private static boolean ehBlocoForja(Material m) {
      return m == Material.ANVIL
         || m == Material.CHIPPED_ANVIL
         || m == Material.DAMAGED_ANVIL
         || m == Material.SMITHING_TABLE
         || m == Material.BLAST_FURNACE;
   }

   public static String resolverProfissao(String profissaoPdc, String nomeCustom) {
      if (profissaoPdc != null && !profissaoPdc.isBlank()) {
         String norm = profissaoPdc.trim().toUpperCase(Locale.ROOT);
         switch (norm) {
            case "LENHADOR", "FAZENDEIRO", "COLETOR", "MINERADOR", "CACADOR", "FERREIRO":
               return norm;
            case "CAÇADOR":
               return "CACADOR";
            default:
               break;
         }
      }

      if (nomeCustom != null && !nomeCustom.isBlank()) {
         if (nomeCustom.contains("Lenhador")) {
            return "LENHADOR";
         } else if (nomeCustom.contains("Fazendeiro")) {
            return "FAZENDEIRO";
         } else if (nomeCustom.contains("Coletor")) {
            return "COLETOR";
         } else if (nomeCustom.contains("Minerador")) {
            return "MINERADOR";
         } else if (nomeCustom.contains("Caçador") || nomeCustom.contains("Cacador")) {
            return "CACADOR";
         } else if (nomeCustom.contains("Ferreiro")) {
            return "FERREIRO";
         }
      }

      return null;
   }

   public static boolean ehSoloArvoreValido(Material m) {
      return m == Material.DIRT
         || m == Material.GRASS_BLOCK
         || m == Material.PODZOL
         || m == Material.COARSE_DIRT
         || m == Material.MYCELIUM
         || m == Material.ROOTED_DIRT
         || m == Material.MUD
         || m == Material.MOSS_BLOCK
         || m == Material.SNOW_BLOCK
         || m == Material.MUDDY_MANGROVE_ROOTS;
   }

   public static Integer proximaCamadaDisponivel(int yTopo, int yFundo, IntPredicate temAlvoAlcancavel) {
      for (int y = yTopo; y >= yFundo; y--) {
         if (temAlvoAlcancavel.test(y)) {
            return y;
         }
      }
      return null;
   }

   public static boolean deveAvisarPedreiraEsgotada(boolean npc, boolean apenasFora, boolean temBlocoCavavel, long ultimoAviso, long agora) {
      return !npc && !apenasFora && !temBlocoCavavel && (ultimoAviso <= 0L || agora - ultimoAviso >= COOLDOWN_AVISO_PEDREIRA_MS);
   }

   public static boolean emRaioSpawn(double x, double z, double spawnX, double spawnZ, int raio) {
      return raio > 0 && Math.hypot(x - spawnX, z - spawnZ) <= raio;
   }

   private static boolean ehRochaExterna(Material m) {
      return m == Material.STONE
         || m == Material.COBBLESTONE
         || m == Material.DEEPSLATE
         || m == Material.ANDESITE
         || m == Material.DIORITE
         || m == Material.GRANITE
         || m == Material.TUFF
         || m.name().endsWith("_ORE")
         || m == Material.GRAVEL;
   }

   private static String atividadeDe(Trabalho.Tipo tipo) {
      return switch (tipo) {
         case ARVORE -> "lenhador";
         case COLHEITA, ALGA -> "colheita";
         case FRUTO -> "frutos";
         case PEDREIRA -> "minerador";
         case CACA -> "cacador";
         case FORJA -> "forja";
         default -> null;
      };
   }

   private boolean dentroDoReino(Dados.Reino r, Location l) {
      Location c = this.centro(r);
      return c != null && l.getWorld() != null && l.getWorld().equals(c.getWorld()) && Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ()) <= this.raio(r);
   }

   private boolean noSpawnReinosMundo(Location l) {
      World w = l.getWorld();
      if (w == null || w.getEnvironment() != World.Environment.NORMAL) {
         return false;
      }

      Plugin mundoPl = Bukkit.getPluginManager().getPlugin("ReinosMundo");
      if (mundoPl == null || !mundoPl.isEnabled()) {
         return false;
      }

      if (!mundoPl.getConfig().getBoolean("spawn.ativo", true)) {
         return false;
      }

      int raioMundo = Math.max(26, mundoPl.getConfig().getInt("spawn.raio-protecao", 80));
      PersistentDataContainer pdc = w.getPersistentDataContainer();
      double sx;
      double sz;
      if (pdc.has(K_MUNDO_SPAWN_X, PersistentDataType.INTEGER) && pdc.has(K_MUNDO_SPAWN_Z, PersistentDataType.INTEGER)) {
         sx = pdc.get(K_MUNDO_SPAWN_X, PersistentDataType.INTEGER) + 0.5;
         sz = pdc.get(K_MUNDO_SPAWN_Z, PersistentDataType.INTEGER) + 0.5;
      } else {
         Location sp = w.getSpawnLocation();
         sx = sp.getBlockX() + 0.5;
         sz = sp.getBlockZ() + 0.5;
      }

      return emRaioSpawn(l.getX(), l.getZ(), sx, sz, raioMundo);
   }

   private boolean emAreaBloqueadaExterna(Dados.Reino r, Location l) {
      if (l == null || l.getWorld() == null) {
         return true;
      }

      Dados.Reino dono = this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ());
      if (dono != null && dono != r) {
         return true;
      }

      if (this.p.noSpawnProtegido(l) || this.noSpawnReinosMundo(l)) {
         return true;
      }

      return false;
   }

   private boolean alvoValidoParaAtividade(Dados.Reino r, String atividade, Location l) {
      Location c = this.centro(r);
      if (c == null || l == null || l.getWorld() == null || !l.getWorld().equals(c.getWorld())) {
         return false;
      }

      boolean fora = apenasFora(r, atividade);
      double dist = Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ());
      if (!alvoPermitidoNaZona(dist, this.raio(r), fora, this.margemExterna())) {
         return false;
      }

      return !this.emAreaBloqueadaExterna(r, l);
   }

   private boolean noTerritorio(Dados.Reino r, Location l) {
      Location c = this.centro(r);
      return c != null && l != null && c.getWorld().equals(l.getWorld()) && Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ()) <= this.raio(r);
   }

   private List<Location> postosTerrestres(Dados.Reino reino, Mob morador, Block alvo, double alcance) {
      List<Location> postos = new ArrayList<>();
      boolean pequena = Evolucao.racaPequena(this.p.vida.racaDo(reino));
      World mundo = alvo.getWorld();
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            int x = alvo.getX() + dx;
            int z = alvo.getZ() + dz;
            if (!mundo.isChunkLoaded(x >> 4, z >> 4)) {
               continue;
            }
            for (int dy = -1; dy <= 1; dy++) {
               int y = alvo.getY() + dy;
               if (y <= mundo.getMinHeight() || y + 1 >= mundo.getMaxHeight()) {
                  continue;
               }
               Block pe = mundo.getBlockAt(x, y, z);
               if (!pe.isPassable() || pe.isLiquid() || !pe.getRelative(BlockFace.DOWN).getType().isSolid()
                  || !pequena && !pe.getRelative(BlockFace.UP).isPassable()) {
                  continue;
               }
               Location posto = pe.getLocation().add(0.5, 0, 0.5);
               Location olhos = posto.clone().add(0, morador.getEyeHeight(), 0);
               if (olhos.distanceSquared(alvo.getLocation().add(0.5, 0.5, 0.5)) <= alcance * alcance
                  && !this.emAreaBloqueadaExterna(reino, posto) && !Evolucao.dentroDeCasaPrivada(reino, x, z)
                  && acessoAoAlvo(olhos, alvo.getLocation())) {
                  postos.add(posto);
               }
            }
         }
      }
      Location origem = morador.getLocation();
      postos.sort(Comparator.comparingDouble(origem::distanceSquared));
      return postos;
   }

   public Block arvoreNatural(Dados.Reino r, Location perto) { return arvoreNatural(r,perto,null); }

   public Block arvoreNatural(Dados.Reino r, Location perto, br.reinos.colonia.Area area) {
      World w = perto.getWorld();
      Location c = this.centro(r);
      int rr = Math.max(8, this.raio(r));
      boolean fora = apenasFora(r, "lenhador");
      int margem = this.margemExterna();
      int tentativas = area == null ? (fora ? 56 : 32) : 96;

      for (int tent = 0; tent < tentativas; tent++) {
         int x;
         int z;
         if (area != null) {
            x = area.minX() + this.rnd.nextInt(area.maxX() - area.minX() + 1);
            z = area.minZ() + this.rnd.nextInt(area.maxZ() - area.minZ() + 1);
         } else if (fora && c != null) {
            double ang = this.rnd.nextDouble() * Math.PI * 2.0;
            double dist = rr + 0.8 + this.rnd.nextDouble() * Math.max(4.0, margem - 1.0);
            x = c.getBlockX() + (int)Math.round(Math.cos(ang) * dist);
            z = c.getBlockZ() + (int)Math.round(Math.sin(ang) * dist);
         } else {
            boolean local = tent % 3 != 0 || c == null;
            int raioLocal = Math.min(24, rr);
            x = local ? perto.getBlockX() + this.rnd.nextInt(2 * raioLocal + 1) - raioLocal : c.getBlockX() + this.rnd.nextInt(2 * rr + 1) - rr;
            z = local ? perto.getBlockZ() + this.rnd.nextInt(2 * raioLocal + 1) - raioLocal : c.getBlockZ() + this.rnd.nextInt(2 * rr + 1) - rr;
         }

         Leaves lv;
         Block topo;
         BlockData blockData;
         if (w.isChunkLoaded(x >> 4, z >> 4)
            && (blockData = (topo = w.getHighestBlockAt(x, z)).getBlockData()) instanceof Leaves
            && !(lv = (Leaves)blockData).isPersistent()
            && this.alvoValidoParaAtividade(r, "lenhador", topo.getLocation())) {
            Block b = topo;
            int lim = 0;

            while (
               lim++ < 12
                  && !Tag.LOGS.isTagged(b.getType())
                  && ((b = b.getRelative(BlockFace.DOWN)).getBlockData() instanceof Leaves || Tag.LOGS.isTagged(b.getType()))
            ) {
            }

            if (!Tag.LOGS.isTagged(b.getType())) {
               Block achou = null;

               for (int dx = -2; dx <= 2 && achou == null; dx++) {
                  for (int dz = -2; dz <= 2 && achou == null; dz++) {
                     for (int dy = -4; dy <= 0 && achou == null; dy++) {
                        Block q = topo.getRelative(dx, dy, dz);
                        if (Tag.LOGS.isTagged(q.getType())) {
                           achou = q;
                        }
                     }
                  }
               }

               if (achou == null) {
                  continue;
               }

               b = achou;
            }

            while (Tag.LOGS.isTagged(b.getRelative(BlockFace.DOWN).getType())) {
               b = b.getRelative(BlockFace.DOWN);
            }

            if ((area == null || area.contem(b.getX(),b.getY(),b.getZ()))
               && this.alvoValidoParaAtividade(r, "lenhador", b.getLocation())
               && !this.arvoreProtegida(b)
               && !this.alvosReservados.contains(b.getLocation())
               && !this.inalcancavel(b.getLocation())
               && ehSoloArvoreValido(b.getRelative(BlockFace.DOWN).getType())) {
               return b;
            }
         }
      }

      return null;
   }

   private List<Location> plantacoes(Dados.Reino r) {
      long agora = System.currentTimeMillis();
      Trabalho.VarreduraPlantacoes scan = this.varredurasPlantacoes.get(r.id);
      if (scan == null && (!this.plantacoes.containsKey(r.id) || agora - this.varridoEm.getOrDefault(r.id, 0L) >= 20000L)) {
         Location c = this.centro(r);
         if (c != null) {
            boolean precisaFora = apenasFora(r, "colheita") || apenasFora(r, "frutos");
            int rr = this.raio(r) + (precisaFora ? this.margemExterna() : 0);
            scan = new Trabalho.VarreduraPlantacoes(c.clone(), rr);
            this.varredurasPlantacoes.put(r.id, scan);
         }
      }

      if (scan != null && agora - this.plantacoesAvancadasEm.getOrDefault(r.id, 0L) >= 900L) {
         this.plantacoesAvancadasEm.put(r.id, agora);
         this.avancarVarreduraPlantacoes(r, scan, agora);
      }

      List<Location> prontas = this.plantacoes.get(r.id);
      if (prontas != null && !prontas.isEmpty()) {
         return prontas;
      }
      Trabalho.VarreduraPlantacoes emCurso = this.varredurasPlantacoes.get(r.id);
      return emCurso != null ? emCurso.encontradas : (prontas != null ? prontas : List.of());
   }

   private void avancarVarreduraPlantacoes(Dados.Reino r, Trabalho.VarreduraPlantacoes scan, long agora) {
      World w = scan.centro.getWorld();
      if (w == null) {
         this.varredurasPlantacoes.remove(r.id);
         return;
      }

      int cx = scan.centro.getBlockX();
      int cy = scan.centro.getBlockY();
      int cz = scan.centro.getBlockZ();
      int processadas = 0;
      boolean tritao = this.tritao(r);
      int limiteColunas = tritao ? 96 : COLUNAS_PLANTACOES_POR_TIQUE;

      while (scan.dx <= scan.rr && processadas < limiteColunas && this.passosVarredura > 0) {
         this.passosVarredura--;
         int x = cx + scan.dx;
         int z = cz + scan.dz;
         if (Math.hypot(scan.dx, scan.dz) <= scan.rr && w.isChunkLoaded(x >> 4, z >> 4)) {
            processadas++;
            int y0 = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);

            int inicioY = tritao ? Math.min(y0 + 1, cy + 18) : y0 + 1;
            int fimY = tritao ? Math.min(y0 - 2, cy - 18) : y0 - 2;
            for (int y = inicioY; y >= fimY; y--) {
               if (y < w.getMinHeight() || y >= w.getMaxHeight()) {
                  continue;
               }
               Block b = w.getBlockAt(x, y, z);
               Material m = b.getType();
               if (m == Material.WHEAT
                  || m == Material.CARROTS
                  || m == Material.POTATOES
                  || m == Material.BEETROOTS
                  || m == Material.SWEET_BERRY_BUSH
                  || m == Material.MELON
                  || m == Material.PUMPKIN) {
                  boolean ehFruto = m == Material.SWEET_BERRY_BUSH || m == Material.MELON || m == Material.PUMPKIN;
                  if ((!tritao || !ehFruto && HabitatCidadao.coberto(b.getLocation()))
                     && this.alvoValidoParaAtividade(r, ehFruto ? "frutos" : "colheita", b.getLocation())) {
                     scan.encontradas.add(b.getLocation());
                  }
                  if (!tritao) {
                     break;
                  }
               }
            }
         }

         scan.dz++;
         if (scan.dz > scan.rr) {
            scan.dz = -scan.rr;
            scan.dx++;
         }
      }

      if (scan.dx > scan.rr) {
         this.plantacoes.put(r.id, scan.encontradas);
         this.varridoEm.put(r.id, agora);
         this.varredurasPlantacoes.remove(r.id);
      }
   }

   private boolean madura(Block b, boolean fruto) {
      Material m = b.getType();
      if (!fruto) {
         Ageable ag;
         BlockData blockData;
         return (m == Material.WHEAT || m == Material.CARROTS || m == Material.POTATOES || m == Material.BEETROOTS)
            && (blockData = b.getBlockData()) instanceof Ageable
            && (ag = (Ageable)blockData).getAge() == ag.getMaximumAge()
            && b.getRelative(BlockFace.DOWN).getType() == Material.FARMLAND;
      } else if (m == Material.SWEET_BERRY_BUSH) {
         BlockData blockData = b.getBlockData();
         Ageable ag;
         return blockData instanceof Ageable && (ag = (Ageable)blockData).getAge() >= 2;
      } else {
         return (m == Material.MELON || m == Material.PUMPKIN) && this.temCaule(b);
      }
   }

   private Block colheitaMadura(Dados.Reino r, Location perto, boolean fruto) {
      return this.colheitaMadura(r, perto, fruto, null);
   }

   private static boolean noPosto(Hut posto, Location local) {
      return posto == null || posto.mundo().equals(local.getWorld().getName())
         && posto.area().contem(local.getBlockX(), local.getBlockY(), local.getBlockZ());
   }

   private Block colheitaMadura(Dados.Reino r, Location perto, boolean fruto, Hut posto) {
      Block melhor = null;
      double md = Double.MAX_VALUE;

      for (Location l : this.plantacoes(r)) {
         if (!noPosto(posto, l)) continue;
         if (!l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
            continue;
         }
         Block b = l.getBlock();
         double d;
         if (this.alvoValidoParaAtividade(r, fruto ? "frutos" : "colheita", l)
            && (!this.tritao(r) || this.canteiroTritao(r, b))
            && this.madura(b, fruto)
            && !this.alvosReservados.contains(b.getLocation())
            && !this.inalcancavel(l)
            && (d = l.distanceSquared(perto)) < md) {
            md = d;
            melhor = b;
         }
      }

      return melhor;
   }

   private boolean canteiroTritao(Dados.Reino r, Block b) {
      Location local = b.getLocation();
      return this.dentroDoReino(r, local) && !Evolucao.dentroDeCasaPrivada(r, b.getX(), b.getZ())
         && !HabitatCidadao.agua(b) && HabitatCidadao.coberto(local);
   }

   private boolean temCaule(Block b) {
      for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
         Material m = b.getRelative(f).getType();
         if (m == Material.ATTACHED_MELON_STEM || m == Material.ATTACHED_PUMPKIN_STEM) {
            return true;
         }
      }

      return false;
   }

   private int[] pedreira(Dados.Reino r) {
      if (r.pedreira == null) {
         return null;
      } else {
         String[] v = r.pedreira.split(",");
         return new int[]{Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2])};
      }
   }

   private static boolean cavavel(Material m) {
      return m == Material.STONE
         || m == Material.COBBLESTONE
         || m == Material.DEEPSLATE
         || m == Material.ANDESITE
         || m == Material.DIORITE
         || m == Material.GRANITE
         || m == Material.TUFF
         || m.name().endsWith("_ORE")
         || m == Material.GRAVEL
         || m == Material.DIRT;
   }

   private static final List<BlockFace> VIZINHOS_PEDREIRA = List.of(
      BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

   private boolean extracaoSegura(Dados.Reino reino, Block bloco, Location morador) {
      Location alvo = bloco.getLocation();
      World mundo = bloco.getWorld();
      if (!cavavel(bloco.getType()) || !this.alvoValidoParaAtividade(reino, "minerador", alvo)
         || Evolucao.dentroDeCasaPrivada(reino, bloco.getX(), bloco.getZ())
         || this.p.construtor.alteradoPorJogador(bloco) || this.p.construtor.protegidoDaColeta(bloco)
         || this.p.huts != null && this.p.huts.emAreaDePosto(reino, bloco)) {
         return false;
      }
      if (morador != null && morador.getBlockX() == bloco.getX() && morador.getBlockZ() == bloco.getZ()
         && morador.getBlockY() - 1 == bloco.getY()) {
         return false;
      }
      for (BlockFace face : VIZINHOS_PEDREIRA) {
         int x = bloco.getX() + face.getModX();
         int y = bloco.getY() + face.getModY();
         int z = bloco.getZ() + face.getModZ();
         if (y < mundo.getMinHeight() || y >= mundo.getMaxHeight() || !mundo.isChunkLoaded(x >> 4, z >> 4)) {
            return false;
         }
         Material vizinho = mundo.getBlockAt(x, y, z).getType();
         if (vizinho == Material.LAVA || face == BlockFace.UP && vizinho.hasGravity()) {
            return false;
         }
      }
      return true;
   }

   private Block blocoPedreira(Dados.Reino r, Location perto) {
      int[] q = this.pedreira(r);
      boolean fora = apenasFora(r, "minerador");
      Location centro = this.centro(r);
      if (q != null && !fora && centro != null && centro.getWorld() != null) {
         World w = centro.getWorld();
         boolean algumCavavelNaPedreira = false;
         boolean pedreiraCarregada = true;

         for (int y = Math.min(q[1], w.getMaxHeight() - 1); y >= Math.max(r.pedreiraFundo, w.getMinHeight()); y--) {
            Block melhor = null;
            double md = Double.MAX_VALUE;

            for (int x = q[0]; x < q[0] + 7; x++) {
               for (int z = q[2]; z < q[2] + 7; z++) {
                  if (!w.isChunkLoaded(x >> 4, z >> 4)) {
                     pedreiraCarregada = false;
                     continue;
                  }
                  Block b = w.getBlockAt(x, y, z);
                  if (this.extracaoSegura(r, b, perto)) {
                     algumCavavelNaPedreira = true;
                     if (!this.inalcancavel(b.getLocation()) && !this.alvosReservados.contains(b.getLocation())) {
                        double d = perto == null ? 0.0 : b.getLocation().distanceSquared(perto);
                        if (d < md) {
                           md = d;
                           melhor = b;
                        }
                     }
                  }
               }
            }

            if (melhor != null) {
               return melhor;
            }
            // Se toda esta camada estava em inalcancaveis, continua para a próxima camada disponível
         }

         if (pedreiraCarregada) {
            long agora = System.currentTimeMillis();
            if (deveAvisarPedreiraEsgotada(r.npc, fora, algumCavavelNaPedreira, this.avisoPedreiraEsgotada.getOrDefault(r.id, 0L), agora)) {
               this.avisoPedreiraEsgotada.put(r.id, agora);
               Component msg = Component.text(
                  "⛏ A pedreira de " + r.nome + " está sem blocos seguros. Revise a área ou use /reino trabalho minerador fora.",
                  NamedTextColor.YELLOW
               );
               for (UUID u : r.membros) {
                  Player pl = Bukkit.getPlayer(u);
                  if (pl != null) {
                     pl.sendMessage(msg);
                  }
               }
            }
         }
      }

      return fora ? this.blocoMineracaoExterna(r, perto) : null;
   }

   private Block blocoMineracaoExterna(Dados.Reino r, Location perto) {
      Location c = this.centro(r);
      if (c == null || c.getWorld() == null) {
         return null;
      }

      World w = c.getWorld();
      int raioReino = this.raio(r);
      int margem = this.margemExterna();
      Block melhor = null;
      double md = Double.MAX_VALUE;

      for (int tent = 0; tent < 36; tent++) {
         double ang = this.rnd.nextDouble() * Math.PI * 2.0;
         double dist = raioReino + 1.5 + this.rnd.nextDouble() * Math.max(4.0, margem - 2.0);
         int x = (int)Math.floor(c.getX() + Math.cos(ang) * dist);
         int z = (int)Math.floor(c.getZ() + Math.sin(ang) * dist);
         if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            continue;
         }

         int y0 = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
         for (int y = y0; y >= Math.max(w.getMinHeight() + 1, y0 - 4); y--) {
            Block b = w.getBlockAt(x, y, z);
            if (ehRochaExterna(b.getType()) && this.extracaoSegura(r, b, perto)
               && !this.inalcancavel(b.getLocation())
               && !this.alvosReservados.contains(b.getLocation())) {
               double d = perto == null ? 0.0 : b.getLocation().distanceSquared(perto);
               if (d < md) {
                  md = d;
                  melhor = b;
               }
               break;
            }
         }
      }

      return melhor;
   }

   private LivingEntity presa(Dados.Reino r, Location c, Location perto) {
      HashMap<EntityType, List<LivingEntity>> por = new HashMap<>();
      boolean fora = apenasFora(r, "cacador");
      double raioBusca = this.raio(r) + (fora ? this.margemExterna() : 0);

      for (Entity e : c.getWorld().getNearbyEntities(c, raioBusca, 48.0, raioBusca)) {
         Tameable t;
         if (e instanceof Animals an
            && (e instanceof Cow || e instanceof Pig || e instanceof Sheep || e instanceof Chicken || e instanceof Rabbit)
            && this.alvoValidoParaAtividade(r, "cacador", e.getLocation())
            && an.isAdult()
            && an.customName() == null
            && !an.isLeashed()
            && (this.p.fazendas == null || !this.p.fazendas.ehAnimalDeCurral(e))
            && (!(an instanceof Tameable) || !(t = (Tameable)an).isTamed())) {
            por.computeIfAbsent(e.getType(), k -> new ArrayList<>()).add(an);
         }
      }

      Location ref = perto != null && perto.getWorld().equals(c.getWorld()) ? perto : c;
      LivingEntity melhor = null;
      double melhorDist2 = Double.MAX_VALUE;

      for (List<LivingEntity> l : por.values()) {
         if (l.size() >= MIN_ANIMAIS_CACA) {
            for (LivingEntity cand : l) {
               double d2 = cand.getLocation().distanceSquared(ref);
               if (d2 < melhorDist2) {
                  melhorDist2 = d2;
                  melhor = cand;
               }
            }
         }
      }

      return melhor;
   }

   private Location forja(Dados.Reino r) {
      Location existente = this.forjas.get(r.id);
      if (existente != null
         && existente.getWorld().isChunkLoaded(existente.getBlockX() >> 4, existente.getBlockZ() >> 4)
         && this.alvoValidoParaAtividade(r, "forja", existente)
         && ehBlocoForja(existente.getBlock().getType())) {
         return existente;
      }

      this.forjas.remove(r.id);
      long agora = System.currentTimeMillis();
      if (devePularBuscaForja(false, this.forjaBuscadaEm.getOrDefault(r.id, 0L), agora)) {
         return null;
      }

      Trabalho.VarreduraForja scan = this.varredurasForja.get(r.id);
      if (scan == null) {
         Location c = this.centro(r);
         if (c == null || c.getWorld() == null) {
            return null;
         }
         boolean fora = apenasFora(r, "forja");
         int alcance = fora ? this.raio(r) + this.margemExterna() : this.raio(r);
         scan = new Trabalho.VarreduraForja(c.clone(), alcance, fora);
         this.varredurasForja.put(r.id, scan);
      }

      if (agora - this.forjaAvancadaEm.getOrDefault(r.id, 0L) < 900L) {
         return null;
      }

      this.forjaAvancadaEm.put(r.id, agora);
      World w = scan.centro.getWorld();
      int cx = scan.centro.getBlockX();
      int cy = scan.centro.getBlockY();
      int cz = scan.centro.getBlockZ();
      int yMin = Math.max(w.getMinHeight(), cy - 8);
      int yMax = Math.min(w.getMaxHeight() - 1, cy + 16);
      int raioReino = this.raio(r);
      int processadas = 0;

      while (scan.dx <= scan.alcance && processadas < COLUNAS_FORJA_POR_TIQUE) {
         double dist = Math.hypot(scan.dx, scan.dz);
         boolean naFaixa = scan.fora ? (dist > raioReino && dist <= scan.alcance) : (dist <= scan.alcance);
         int bx = cx + scan.dx;
         int bz = cz + scan.dz;
         if (naFaixa && w.isChunkLoaded(bx >> 4, bz >> 4)) {
            processadas++;
            for (int y = yMin; y <= yMax; y++) {
               Material m = w.getBlockAt(bx, y, bz).getType();
               if (ehBlocoForja(m)) {
                  Location cand = new Location(w, bx + 0.5, y, bz + 0.5);
                  if (this.alvoValidoParaAtividade(r, "forja", cand)) {
                     this.forjas.put(r.id, cand);
                     this.forjaBuscadaEm.remove(r.id);
                     this.varredurasForja.remove(r.id);
                     return cand;
                  }
               }
            }
         }

         scan.dz++;
         if (scan.dz > scan.alcance) {
            scan.dz = -scan.alcance;
            scan.dx++;
         }
      }

      if (scan.dx > scan.alcance) {
         this.varredurasForja.remove(r.id);
         this.forjaBuscadaEm.put(r.id, agora);
      }

      return null;
   }

   private Block algaCultivada(Dados.Reino r, Mob m, Hut posto) {
      if (r.cultivoMarinho != null) {
         String[] xyz = r.cultivoMarinho.split(",");

         try {
            int x = Integer.parseInt(xyz[0]);
            int y = Integer.parseInt(xyz[1]);
            int z = Integer.parseInt(xyz[2]);

            for (int dx = -4; dx <= 4; dx++) {
               for (int dz = -4; dz <= 4; dz++) {
                  if (m.getWorld().isChunkLoaded(x + dx >> 4, z + dz >> 4)) {
                     for (int dy = 6; dy >= -6; dy--) {
                        if (y + dy > m.getWorld().getMinHeight() && y + dy < m.getWorld().getMaxHeight() - 2) {
                           Block b = m.getWorld().getBlockAt(x + dx, y + dy, z + dz);
                           if (noPosto(posto, b.getLocation()) && b.getType() == Material.KELP
                              && b.getRelative(BlockFace.DOWN).getType() == Material.KELP_PLANT
                              && this.alvoValidoParaAtividade(r, "colheita", b.getLocation())
                              && !this.inalcancavel(b.getLocation())
                              && !this.alvosReservados.contains(b.getLocation())) {
                              return b;
                           }
                        }
                     }
                  }
               }
            }
         } catch (RuntimeException var11) {
         }
      }

      return posto == null && apenasFora(r, "colheita") ? this.algaExterna(r, m) : null;
   }

   private Block algaExterna(Dados.Reino r, Mob m) {
      Location c = this.centro(r);
      if (c == null || c.getWorld() == null) {
         return null;
      }

      World w = c.getWorld();
      int raioReino = this.raio(r);
      int margem = this.margemExterna();

      for (int tent = 0; tent < 28; tent++) {
         double ang = this.rnd.nextDouble() * Math.PI * 2.0;
         double dist = raioReino + 1.5 + this.rnd.nextDouble() * Math.max(4.0, margem - 2.0);
         int x = (int)Math.floor(c.getX() + Math.cos(ang) * dist);
         int z = (int)Math.floor(c.getZ() + Math.sin(ang) * dist);
         if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            continue;
         }

         int yTopo = Math.min(w.getMaxHeight() - 2, w.getSeaLevel() + 2);
         int yFundo = Math.max(w.getMinHeight() + 2, c.getBlockY() - 16);
         for (int y = yTopo; y >= yFundo; y--) {
            Block b = w.getBlockAt(x, y, z);
            if (b.getType() == Material.KELP
               && b.getRelative(BlockFace.DOWN).getType() == Material.KELP_PLANT
               && this.alvoValidoParaAtividade(r, "colheita", b.getLocation())
               && !this.inalcancavel(b.getLocation())
               && !this.alvosReservados.contains(b.getLocation())) {
               return b;
            }
         }
      }

      return null;
   }

   private boolean tritao(Dados.Reino r) {
      return this.p.vida.racaDo(r) == Raca.TRITAO;
   }

   private boolean postoSubmersoValido(Dados.Reino r, Location posto, Location blocoAlvo, double alcance, double alturaOlhos) {
      Location centroAlvo = blocoAlvo.clone().add(0.5, 0.0, 0.5);
      if (posto.distanceSquared(centroAlvo) > alcance * alcance || Evolucao.dentroDeCasaPrivada(r, posto.getBlockX(), posto.getBlockZ())) {
         return false;
      }

      Location centro = this.centro(r);
      double maxDist = this.raio(r) + this.margemExterna() + 2.0;
      return (this.noTerritorio(r, posto) || centro != null && Math.hypot(posto.getX() - centro.getX(), posto.getZ() - centro.getZ()) <= maxDist
         && !this.emAreaBloqueadaExterna(r, posto))
         && acessoAoAlvo(posto.clone().add(0.0, alturaOlhos, 0.0), blocoAlvo);
   }

   static boolean acessoAoAlvo(Location olhos, Location blocoAlvo) {
      World mundo = olhos.getWorld();
      if (!mundo.equals(blocoAlvo.getWorld())) {
         return false;
      }
      for (int x = Math.min(olhos.getBlockX(), blocoAlvo.getBlockX()) >> 4; x <= Math.max(olhos.getBlockX(), blocoAlvo.getBlockX()) >> 4; x++) {
         for (int z = Math.min(olhos.getBlockZ(), blocoAlvo.getBlockZ()) >> 4; z <= Math.max(olhos.getBlockZ(), blocoAlvo.getBlockZ()) >> 4; z++) {
            if (!mundo.isChunkLoaded(x, z)) {
               return false;
            }
         }
      }

      Location centro = blocoAlvo.clone().add(0.5, 0.5, 0.5);
      Vector direcao = centro.toVector().subtract(olhos.toVector());
      double distancia = direcao.length();
      if (distancia < 0.001) {
         return true;
      }

      RayTraceResult colisao = mundo.rayTraceBlocks(olhos, direcao, distancia, FluidCollisionMode.NEVER, true);
      return colisao == null || blocoAlvo.getBlock().equals(colisao.getHitBlock());
   }

   private Trabalho.Tarefa novaTarefa(Dados.Reino r, Mob m) {
      if (this.p.vida.ehEspiao(m) && Racas.noite(m.getWorld())) {
         double ang = this.rnd.nextDouble() * Math.PI * 2.0;
         Location c = this.centro(r);
         Location l = c.clone().add(Math.cos(ang) * this.raio(r) * 0.95, 0.0, Math.sin(ang) * this.raio(r) * 0.95);
         l.setY(c.getWorld().getHighestBlockYAt(l) + 1);
         return new Trabalho.Tarefa(Trabalho.Tipo.ESPIAR, l);
      }

      Hut posto = this.postoAgricola(r, m);
      if (posto != null) {
         Block terra = this.colheitaMadura(r, m.getLocation(), false, posto);
         Block mar = this.tritao(r) ? this.algaCultivada(r, m, posto) : null;
         if (terra != null && (mar == null || terra.getLocation().distanceSquared(m.getLocation())
            <= mar.getLocation().distanceSquared(m.getLocation()))) {
            var tarefa = new Tarefa(Tipo.COLHEITA, terra.getLocation());
            tarefa.postoAgricola = posto.id();
            return tarefa;
         }
         if (mar == null) return null;
         var tarefa = new Tarefa(Tipo.ALGA, mar.getLocation());
         tarefa.postoAgricola = posto.id();
         return tarefa;
      }

      String nome = m.customName() == null ? "" : PlainTextComponentSerializer.plainText().serialize(m.customName());
      // O posto substitui o ofício durante o vínculo, preservando a profissão original.
      boolean lenhador = !this.tritao(r) && this.p.huts != null
         && this.p.huts.posto(r, m, br.reinos.colonia.Hut.Tipo.LENHADOR) != null;
      String prof = lenhador ? "LENHADOR" : resolverProfissao(this.p.vida.profissao(m), nome);
      if (prof == null) {
         return null;
      }

      if (this.tritao(r)) {
         Block b;
         if ("FAZENDEIRO".equals(prof) || "COLETOR".equals(prof)) {
            Block terra = this.colheitaMadura(r, m.getLocation(), false);
            Block mar = this.algaCultivada(r, m, null);
            if (terra != null && (mar == null || terra.getLocation().distanceSquared(m.getLocation()) <= mar.getLocation().distanceSquared(m.getLocation()))) {
               return new Trabalho.Tarefa(Trabalho.Tipo.COLHEITA, terra.getLocation());
            }
            return mar == null ? null : new Trabalho.Tarefa(Trabalho.Tipo.ALGA, mar.getLocation());
         } else if ("MINERADOR".equals(prof) && (b = this.blocoPedreira(r, m.getLocation())) != null) {
            return new Trabalho.Tarefa(Trabalho.Tipo.PEDREIRA, b.getLocation());
         } else {
            Location f;
            return "FERREIRO".equals(prof) && (f = this.forja(r)) != null && !this.inalcancavel(f.getBlock().getLocation())
               ? new Trabalho.Tarefa(Trabalho.Tipo.FORJA, f)
               : null;
         }
      } else {
         Block b;
         if ("LENHADOR".equals(prof) && (b = this.arvoreNatural(r, m.getLocation(), this.p.huts == null ? null : this.p.huts.areaLenhador(r,m))) != null && !this.inalcancavel(b.getLocation())) {
            return this.p.huts == null || this.p.huts.permiteTrabalho(r,m,b) ? new Trabalho.Tarefa(Trabalho.Tipo.ARVORE, b.getLocation()) : null;
         } else if ("FAZENDEIRO".equals(prof) && (b = this.colheitaMadura(r, m.getLocation(), false)) != null) {
            return new Trabalho.Tarefa(Trabalho.Tipo.COLHEITA, b.getLocation());
         } else if ("COLETOR".equals(prof)
            && ((b = this.colheitaMadura(r, m.getLocation(), true)) != null || (b = this.colheitaMadura(r, m.getLocation(), false)) != null)) {
            return new Trabalho.Tarefa(
               b.getType() != Material.SWEET_BERRY_BUSH && b.getType() != Material.MELON && b.getType() != Material.PUMPKIN
                  ? Trabalho.Tipo.COLHEITA
                  : Trabalho.Tipo.FRUTO,
               b.getLocation()
            );
         } else if ("MINERADOR".equals(prof) && (b = this.blocoPedreira(r, m.getLocation())) != null) {
            return new Trabalho.Tarefa(Trabalho.Tipo.PEDREIRA, b.getLocation());
         } else {
            LivingEntity pr;
            if ("CACADOR".equals(prof) && (pr = this.presa(r, this.centro(r), m.getLocation())) != null
               && !this.presasReservadas.contains(pr.getUniqueId())) {
               Trabalho.Tarefa t = new Trabalho.Tarefa(Trabalho.Tipo.CACA, pr.getLocation());
               t.presa = pr;
               return t;
            } else {
               Location f;
               return "FERREIRO".equals(prof) && (f = this.forja(r)) != null ? new Trabalho.Tarefa(Trabalho.Tipo.FORJA, f) : null;
            }
         }
      }
   }

   private Hut postoAgricola(Dados.Reino r, Mob m) {
      return this.p.huts == null ? null : this.p.huts.posto(r, m, Hut.Tipo.AGRICULTOR);
   }

   private record Trabalhador(Dados.Reino reino, Mob mob) {}

   public void tique() {
      long agora = System.currentTimeMillis();
      Set<UUID> vistos = new HashSet<>();
      List<Trabalhador> disponiveis = new ArrayList<>();
      this.orcamentoEntregas = 8;
      this.passosVarredura = 4096;
      int buscas = 32;

      for (Dados.Reino reino : this.p.armazem.reinos.values()) {
         Location centro = this.centro(reino);
         if (centro == null || !centro.getWorld().isChunkLoaded(centro.getBlockX() >> 4, centro.getBlockZ() >> 4)) {
            continue;
         }
         for (Entity e : this.p.vida.entidades(reino, "cidadao")) {
            if (!(e instanceof Mob mob) || !mob.isValid() || mob.isDead()
               || this.p.construtor.ocupadoEmObra(e.getUniqueId())) {
               continue;
            }
            UUID id = e.getUniqueId();
            vistos.add(id);
            if (mob instanceof Villager aldeao && aldeao.isSleeping() || !this.p.rotina.podeTrabalhar(mob)) {
               this.liberar(id, Motivo.EXPEDIENTE);
               continue;
            }
            disponiveis.add(new Trabalhador(reino, mob));
         }
      }

      int total = disponiveis.size();
      for (int i = 0; i < total; i++) {
         Trabalhador trabalhador = disponiveis.get((this.cursor + i) % total);
         Mob mob = trabalhador.mob;
         Dados.Reino reino = trabalhador.reino;
         UUID id = mob.getUniqueId();
         Carga carga = this.cargaAtual(mob);
         if (carga != null) {
            this.entregarCarga(reino, mob, carga);
            continue;
         }
         Tarefa tarefa = this.tarefas.get(id);
         if (tarefa != null && tarefa.inicio < 0L && agora - tarefa.criada > tarefa.timeoutMs) {
            this.abandonar(mob, tarefa, Motivo.PRAZO);
            tarefa = null;
         }
         if (tarefa == null) {
            if (buscas <= 0 || agora < this.proximaBusca.getOrDefault(id, 0L)) {
               continue;
            }
            buscas--;
            this.proximaBusca.put(id, agora + 2000L);
            tarefa = this.novaTarefa(reino, mob);
            if (tarefa == null || !this.reservar(tarefa)) {
               continue;
            }
            tarefa.externa = !this.dentroDoReino(reino, tarefa.alvo);
            tarefa.timeoutMs = timeoutTarefaMs(mob.getLocation().distance(tarefa.alvo), tarefa.externa);
            tarefa.ultimaPos = mob.getLocation().clone();
            this.tarefas.put(id, tarefa);
            this.ferramenta(mob, tarefa.tipo);
         }
         this.executar(reino, mob, tarefa);
      }

      this.cursor = total == 0 ? 0 : (this.cursor + 32) % total;
      for (UUID id : List.copyOf(this.tarefas.keySet())) {
         if (!vistos.contains(id)) {
            this.liberar(id, Motivo.INDISPONIVEL);
         }
      }
      this.proximaBusca.keySet().retainAll(vistos);
      this.retomarEntrega.keySet().retainAll(vistos);
      this.rotasEntrega.keySet().retainAll(vistos);
      this.inalcancaveis.entrySet().removeIf(en -> en.getValue() <= agora);
   }

   private void abandonar(Mob morador, Tarefa tarefa, Motivo motivo) {
      if (motivo == Motivo.SEM_ROTA && tarefa.presa == null) {
         this.inalcancaveis.put(tarefa.alvo, System.currentTimeMillis() + 8000L);
      }
      morador.getPathfinder().stopPathfinding();
      this.p.rotina.pararNaAgua(morador);
      morador.getEquipment().setItemInMainHand(null);
      this.liberar(morador.getUniqueId(), motivo);
   }

   public void tiqueRotasTerrestres() {
      int processadas = this.rotasTerrestres.processar(ROTAS_TERRESTRES_POR_TIQUE);
      this.picoRotasTerrestres = Math.max(this.picoRotasTerrestres, processadas);
   }

   public int picoRotasTerrestres() {
      return this.picoRotasTerrestres;
   }

   private boolean podeProcessarRota(Dados.Reino reino, Mob morador, Location destino) {
      World mundo = morador.getWorld();
      return morador.isValid() && !morador.isDead() && mundo.equals(destino.getWorld())
         && mundo.isChunkLoaded(destino.getBlockX() >> 4, destino.getBlockZ() >> 4)
         && this.p.armazem.reinos.get(reino.id) == reino && reino.id.equals(this.p.vida.reinoDe(morador))
         && !this.p.construtor.ocupadoEmObra(morador.getUniqueId()) && this.p.rotina.podeTrabalhar(morador)
         && (!(morador instanceof Villager aldeao) || !aldeao.isSleeping());
   }

   private void replanejar(Dados.Reino reino, Mob morador, Tarefa tarefa, Location alvo, double alcance, long agora) {
      if (agora < tarefa.reavaliarRota || morador.getPathfinder().hasPath() && agora - tarefa.ultimoMovimento < 3000L
         && (tarefa.ultimoAlvo == null || tarefa.ultimoAlvo.distanceSquared(alvo) <= 4.0)) {
         return;
      }
      UUID id = morador.getUniqueId();
      this.rotasTerrestres.solicitar(id, () -> {
         if (this.tarefas.get(id) != tarefa || tarefa.inicio >= 0L || !this.podeProcessarRota(reino, morador, alvo)
            || tarefa.presa != null && (!tarefa.presa.isValid()
               || !tarefa.presa.getWorld().equals(alvo.getWorld()) || tarefa.presa.getLocation().distanceSquared(alvo) > 4.0)) {
            return;
         }
         tarefa.reavaliarRota = System.currentTimeMillis() + 2500L;
         tarefa.ultimoAlvo = alvo.clone();
         int tentativas = this.seguirRota(reino, morador, alvo.getBlock(), alcance, tarefa.proximoPosto,
            tarefa.presa == null ? 0.6 : 0.8);
         tarefa.proximoPosto += tentativas;
      });
   }

   private int seguirRota(Dados.Reino reino, Mob morador, Block alvo, double alcance, int inicial, double velocidade) {
      List<Location> postos = this.postosTerrestres(reino, morador, alvo, alcance);
      Location origem = morador.getLocation();
      Location destino = alvo.getLocation().add(0.5, 0, 0.5);
      double restante = origem.distance(destino);
      // O Minecraft não calcula rota de aldeão além de 48 blocos. Alvo distante é alcançado em trechos.
      boolean longe = restante > TRECHO_MINIMO;
      int tentativas = Math.min(longe ? 1 : 3, postos.size());
      for (int i = 0; i < tentativas; i++) {
         Location posto = postos.get(Math.floorMod(inicial + i, postos.size()));
         var rota = morador.getPathfinder().findPath(posto);
         if (rota == null) {
            continue;
         }
         Location fim = rota.getFinalPoint();
         boolean trecho = longe && fim != null && fim.distance(destino) < restante - AVANCO_MINIMO_TRECHO;
         if ((rota.canReachFinalPoint() || trecho) && morador.getPathfinder().moveTo(rota, velocidade)) {
            return i + 1;
         }
      }
      return tentativas;
   }

   private void ferramenta(Mob m, Trabalho.Tipo t) {
      Material it = switch (t) {
         case ARVORE -> Material.IRON_AXE;
         case COLHEITA, ALGA -> Material.IRON_HOE;
         case FRUTO -> Material.SWEET_BERRIES;
         case PEDREIRA -> Material.IRON_PICKAXE;
         case CACA -> Material.BOW;
         case FORJA -> Material.IRON_INGOT;
         default -> Material.IRON_SWORD;
      };
      m.getEquipment().setItemInMainHand(new ItemStack(it));
   }

   private static String somDoOficio(Trabalho.Tipo t) {
      return switch (t) {
         case ARVORE -> "lenhador";
         case PEDREIRA -> "minerador";
         case FRUTO, ALGA -> "coletor";
         default -> "fazendeiro";
      };
   }

   private double distancia(Mob m, Trabalho.Tarefa t, Location alvo) {
      Location olho = m.getEyeLocation();
      if (t.tipo == Trabalho.Tipo.COLHEITA || t.tipo == Trabalho.Tipo.FRUTO) {
         return olho.distance(alvo.clone().add(0.5, 0.5, 0.5));
      } else if (t.tipo != Trabalho.Tipo.ARVORE) {
         return m.getLocation().distance(alvo.clone().add(0.5, 0.0, 0.5));
      } else {
         double min = Double.MAX_VALUE;

         Block b;
         for (int y = 0; y < 10 && Tag.LOGS.isTagged((b = t.alvo.getBlock().getRelative(0, y, 0)).getType()); y++) {
            min = Math.min(min, olho.distance(b.getLocation().add(0.5, 0.5, 0.5)));
         }

         return min == Double.MAX_VALUE ? olho.distance(alvo.clone().add(0.5, 0.5, 0.5)) : min;
      }
   }

   private boolean inalcancavel(Location l) {
      Long ate = this.inalcancaveis.get(l);
      if (ate == null) {
         return false;
      } else if (ate < System.currentTimeMillis()) {
         this.inalcancaveis.remove(l);
         return false;
      } else {
         return true;
      }
   }

   private void executar(Dados.Reino r, Mob m, Trabalho.Tarefa t) {
      Location alvo = t.presa != null ? t.presa.getLocation() : t.alvo;
      if (t.tipo == Tipo.PEDREIRA && (!m.getWorld().equals(alvo.getWorld())
         || !m.getWorld().isChunkLoaded(alvo.getBlockX() >> 4, alvo.getBlockZ() >> 4))) {
         this.abandonar(m, t, Motivo.INDISPONIVEL);
         return;
      }
      boolean tritao = this.tritao(r);
      boolean colheitaTritao = tritao && (t.tipo == Trabalho.Tipo.COLHEITA || t.tipo == Trabalho.Tipo.ALGA);
      boolean postoTritao = colheitaTritao || tritao && (t.tipo == Trabalho.Tipo.PEDREIRA || t.tipo == Trabalho.Tipo.FORJA);
      Location blocoAlvo = postoTritao
         ? new Location(alvo.getWorld(), alvo.getBlockX(), alvo.getBlockY(), alvo.getBlockZ())
         : alvo;
      double d = this.distancia(m, t, blocoAlvo);
      double alcance = t.tipo == Trabalho.Tipo.PEDREIRA
         ? (tritao ? 3.0 : 9.0)
         : (
            t.tipo == Trabalho.Tipo.ESPIAR
               ? 2.5
               : (t.tipo == Trabalho.Tipo.ARVORE ? 4.5 : (t.tipo != Trabalho.Tipo.COLHEITA && t.tipo != Trabalho.Tipo.FRUTO ? 2.8 : 4.0))
         );
      if (!blocoAlvo.getWorld().isChunkLoaded(blocoAlvo.getBlockX() >> 4, blocoAlvo.getBlockZ() >> 4)) {
         this.abandonar(m, t, Motivo.INDISPONIVEL);
         return;
      }
      if (!this.alvoDisponivel(r, m, t, blocoAlvo.getBlock())) {
         this.abandonar(m, t, Motivo.ALVO_INVALIDO);
         return;
      }
      boolean habitatCerto = !postoTritao || (t.tipo == Trabalho.Tipo.COLHEITA
         ? !HabitatCidadao.agua(m.getLocation().getBlock()) : m.isInWater());
      if (t.tipo != Trabalho.Tipo.CACA || t.presa != null && t.presa.isValid()) {
         if (d > alcance || !habitatCerto || t.tipo != Tipo.ESPIAR && !acessoAoAlvo(m.getEyeLocation(), blocoAlvo)) {
            t.inicio = -1L;
            boolean rotaAquatica = false;
            if (tritao) {
               double alturaOlhos = m.getEyeHeight();
               int margem = t.externa ? this.margemExterna() + 2 : 0;
               rotaAquatica = this.p.rotina.moverTritao(r, m, blocoAlvo, margem, posto ->
                  (t.tipo == Trabalho.Tipo.COLHEITA ? !HabitatCidadao.agua(posto.getBlock()) : HabitatCidadao.submerso(posto))
                     && this.postoSubmersoValido(r, posto, blocoAlvo, alcance, alturaOlhos)
               );
            } else {
               this.replanejar(r, m, t, blocoAlvo, alcance, System.currentTimeMillis());
            }

            long agoraExec = System.currentTimeMillis();
            if (t.ultimaPos == null || !t.ultimaPos.getWorld().equals(m.getWorld()) || m.getLocation().distanceSquared(t.ultimaPos) >= 0.36) {
               t.ultimaPos = m.getLocation().clone();
               t.ultimoMovimento = agoraExec;
            }

            BloqueioRota bloqueio = bloqueioRota(agoraExec, rotaAquatica ? agoraExec : t.ultimoAvanco, t.ultimoMovimento, t.externa);
            if (d < t.melhorDist - 0.5) {
               t.melhorDist = d;
               t.ultimoAvanco = agoraExec;
            } else if (bloqueio != null) {
               if (!tritao && !t.tentouRecuperar) {
                  t.tentouRecuperar = true;
                  m.getPathfinder().stopPathfinding();
                  t.reavaliarRota = 0;
                  t.ultimoAvanco = agoraExec;
                  t.ultimoMovimento = agoraExec - 5000L;
               } else {
                  this.bloqueiosRota.merge(bloqueio, 1L, Long::sum);
                  this.abandonar(m, t, Motivo.SEM_ROTA);
               }
            }
         } else if (t.tipo != Trabalho.Tipo.ESPIAR) {
            m.getPathfinder().stopPathfinding();
            if (tritao) {
               this.p.rotina.pararNaAgua(m);
            }

            m.lookAt(alvo.clone().add(0.5, 0.5, 0.5));
            if (t.inicio < 0L) {
               t.inicio = System.currentTimeMillis();
               if (t.tipo == Tipo.ARVORE) {
                  var posto = this.p.huts == null ? null : this.p.huts.posto(r, m, br.reinos.colonia.Hut.Tipo.LENHADOR);
                  t.duracaoCorte = posto == null ? 5000L : br.reinos.colonia.ProgressoHut.Beneficios
                     .de(posto.tipo(), posto.nivel()).tempoCorteMs(5000L);
                  t.duracaoCorte *= this.planejarCorte(r, t.alvo.getBlock()).cortes();
                  if (t.duracaoCorte < 5000L) {
                     long inicioCorte = t.inicio;
                     org.bukkit.Bukkit.getScheduler().runTaskLater(this.p,
                        () -> this.conferirCorte(r, m, t, inicioCorte), (t.duracaoCorte + 49L) / 50L);
                  }
               }
            }
            long dur = switch (t.tipo) {
               case ARVORE -> t.duracaoCorte;
               default -> 2000L;
               case PEDREIRA -> 3000L;
               case CACA -> 0L;
               case FORJA -> 8000L;
            };
            m.swingMainHand();
            this.p.corpos.balancar(m);
            Block b = t.alvo.getBlock();
            if (t.tipo != Trabalho.Tipo.CACA && t.tipo != Trabalho.Tipo.FORJA) {
               float prog = Math.min(0.99F, (float)(System.currentTimeMillis() - t.inicio) / (float)dur);

               for (Player pl : m.getWorld().getPlayers()) {
                  if (pl.getLocation().distanceSquared(b.getLocation()) < 2304.0) {
                     pl.sendBlockDamage(b.getLocation(), prog, m);
                  }
               }

               if (!this.p.sons.trabalho(m.getUniqueId(), somDoOficio(t.tipo), b.getLocation(), b.getBlockSoundGroup().getHitSound())) {
                  b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getHitSound(), 0.6F, 1.0F);
               }
            }

            if (t.tipo == Trabalho.Tipo.FORJA && !this.p.sons.trabalho(m.getUniqueId(), "ferreiro", alvo, Sound.BLOCK_ANVIL_USE)) {
               b.getWorld().playSound(alvo, Sound.BLOCK_ANVIL_USE, 0.4F, 1.2F);
            }

            if (System.currentTimeMillis() - t.inicio >= dur) {
               this.concluir(r, m, t);
               this.liberar(m.getUniqueId(), Motivo.CONCLUIDA);
            }
         } else {
            this.liberar(m.getUniqueId(), Motivo.CONCLUIDA);
         }
      } else {
         this.abandonar(m, t, Motivo.ALVO_INVALIDO);
      }
   }

   private void conferirCorte(Dados.Reino reino, Mob morador, Tarefa tarefa, long inicio) {
      Location centro = this.centro(reino);
      if (this.tarefas.get(morador.getUniqueId()) != tarefa || tarefa.inicio != inicio || centro == null
         || !centro.getWorld().isChunkLoaded(centro.getBlockX() >> 4, centro.getBlockZ() >> 4)
         || !this.podeProcessarRota(reino, morador, tarefa.alvo)) {
         return;
      }
      if (System.currentTimeMillis() - inicio < tarefa.duracaoCorte) {
         org.bukkit.Bukkit.getScheduler().runTaskLater(this.p, () -> this.conferirCorte(reino, morador, tarefa, inicio), 1L);
         return;
      }
      this.executar(reino, morador, tarefa);
   }

   private boolean alvoDisponivel(Dados.Reino reino, Mob morador, Tarefa t, Block alvo) {
      if (t.tipo == Tipo.ESPIAR) {
         return true;
      }
      Hut posto = this.postoAgricola(reino, morador);
      if ((posto != null || t.postoAgricola != null)
         && (posto == null || !posto.id().equals(t.postoAgricola) || !noPosto(posto, alvo.getLocation()))) return false;
      if (!this.alvoValidoParaAtividade(reino, atividadeDe(t.tipo), alvo.getLocation())
         || Evolucao.dentroDeCasaPrivada(reino, alvo.getX(), alvo.getZ())) {
         return false;
      }
      return switch (t.tipo) {
         case ARVORE -> Tag.LOGS.isTagged(alvo.getType()) && !this.arvoreProtegida(alvo)
            && (this.p.huts == null || this.p.huts.permiteTrabalho(reino, morador, alvo) && !this.p.huts.areaDeOutraHut(reino, alvo));
         case COLHEITA -> this.madura(alvo, false) && (!this.tritao(reino) || this.canteiroTritao(reino, alvo));
         case FRUTO -> this.madura(alvo, true);
         case ALGA -> alvo.getType() == Material.KELP && alvo.getRelative(BlockFace.DOWN).getType() == Material.KELP_PLANT;
         case PEDREIRA -> this.extracaoSegura(reino, alvo, morador.getLocation());
         case CACA -> t.presa != null && t.presa.isValid();
         case FORJA -> ehBlocoForja(alvo.getType());
         case ESPIAR -> true;
      };
   }

   private record Carga(NamespacedKey unidades, NamespacedKey sequencia, String categoria) {}

   private record RotaEntrega(Block destino, long reavaliarEm, Location posicao, int proximoPosto, Location chegada) {}

   private static Location chegadaDaRota(Mob mob) {
      var rota = mob.getPathfinder().getCurrentPath();
      return rota == null ? null : rota.getFinalPoint();
   }

   boolean temCargaColheita(Mob mob) {
      return mob.getPersistentDataContainer().getOrDefault(this.kCargaColheita, PersistentDataType.INTEGER, 0) > 0;
   }

   boolean temCargaPendente(Mob mob) {
      return this.cargaAtual(mob) != null;
   }

   private Carga cargaAtual(Mob mob) {
      PersistentDataContainer dados = mob.getPersistentDataContainer();
      if (dados.getOrDefault(this.kCargaMadeira, PersistentDataType.INTEGER, 0) > 0) {
         return new Carga(this.kCargaMadeira, this.kSeqMadeira, "madeira");
      }
      if (this.temCargaColheita(mob)) {
         return new Carga(this.kCargaColheita, this.kSeqColheita, "comida");
      }
      if (dados.getOrDefault(this.kCargaMinerio, PersistentDataType.INTEGER, 0) <= 0) {
         return null;
      }
      String categoria = dados.getOrDefault(this.kCategoriaMinerio, PersistentDataType.STRING, "");
      return switch (categoria) {
         case "ferro", "ouro", "diamante", "pedra" -> new Carga(this.kCargaMinerio, this.kSeqMinerio, categoria);
         default -> null;
      };
   }

   private void carregarColheita(Mob mob, int unidades, Tarefa tarefa) {
      if (tarefa.postoAgricola != null) mob.getPersistentDataContainer().set(this.kCargaPostoAgricola, PersistentDataType.BYTE, (byte)1);
      this.carregar(mob, unidades, new Carga(this.kCargaColheita, this.kSeqColheita, "comida"));
   }

   private void carregar(Mob mob, int unidades, Carga carga) {
      if (unidades <= 0) {
         return;
      }
      PersistentDataContainer dados = mob.getPersistentDataContainer();
      long ultima = Math.max(dados.getOrDefault(carga.sequencia(), PersistentDataType.LONG, 0L),
         this.p.armazem.ultimaCarga(mob.getUniqueId(), carga.categoria()));
      dados.set(carga.sequencia(), PersistentDataType.LONG, ultima + 1);
      dados.set(carga.unidades(), PersistentDataType.INTEGER, unidades);
      mob.getEquipment().setItemInMainHand(null);
   }

   private void rotaEntregaTerrestre(Dados.Reino reino, Mob mob, Block bau, Carga carga, long agora) {
      UUID id = mob.getUniqueId();
      RotaEntrega anterior = this.rotasEntrega.get(id);
      boolean mesmoDestino = anterior != null && anterior.destino().equals(bau);
      if (mesmoDestino && agora < anterior.reavaliarEm()) {
         return;
      }
      Location atual = mob.getLocation();
      if (mesmoDestino && anterior.chegada() != null && anterior.chegada().equals(chegadaDaRota(mob))
         && atual.distanceSquared(anterior.posicao()) >= 0.36) {
         this.rotasEntrega.put(id, new RotaEntrega(bau, agora + 3000L, atual, anterior.proximoPosto(), anterior.chegada()));
         return;
      }
      Location destino = bau.getLocation();
      this.rotasTerrestres.solicitar(id, () -> {
         if (!this.podeProcessarRota(reino, mob, destino) || !carga.equals(this.cargaAtual(mob))
            || !bau.equals(this.p.estoqueBau.destino(reino, carga.categoria(), mob.getLocation()))) {
            return;
         }
         mob.getPathfinder().stopPathfinding();
         int inicial = mesmoDestino ? anterior.proximoPosto() : 0;
         int tentativas = this.seguirRota(reino, mob, bau, 2.0, inicial, 0.65);
         this.rotasEntrega.put(id, new RotaEntrega(bau, System.currentTimeMillis() + 3000L,
            mob.getLocation(), inicial + tentativas, chegadaDaRota(mob)));
      });
   }

   private void entregarCarga(Dados.Reino reino, Mob mob, Carga carga) {
      UUID id = mob.getUniqueId();
      PersistentDataContainer dados = mob.getPersistentDataContainer();
      int unidades = dados.getOrDefault(carga.unidades(), PersistentDataType.INTEGER, 0);
      long numero = dados.getOrDefault(carga.sequencia(), PersistentDataType.LONG, 0L);
      String categoria = carga.categoria();
      boolean minerio = carga.unidades().equals(this.kCargaMinerio);

      if (numero > this.p.armazem.ultimaCarga(id, categoria)) {
         long agora = System.currentTimeMillis();
         Long inicio = this.retomarEntrega.get(id);
         Block bau = this.p.estoqueBau.destino(reino, categoria, mob.getLocation());
         boolean entregaFisica = minerio || carga.unidades().equals(this.kCargaColheita) && dados.has(this.kCargaPostoAgricola) || carga.unidades().equals(this.kCargaMadeira) && this.p.huts != null
            && this.p.huts.posto(reino, mob, br.reinos.colonia.Hut.Tipo.LENHADOR) != null;
         if (bau == null && entregaFisica) {
            this.rotasTerrestres.cancelar(id);
            this.rotasEntrega.remove(id);
            this.p.rotina.pararNaAgua(mob);
            mob.getPathfinder().stopPathfinding();
            return;
         }
         if (bau != null && (entregaFisica || inicio == null || agora - inicio < 15000L)) {
            Location destino = bau.getLocation();
            Location centro = destino.clone().add(0.5, 0, 0.5);
            if (mob.getLocation().distanceSquared(centro) > 4.0 || !acessoAoAlvo(mob.getEyeLocation(), destino)) {
               this.retomarEntrega.putIfAbsent(id, agora);
               if (this.tritao(reino)) {
                  double altura = mob.getEyeHeight();
                  int margem = this.dentroDoReino(reino, mob.getLocation()) ? 0 : this.margemExterna() + 2;
                  this.p.rotina.moverTritao(reino, mob, destino, margem, posto ->
                     this.dentroDoReino(reino, posto) && posto.distanceSquared(centro) <= 4.0
                        && acessoAoAlvo(posto.clone().add(0, altura, 0), destino));
               } else {
                  this.rotaEntregaTerrestre(reino, mob, bau, carga, agora);
               }
               return;
            }
         }

         if (entregaFisica && !this.p.estoqueBau.temEspaco(reino, categoria, bau)) {
            this.rotasTerrestres.cancelar(id);
            this.rotasEntrega.remove(id);
            this.p.rotina.pararNaAgua(mob);
            mob.getPathfinder().stopPathfinding();
            return;
         }
      }
      if (this.orcamentoEntregas <= 0) {
         return;
      }
      this.orcamentoEntregas--;
      this.rotasTerrestres.cancelar(id);
      this.p.rotina.pararNaAgua(mob);
      mob.getPathfinder().stopPathfinding();
      try {
         int vila = this.p.armazem.receberCarga(reino, id, categoria, numero, unidades);
         if (vila > 0) {
            this.feito.computeIfAbsent(reino.id, ignorado -> new LinkedHashMap<>()).merge(categoria, vila, Integer::sum);
            String tipo = dados.get(this.kTipoMadeira, PersistentDataType.STRING);
            if (carga.unidades().equals(this.kCargaMadeira) && tipo != null) {
               EstoqueBau.creditarTipo(reino, Material.matchMaterial(tipo), vila);
            }
         }
         dados.remove(carga.unidades());
         if (carga.unidades().equals(this.kCargaMadeira)) dados.remove(this.kTipoMadeira);
         if (carga.unidades().equals(this.kCargaColheita)) dados.remove(this.kCargaPostoAgricola);
         if (minerio) dados.remove(this.kCategoriaMinerio);
         this.retomarEntrega.remove(id);
         this.rotasEntrega.remove(id);
      } catch (IOException erro) {
         this.contar(Motivo.ENTREGA_PENDENTE);
         this.p.getLogger().warning("Entrega de " + id + " em " + reino.id + " será retomada: " + erro.getMessage());
      }
   }

   private void ganhar(Dados.Reino r, String cat, int q) {
      this.entregarComCota(r, cat, q);
   }

   public void entregarComCota(Dados.Reino r, String cat, int q) {
      this.entregarComCota(r, cat, q, null);
   }

   private void entregarComCota(Dados.Reino r, String cat, int q, Material tipo) {
      if (q > 0) {
         if (r.npc) {
            r.estoque.merge(cat, q, Integer::sum);
            this.feito.computeIfAbsent(r.id, k -> new LinkedHashMap<>()).merge(cat, q, Integer::sum);
         } else {
            EconomiaVila.Divisao div = EconomiaVila.dividir(q, r.cotaVila);
            Map<String, Double> restos = this.restosCota.computeIfAbsent(r.id, k -> new HashMap<>());
            double acum = restos.getOrDefault(cat, 0.0) + div.paraVila();
            int paraVila = Math.min(q, (int)Math.floor(acum + 1.0E-9));
            restos.put(cat, Math.max(0.0, acum - paraVila));
            int paraCid = q - paraVila;
            if (paraVila > 0) {
               if (this.p.estoqueBau != null) {
                  this.p.estoqueBau.depositar(r, cat, paraVila, tipo);
               } else {
                  r.estoque.merge(cat, paraVila, Integer::sum);
               }

               this.feito.computeIfAbsent(r.id, k -> new LinkedHashMap<>()).merge(cat, paraVila, Integer::sum);
            }

            if (paraCid > 0) {
               r.reservaCidadaos.merge(cat, paraCid, Integer::sum);
            }
         }
      }
   }

   private void quebrar(Block b) {
      b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 25, 0.3, 0.3, 0.3, b.getBlockData());
      b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getBreakSound(), 1.0F, 1.0F);

      for (Player pl : b.getWorld().getPlayers()) {
         if (pl.getLocation().distanceSquared(b.getLocation()) < 2304.0) {
            pl.sendBlockDamage(b.getLocation(), 0.0F);
         }
      }
   }

   /** A base precisa estar na área do posto. O resto da mesma árvore sai junto, para não ficar tronco no ar. */
   private ArvoreInteira.Corte planejarCorte(Dados.Reino r, Block base) {
      World mundo = base.getWorld();
      boolean fora = apenasFora(r, "lenhador");
      return ArvoreInteira.planejar(new Moradias.Ponto(base.getX(), base.getY(), base.getZ()), ponto -> {
         if (ponto.y() < mundo.getMinHeight() || ponto.y() >= mundo.getMaxHeight()
            || !mundo.isChunkLoaded(ponto.x() >> 4, ponto.z() >> 4)) return ArvoreInteira.Bloco.OUTRO;
         Block x = mundo.getBlockAt(ponto.x(), ponto.y(), ponto.z());
         if (x.getBlockData() instanceof Leaves folhas) {
            return folhas.isPersistent() ? ArvoreInteira.Bloco.OUTRO : ArvoreInteira.Bloco.FOLHA;
         }
         boolean livre = Tag.LOGS.isTagged(x.getType()) && !this.arvoreProtegida(x)
            && !Evolucao.dentroDeCasaPrivada(r, x.getX(), x.getZ())
            && (this.p.huts == null || !this.p.huts.areaDeOutraHut(r, x))
            && (!fora || !this.dentroDoReino(r, x.getLocation()) && !this.emAreaBloqueadaExterna(r, x.getLocation()));
         return livre ? ArvoreInteira.Bloco.TRONCO : ArvoreInteira.Bloco.OUTRO;
      }, chao -> ehSoloArvoreValido(mundo.getBlockAt(chao.x(), chao.y(), chao.z()).getType()));
   }

   private void concluir(Dados.Reino r, Mob m, Trabalho.Tarefa t) {
      Block b = t.alvo.getBlock();
      if (t.tipo == Trabalho.Tipo.ALGA) {
         if (b.getType() == Material.KELP && b.getRelative(BlockFace.DOWN).getType() == Material.KELP_PLANT
            && !Evolucao.dentroDeCasaPrivada(r, b.getX(), b.getZ()) && this.alvoValidoParaAtividade(r, "colheita", b.getLocation())) {
            this.quebrar(b);
            b.setType(Material.WATER, false);
            b.getRelative(BlockFace.DOWN).setType(Material.KELP, false);
            this.carregarColheita(m, 1, t);
         }
      } else {
         switch (t.tipo) {
            case ARVORE:
               if (!Tag.LOGS.isTagged(b.getType()) || this.arvoreProtegida(b) || this.p.huts != null && this.p.huts.areaDeOutraHut(r,b) || this.p.huts != null && !this.p.huts.permiteTrabalho(r,m,b) || !this.alvoValidoParaAtividade(r, "lenhador", b.getLocation())) {
                  return;
               }

               Material tronco = b.getType();
               ArvoreInteira.Corte corte = this.planejarCorte(r, b);
               for (Moradias.Ponto ponto : corte.troncos()) {
                  Block x = b.getWorld().getBlockAt(ponto.x(), ponto.y(), ponto.z());
                  this.quebrar(x);
                  x.setType(Material.AIR);
               }

               int cortados = corte.troncos().size();
               if(this.p.huts!=null && this.p.huts.posto(r,m,br.reinos.colonia.Hut.Tipo.LENHADOR)!=null){
                  if (cortados > 0) m.getPersistentDataContainer().set(this.kTipoMadeira, PersistentDataType.STRING, tronco.name());
                  this.carregar(m, cortados, new Carga(this.kCargaMadeira, this.kSeqMadeira, "madeira"));
               } else this.entregarComCota(r, "madeira", cortados, tronco);
               Material muda = Material.matchMaterial(tronco.name().replace("STRIPPED_", "").replace("_LOG", "_SAPLING").replace("_WOOD", "_SAPLING"));
               if (tronco == Material.MANGROVE_LOG) {
                  muda = Material.MANGROVE_PROPAGULE;
               }

               if (tronco == Material.CRIMSON_STEM || tronco == Material.WARPED_STEM) {
                  muda = null;
               }

               if (muda != null && muda.isBlock()) {
                  for (Moradias.Ponto ponto : corte.mudas()) {
                     Block x = b.getWorld().getBlockAt(ponto.x(), ponto.y(), ponto.z());
                     if (x.isEmpty()) x.setType(muda);
                  }
               }
               break;
            case COLHEITA:
               boolean tritao = this.tritao(r);
               if (!this.madura(b, false) || tritao && (!this.canteiroTritao(r, b)
                  || !this.alvoValidoParaAtividade(r, "colheita", b.getLocation()))) {
                  return;
               }

               this.quebrar(b);
               Ageable ag = (Ageable)b.getBlockData();
               ag.setAge(0);
               b.setBlockData(ag);
               int unidades = b.getType() == Material.WHEAT ? 1 : 2;
               this.carregarColheita(m, unidades, t);
               break;
            case FRUTO:
               BlockData fila;
               if (b.getType() == Material.SWEET_BERRY_BUSH && (fila = b.getBlockData()) instanceof Ageable) {
                  Ageable agFruto = (Ageable)fila;
                  agFruto.setAge(1);
                  b.setBlockData(agFruto);
                  this.ganhar(r, "comida", 2);
                  b.getWorld().playSound(b.getLocation(), Sound.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, 1.0F, 1.0F);
               } else if (b.getType() == Material.MELON || b.getType() == Material.PUMPKIN) {
                  this.quebrar(b);
                  b.setType(Material.AIR);
                  this.ganhar(r, "comida", 3);
               }
               break;
            case PEDREIRA:
               Material mt = b.getType();
               if (mt.isAir()) {
                  return;
               }

               this.quebrar(b);
               b.setType(this.tritao(r) ? Material.WATER : Material.AIR);
               String categoria = switch (mt) {
                  case IRON_ORE, DEEPSLATE_IRON_ORE -> "ferro";
                  case GOLD_ORE, DEEPSLATE_GOLD_ORE -> "ouro";
                  case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> "diamante";
                  default -> "pedra";
               };
               if (r.npc) {
                  this.ganhar(r, categoria, 1);
               } else {
                  m.getPersistentDataContainer().set(this.kCategoriaMinerio, PersistentDataType.STRING, categoria);
                  this.carregar(m, 1, new Carga(this.kCargaMinerio, this.kSeqMinerio, categoria));
               }
               break;
            case CACA:
               LivingEntity pr = (LivingEntity)t.presa;
               if (pr == null || !pr.isValid() || !this.alvoValidoParaAtividade(r, "cacador", pr.getLocation())) {
                  return;
               }

               if (!this.p.sons.trabalho(m.getUniqueId(), "cacador", m.getLocation(), Sound.ITEM_CROSSBOW_SHOOT)) {
                  m.getWorld().playSound(m.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1.0F, 1.0F);
               }

               boolean vaca = pr instanceof Cow;
               pr.damage(1000.0, m);
               if (pr.isDead()) {
                  this.ganhar(r, "comida", 2);
                  if (vaca) {
                     this.ganhar(r, "couro", 1);
                  }
               }
               break;
            case FORJA:
               this.ganhar(r, "ferro", this.rnd.nextDouble() < 0.25 ? 1 : 0);
         }
      }
   }

   public void esquecer(UUID u) {
      this.liberar(u, Motivo.INDISPONIVEL);
   }

   // Mudança manual de posição invalida apenas o planejamento, não a carga ou o recibo no PDC.
   void replanejarAposReuniao(UUID id) {
      this.liberar(id, Motivo.RECONFIGURADA);
      this.proximaBusca.remove(id);
      this.rotasEntrega.remove(id);
      this.retomarEntrega.remove(id);
   }

   public boolean ocupado(UUID u) {
      return this.tarefas.containsKey(u);
   }

   @EventHandler
   public void morteCaca(EntityDeathEvent e) {
      this.liberar(e.getEntity().getUniqueId(), Motivo.INDISPONIVEL);
      EntityDamageEvent entityDamageEvent = e.getEntity().getLastDamageCause();
      EntityDamageByEntityEvent ed;
      if (entityDamageEvent instanceof EntityDamageByEntityEvent && this.p.vida.papel((ed = (EntityDamageByEntityEvent)entityDamageEvent).getDamager()) != null
         )
       {
         e.getDrops().clear();
         e.setDroppedExp(0);
      }
   }

   static final class VarreduraPlantacoes {
      final Location centro;
      final int rr;
      int dx;
      int dz;
      final List<Location> encontradas = new ArrayList<>();

      VarreduraPlantacoes(Location centro, int rr) {
         this.centro = centro;
         this.rr = rr;
         this.dx = -rr;
         this.dz = -rr;
      }
   }

   static final class VarreduraForja {
      final Location centro;
      final int alcance;
      final boolean fora;
      int dx;
      int dz;

      VarreduraForja(Location centro, int alcance, boolean fora) {
         this.centro = centro;
         this.alcance = alcance;
         this.fora = fora;
         this.dx = -alcance;
         this.dz = -alcance;
      }
   }

   static final class Tarefa {
      String postoAgricola;
      final Trabalho.Tipo tipo;
      final Location alvo;
      Entity presa;
      long inicio = -1L;
      final long criada = System.currentTimeMillis();
      long timeoutMs = 45000L;
      boolean externa;
      int golpes;
      double melhorDist = Double.MAX_VALUE;
      long ultimoAvanco = System.currentTimeMillis();
      Location ultimaPos;
      long ultimoMovimento = System.currentTimeMillis();
      int saltos;
      int proximoPosto;
      long duracaoCorte;
      long reavaliarRota;
      Location ultimoAlvo;
      boolean tentouRecuperar;

      Tarefa(Trabalho.Tipo t, Location l) {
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
      ESPIAR,
      ALGA;
   }
}
