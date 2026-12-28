import br.reinos.ReinosPlugin;
import br.reinos.colonia.Area;
import br.reinos.colonia.Hut;
import br.reinos.colonia.RegistroHuts;
import br.reinos.modelo.Dados;
import br.reinos.servico.EstoqueBau;
import br.reinos.servico.Utilidades;
import br.reinos.servico.Trabalho;
import br.reinos.servico.Rotina;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Mede um cenário por boot em uma composição local do #15 com o VeinMiner. */
public final class CargaCoreHomologacao extends JavaPlugin implements Listener {
   private static final int X = 512;
   private static final int Z = 512;
   private static final int Y = 136;
   private final int amostras = Integer.getInteger("reinos.teste.amostras", 240);
   private final boolean rotinaCompleta = Boolean.getBoolean("reinos.teste.rotinaCompleta");
   private final java.util.EnumSet<Rotina.Fase> fases = java.util.EnumSet.noneOf(Rotina.Fase.class);
   private final boolean beneficiosHut = Boolean.getBoolean("reinos.teste.beneficiosHut");
   private static final String REINO = "carga-core";
   private final List<Block> canteiros = new ArrayList<>();
   private final List<Double> tempos = new ArrayList<>();
   private final List<Minerador> mineradores = new ArrayList<>();
   private final List<UUID> cidadaos = new ArrayList<>();
   private final int quantidade = Integer.getInteger("reinos.teste.npcs", 10);
   private final boolean obstaculo = Boolean.getBoolean("reinos.teste.obstaculo");
   private final boolean cheio = Boolean.getBoolean("reinos.teste.estoqueCheio");
   private final boolean mineracao = Boolean.getBoolean("reinos.teste.mineracao");
   private final boolean paredeFixa = Boolean.getBoolean("reinos.teste.paredeFixa");
   private final boolean misto = Boolean.getBoolean("reinos.teste.misto");
   private final boolean pedreiraSegura = Boolean.getBoolean("reinos.teste.pedreiraSegura");
   private final int comprimento = Math.max(103, this.quantidade / 5 * 10 + 3);
   private final List<Block> parede = new ArrayList<>();
   private final List<Block> toras = new ArrayList<>();
   private final List<Block> minerios = new ArrayList<>();
   private final List<Block> mineriosProtegidos = new ArrayList<>();
   private Block protegidoDuranteTarefa;
   private Map<Trabalho.Motivo, Long> motivosInicio = Map.of();
   private ReinosPlugin plugin;
   private World mundo;
   private Dados.Reino reino;
   private Chest bau;
   private final double[] heap = new double[this.amostras];
   private boolean medindo;
   private int tentativasRota;
   private int picoTarefas;
   private int picoVeios;
   private int rodadasMineracao;
   private int saidasComAlvoMaduro;
   private Map<UUID, ?> tarefas;
   private Map<UUID, Location> alvos = Map.of();
   private long inicio;
   private Object veinMiner;
   private Method minerar;
   private Map<?, ?> filaVeios = Map.of();

   @Override public void onEnable() {
      Bukkit.getPluginManager().registerEvents(this, this);
      Bukkit.getScheduler().runTaskLater(this, this::preparar, 1L);
   }

   private void preparar() {
      try {
         this.plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
         this.mundo = Bukkit.getWorlds().getFirst();
         this.mundo.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
         this.mundo.setGameRule(GameRule.DO_MOB_SPAWNING, false);
         this.mundo.setTime(2900L);
         this.plugin.getConfig().set("cidadaos.exigir-casa", false);
         this.plugin.getConfig().set("cidadaos.rotina", this.rotinaCompleta ? "horario" : "desligada");
         this.plugin.getConfig().set("cidadaos.fisicos-maximo", this.quantidade);
         for (int x = X - 16; x <= X + 96; x += 16) {
            for (int z = Z - 16; z <= Z + this.comprimento + 16; z += 16) {
               this.mundo.getChunkAt(x >> 4, z >> 4).addPluginChunkTicket(this);
            }
         }
         this.reino = new Dados.Reino(REINO, "Teste de carga");
         this.reino.mundo = this.mundo.getName();
         this.reino.nivel = this.quantidade > 50 ? 19 : 9;
         this.reino.x = X + 13;
         this.reino.z = Z + this.comprimento / 2;
         this.reino.y = Y;
         this.reino.aldeiaReal = true;
         this.reino.dono = UUID.randomUUID();
         this.reino.membros.add(this.reino.dono);
         this.reino.cotaVila = 100;
         this.reino.ultimaProducao = this.plugin.armazem.agora();
         this.reino.ultimoImposto = this.reino.ultimaProducao;
         this.plugin.armazem.reinos.put(this.reino.id, this.reino);
         this.fazenda();
         if (this.beneficiosHut) {
            this.cercarPlataforma();
            this.prepararLenhadores();
         }
         this.prepararCache();
         if (this.pedreiraSegura) this.prepararPedreiraSegura();
         if (this.mineracao) this.configurarMineracao();

         Bukkit.getScheduler().runTaskLater(this, () -> {
            this.motivosInicio = this.plugin.trabalho.diagnostico();
            this.inicio = System.nanoTime();
            this.medindo = true;
         }, 60L);
      } catch (Exception erro) {
         this.falhar(erro);
      }
   }

   @SuppressWarnings("unchecked")
   private void prepararCache() throws ReflectiveOperationException {
      var classe = this.plugin.trabalho.getClass();
      var plantacoes = classe.getDeclaredField("plantacoes");
      plantacoes.setAccessible(true);
      ((Map<String, List<Location>>)plantacoes.get(this.plugin.trabalho)).put(REINO,
         this.canteiros.stream().map(Block::getLocation).toList());
      var varridoEm = classe.getDeclaredField("varridoEm");
      varridoEm.setAccessible(true);
      ((Map<String, Long>)varridoEm.get(this.plugin.trabalho)).put(REINO, System.currentTimeMillis());
      var campoTarefas = classe.getDeclaredField("tarefas");
      campoTarefas.setAccessible(true);
      this.tarefas = (Map<UUID, ?>)campoTarefas.get(this.plugin.trabalho);
   }

   private void cercarPlataforma() {
      // A bancada fica suspensa. As paredes evitam quedas por passeio vanilla durante o ensaio longo.
      for (int y = Y; y < Y + 3; y++) {
         for (int x = X - 1; x <= X + 53; x++) {
            this.mundo.getBlockAt(x, y, Z - 1).setType(Material.GLASS, false);
            this.mundo.getBlockAt(x, y, Z + this.comprimento + 1).setType(Material.GLASS, false);
         }
         for (int z = Z; z <= Z + this.comprimento; z++) {
            this.mundo.getBlockAt(X - 1, y, z).setType(Material.GLASS, false);
            this.mundo.getBlockAt(X + 53, y, z).setType(Material.GLASS, false);
         }
      }
   }

   private void prepararLenhadores() throws ReflectiveOperationException {
      if (!this.misto) throw new IllegalStateException("Os postos de lenhador exigem o cenário misto");
      var campo = this.plugin.huts.getClass().getDeclaredField("registro");
      campo.setAccessible(true);
      RegistroHuts registro = (RegistroHuts) campo.get(this.plugin.huts);
      for (int i = 0; i < this.quantidade; i += 6) {
         int z = Z + 8 + 5 * (i / 6);
         var area = Area.entre(X + 22, Y, z - 2, X + 27, Y + 4, z + 2);
         registro.registrar(new Hut("lenhador-" + i, REINO, this.mundo.getName(), Hut.Tipo.LENHADOR,
            X + 22, Y, z, 1 + (i / 6) % 5, area, List.of(i), List.of()));
      }
   }

   private void prepararPedreiraSegura() throws ReflectiveOperationException {
      if (!this.misto) throw new IllegalStateException("a pedreira segura requer o cenário misto");
      Block colocado = this.minerios.get(0);
      this.marcarComoColocado(colocado);
      Block lava = this.minerios.get(2);
      lava.getRelative(0, 1, 0).setType(Material.LAVA, false);
      for (var face : List.of(org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
         org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.EAST)) {
         lava.getRelative(0, 1, 0).getRelative(face).setType(Material.GLASS, false);
      }
      Block areia = this.minerios.get(4);
      areia.getRelative(0, 1, 0).setType(Material.SAND, false);
      Block noPosto = this.minerios.get(6);
      var registro = this.plugin.huts.getClass().getDeclaredField("registro");
      registro.setAccessible(true);
      int x = noPosto.getX(), y = noPosto.getY(), z = noPosto.getZ();
      ((RegistroHuts)registro.get(this.plugin.huts)).registrar(new Hut("sonda-posto", REINO, this.mundo.getName(),
         Hut.Tipo.RESIDENCIA, x, y, z, 1, Area.entre(x, y, z, x, y + 1, z), List.of(), List.of()));
      this.mineriosProtegidos.addAll(List.of(colocado, lava, areia, noPosto));

      var procurar = Trabalho.class.getDeclaredMethod("blocoPedreira", Dados.Reino.class, Location.class);
      procurar.setAccessible(true);
      int longe = 200_000;
      var descarregada = new Dados.Reino("pedreira-fora-da-simulacao", "Sonda de chunk");
      descarregada.npc = true;
      descarregada.mundo = this.mundo.getName();
      descarregada.x = descarregada.z = longe;
      descarregada.y = descarregada.pedreiraFundo = Y - 1;
      descarregada.pedreira = longe + "," + Y + "," + longe;
      if (this.mundo.isChunkLoaded(longe >> 4, longe >> 4)
         || procurar.invoke(this.plugin.trabalho, descarregada, null) != null
         || this.mundo.isChunkLoaded(longe >> 4, longe >> 4)) {
         throw new IllegalStateException("a busca da pedreira carregou um chunk");
      }
      int xVazio = X + 47, zVazio = Z + 48;
      Block estrutura = this.mundo.getBlockAt(xVazio, Y - 1, zVazio);
      estrutura.setType(Material.BRICKS, false);
      var esgotada = new Dados.Reino("pedreira-esgotada", "Sonda de esgotamento");
      esgotada.npc = true;
      esgotada.mundo = this.mundo.getName();
      esgotada.x = xVazio;
      esgotada.z = zVazio;
      esgotada.y = Y;
      esgotada.pedreiraFundo = Y - 1;
      esgotada.pedreira = xVazio + "," + Y + "," + zVazio;
      if (procurar.invoke(this.plugin.trabalho, esgotada, null) != null || estrutura.getType() != Material.BRICKS) {
         throw new IllegalStateException("a consulta da pedreira esgotada alterou uma estrutura");
      }
   }

   private void marcarComoColocado(Block bloco) {
      this.plugin.construtor.colocado(new BlockPlaceEvent(
         bloco, bloco.getState(), bloco, new ItemStack(bloco.getType()), null, true, EquipmentSlot.HAND));
   }

   private void observarSaidas() throws ReflectiveOperationException {
      Map<UUID, Location> atual = new HashMap<>();
      for (UUID id : this.cidadaos) {
         Object tarefa = this.tarefas.get(id);
         Location anterior = this.alvos.get(id);
         Location alvo = null;
         if (tarefa != null) {
            var campo = tarefa.getClass().getDeclaredField("alvo");
            campo.setAccessible(true);
            alvo = (Location)campo.get(tarefa);
            atual.put(id, alvo);
            if (this.pedreiraSegura && this.protegidoDuranteTarefa == null) {
               Block bloco = alvo.getBlock();
               if (this.minerios.contains(bloco) && !this.mineriosProtegidos.contains(bloco)) {
                  this.marcarComoColocado(bloco);
                  this.protegidoDuranteTarefa = bloco;
               }
            }
         }
         if (anterior != null && !anterior.equals(alvo) && anterior.getBlock().getBlockData() instanceof Ageable idade
            && idade.getAge() == idade.getMaximumAge()) {
            this.saidasComAlvoMaduro++;
         }
      }
      this.alvos = atual;
   }

   private void fazenda() {
      for (int x = X; x <= X + (this.misto ? 52 : 28); x++) {
         for (int z = Z; z <= Z + this.comprimento; z++) {
            this.mundo.getBlockAt(x, Y - 1, z).setType(Material.STONE, false);
            if (this.obstaculo && x == X + 12 && z > Z + 1 && z < Z + this.comprimento - 1) {
               for (int y = Y; y < Y + 3; y++) {
                  Block obstaculo = this.mundo.getBlockAt(x, y, z);
                  obstaculo.setType(Material.GLASS, false);
                  this.parede.add(obstaculo);
               }
            }
         }
      }
      Block blocoBau = this.mundo.getBlockAt(X + 1, Y, Z + 1);
      blocoBau.setType(Material.CHEST, false);
      this.bau = (Chest)blocoBau.getState();
      this.reino.bauEstoque = (X + 1) + "," + Y + "," + (Z + 1);
      if (this.cheio) {
         for (int i = 0; i < this.bau.getInventory().getSize(); i++) {
            this.bau.getInventory().setItem(i, new ItemStack(Material.COBBLESTONE, 64));
         }
      }

      if (this.misto) {
         this.reino.pedreira = (X + 36) + "," + Y + "," + (Z + 18);
         this.reino.pedreiraFundo = Y;
         for (int dx = 36; dx < 43; dx++) {
            for (int dz = 18; dz < 25; dz++) {
               Block minério = this.mundo.getBlockAt(X + dx, Y, Z + dz);
               minério.setType(Material.IRON_ORE, false);
               this.minerios.add(minério);
            }
         }
         for (int dz = 8; dz < 100; dz += 5) {
            int x = X + 24;
            this.mundo.getBlockAt(x, Y - 1, Z + dz).setType(Material.GRASS_BLOCK, false);
            for (int dy = 0; dy < 3; dy++) {
               Block tora = this.mundo.getBlockAt(x, Y + dy, Z + dz);
               tora.setType(Material.OAK_LOG, false);
               this.toras.add(tora);
            }
            for (int dx = -1; dx <= 1; dx++) {
               for (int ramo = -1; ramo <= 1; ramo++) {
                  this.mundo.getBlockAt(x + dx, Y + 3, Z + dz + ramo).setType(Material.OAK_LEAVES, false);
               }
            }
         }
      }

      for (int i = 0; i < this.quantidade; i++) {
         int x = X + 3 + i % 5 * 2;
         int z = Z + 4 + i / 5 * 10;
         String profissao = this.misto && i % 6 == 0 ? "LENHADOR"
            : this.misto && i % 6 == 1 ? "MINERADOR" : "FAZENDEIRO";
         if (profissao.equals("FAZENDEIRO")) {
            int destino = x + 10;
            this.mundo.getBlockAt(destino, Y - 1, z).setType(Material.FARMLAND, false);
            Block cultura = this.mundo.getBlockAt(destino, Y, z);
            Ageable madura = (Ageable)Material.WHEAT.createBlockData();
            madura.setAge(madura.getMaximumAge());
            cultura.setBlockData(madura, false);
            this.canteiros.add(cultura);

         }
         int indice = i;
         Location postoInicial = switch (profissao) {
            case "MINERADOR" -> new Location(this.mundo, X + 33.5, Y, Z + 18.5 + i / 6);
            case "LENHADOR" -> new Location(this.mundo, X + 27.5, Y, Z + 8.5 + 5 * (i / 6));
            default -> new Location(this.mundo, x + 0.5, Y, z + 0.5);
         };
         Villager agricultor = this.mundo.spawn(postoInicial, Villager.class, v -> {
            v.setPersistent(true);
            v.getPersistentDataContainer().set(this.plugin.vida.kReino, PersistentDataType.STRING, REINO);
            v.getPersistentDataContainer().set(this.plugin.vida.kPapel, PersistentDataType.STRING, "cidadao");
            v.getPersistentDataContainer().set(this.plugin.vida.kIndice, PersistentDataType.INTEGER, indice);
            v.getPersistentDataContainer().set(this.plugin.vida.kProfissao, PersistentDataType.STRING, profissao);
         });
         this.cidadaos.add(agricultor.getUniqueId());
      }
   }

   @EventHandler public void rota(EntityPathfindEvent evento) {
      if (this.medindo && this.cidadaos.contains(evento.getEntity().getUniqueId())) this.tentativasRota++;
   }

   @EventHandler public void tique(ServerTickEndEvent evento) {
      if (this.reino != null) {
         // Isola o trabalho físico da produção passiva acumulada por relógio.
         this.reino.ultimaProducao = this.plugin.armazem.agora();
      }
      if (!this.medindo) return;
      try {
         if (this.rotinaCompleta) {
            this.mundo.setTime(this.tempos.size() * 24000L / this.amostras);
            if (this.tempos.size() % 20 == 0) {
               for (UUID id : this.cidadaos) {
                  if (Bukkit.getEntity(id) instanceof Villager aldeao) {
                     this.fases.add(this.plugin.rotina.fase(aldeao, this.plugin.vida.racaDo(this.reino)));
                  }
               }
            }
         }
         if (this.obstaculo && !this.paredeFixa && this.tempos.size() == this.amostras / 2) {
            for (Block bloco : this.parede) {
               if ((bloco.getZ() - Z) % 18 < 2) bloco.setType(Material.AIR, false);
            }
         }
         if (this.mineracao && this.tempos.size() % 40 == 0 && this.filaVeios.isEmpty()) this.iniciarVeios();
         int ativas = (int)this.cidadaos.stream().filter(this.plugin.trabalho::ocupado).count();
         this.picoTarefas = Math.max(this.picoTarefas, ativas);
         this.picoVeios = Math.max(this.picoVeios, this.filaVeios.size());
         this.observarSaidas();
         Runtime runtime = Runtime.getRuntime();
         this.heap[this.tempos.size()] = (runtime.totalMemory() - runtime.freeMemory()) / 1048576.0;
         this.tempos.add(evento.getTickDuration());
         if (this.tempos.size() == this.amostras) this.relatar();
      } catch (Exception erro) {
         this.falhar(erro);
      }
   }

   private void relatar() {
      this.medindo = false;
      double segundos = (System.nanoTime() - this.inicio) / 1.0e9;
      this.tempos.sort(Double::compare);
      double media = this.tempos.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
      double p95 = this.tempos.get((int)Math.ceil(this.amostras * 0.95) - 1);
      double p99 = this.tempos.get((int)Math.ceil(this.amostras * 0.99) - 1);
      long colhidas = this.canteiros.stream().filter(b -> b.getBlockData() instanceof Ageable a && a.getAge() == 0).count();
      int fisico = this.bau.getInventory().all(EstoqueBau.materialDaCategoria("comida")).values().stream().mapToInt(ItemStack::getAmount).sum();
      int virtual = this.reino.estoque.getOrDefault("comida", 0);
      int moradores = (int)this.cidadaos.stream().filter(id -> Bukkit.getEntity(id) instanceof Villager).count();
      NamespacedKey carga = new NamespacedKey(this.plugin, "carga_colheita");
      int transito = this.cidadaos.stream().map(Bukkit::getEntity).filter(e -> e instanceof Villager)
         .mapToInt(e -> e.getPersistentDataContainer().getOrDefault(carga, PersistentDataType.INTEGER, 0)).sum();
      var reserva = this.plugin.armazem.depositoPendente();
      int reservado = reserva != null && reserva.reino().equals(REINO) && reserva.categoria().equals("comida") ? reserva.quantidade() : 0;
      int saldo = fisico + virtual + this.reino.reservaCidadaos.getOrDefault("comida", 0) + transito + reservado;
      NamespacedKey cargaMadeira = new NamespacedKey(this.plugin, "carga_madeira");
      int madeiraTransito = this.cidadaos.stream().map(Bukkit::getEntity).filter(e -> e instanceof Villager)
         .mapToInt(e -> e.getPersistentDataContainer().getOrDefault(cargaMadeira, PersistentDataType.INTEGER, 0)).sum();
      int madeira = this.plugin.estoqueBau.totalDisponivel(this.reino, "madeira")
         + this.reino.reservaCidadaos.getOrDefault("madeira", 0) + madeiraTransito;
      int ferroEstoque = this.plugin.estoqueBau.totalDisponivel(this.reino, "ferro")
         + this.reino.reservaCidadaos.getOrDefault("ferro", 0);
      NamespacedKey cargaMinerio = new NamespacedKey(this.plugin, "carga_minerio");
      NamespacedKey categoriaMinerio = new NamespacedKey(this.plugin, "carga_minerio_categoria");
      int ferroTransito = this.cidadaos.stream().map(Bukkit::getEntity).filter(e -> e instanceof Villager)
         .map(morador -> morador.getPersistentDataContainer())
         .filter(dados -> "ferro".equals(dados.get(categoriaMinerio, PersistentDataType.STRING)))
         .mapToInt(dados -> dados.getOrDefault(cargaMinerio, PersistentDataType.INTEGER, 0)).sum();
      int ferro = ferroEstoque + ferroTransito;
      long torasRemovidas = this.toras.stream().filter(b -> b.getType() != Material.OAK_LOG).count();
      long mineriosRemovidos = this.minerios.stream().filter(b -> b.getType() != Material.IRON_ORE).count();
      if (this.pedreiraSegura) {
         if (this.protegidoDuranteTarefa == null || this.protegidoDuranteTarefa.getType() != Material.IRON_ORE
            || this.mineriosProtegidos.stream().anyMatch(b -> b.getType() != Material.IRON_ORE)
            || mineriosRemovidos == 0 || mineriosRemovidos != ferro) {
            throw new IllegalStateException("a pedreira rompeu proteção, deixou de produzir ou divergiu do saldo de ferro"
               + ": removidos=" + mineriosRemovidos + ", ferro em estoque=" + ferroEstoque + ", ferro em trânsito="
               + ferroTransito + ", cidadãos presentes=" + moradores + ", protegidos removidos="
               + this.mineriosProtegidos.stream().filter(b -> b.getType() != Material.IRON_ORE).count()
               + ", reserva protegida=" + (this.protegidoDuranteTarefa == null ? null : this.protegidoDuranteTarefa.getType()));
         }
         getLogger().info("PEDREIRA_SEGURA_PASS quatro proteções iniciais, uma durante tarefa, esgotamento e chunk descarregado. Ferro=" + ferro);
         if (this.cheio) {
            if (colhidas == 0 || saldo != colhidas || fisico != 0) {
               throw new IllegalStateException("colheita com baú cheio: replantadas=" + colhidas
                  + ", saldo=" + saldo + ", comida no baú=" + fisico);
            }
            if (torasRemovidas == 0 || madeira != torasRemovidas) {
               throw new IllegalStateException("lenhador com baú cheio: toras=" + torasRemovidas + ", madeira=" + madeira);
            }
            getLogger().info("PROFISSOES_PASS replantadas=" + colhidas + ", comida=" + saldo
               + ", madeira=" + madeira + ", ferro=" + ferro + ", comida em trânsito=" + transito);
         }
      }
      if (this.rotinaCompleta) {
         if (this.fases.size() != Rotina.Fase.values().length || moradores != this.quantidade
            || saldo != colhidas || madeira != torasRemovidas || ferro != mineriosRemovidos) {
            throw new IllegalStateException("Rotina, moradores ou conservação divergentes: fases=" + this.fases
               + ", moradores=" + moradores + ", colheita=" + colhidas + "/" + saldo
               + ", madeira=" + torasRemovidas + "/" + madeira + ", ferro=" + mineriosRemovidos + "/" + ferro);
         }
         getLogger().info("ROTINA_COMPLETA_PASS fases=" + this.fases);
      }
      var novosMotivos = new java.util.EnumMap<Trabalho.Motivo, Long>(Trabalho.Motivo.class);
      this.plugin.trabalho.diagnostico().forEach((motivo, total) -> novosMotivos.put(motivo, total - this.motivosInicio.getOrDefault(motivo, 0L)));
      getLogger().info(String.format(Locale.ROOT,
         "CORE_CARGA npcs=%d presentes=%d obstaculo=%s cheio=%s mineracao=%s misto=%s paredeFixa=%s ticks=%d tps=%.2f mspt=%.2f p95=%.2f p99=%.2f somaMs=%.2f heapPicoMiB=%.2f"
            + " rotas=%d picoRotasTerrestres=%d picoTarefas=%d picoVeios=%d rodadasVeios=%d saidasComAlvoMaduro=%d colhidas=%d fisico=%d virtual=%d transito=%d reservado=%d saldo=%d diferenca=%d"
            + " madeira=%d madeiraTransito=%d torasRemovidas=%d ferro=%d ferroEstoque=%d ferroTransito=%d mineriosRemovidos=%d motivos=%s",
         this.quantidade, moradores, this.obstaculo, this.cheio, this.mineracao, this.misto, this.paredeFixa, this.amostras, this.amostras / segundos, media, p95, p99,
         media * this.amostras, java.util.Arrays.stream(this.heap).max().orElseThrow(), this.tentativasRota, this.plugin.trabalho.picoRotasTerrestres(), this.picoTarefas,
         this.picoVeios, this.rodadasMineracao, this.saidasComAlvoMaduro, colhidas, fisico, virtual, transito, reservado, saldo, saldo - colhidas,
         madeira, madeiraTransito, torasRemovidas, ferro, ferroEstoque, ferroTransito, mineriosRemovidos, novosMotivos));
      Bukkit.shutdown();
   }

   private void configurarMineracao() throws Exception {
      var campo = Utilidades.class.getDeclaredField("veinMiner");
      campo.setAccessible(true);
      this.veinMiner = campo.get(this.plugin.utilidades);
      this.minerar = this.veinMiner.getClass().getMethod("iniciar", BlockBreakEvent.class);
      this.minerar.setAccessible(true);
      var fila = this.veinMiner.getClass().getDeclaredField("fila");
      fila.setAccessible(true);
      this.filaVeios = (Map<?, ?>)fila.get(this.veinMiner);
      this.plugin.getConfig().set("utilidades.veinminer", true);
      for (int i = 0; i < 4; i++) {
         Location local = new Location(this.mundo, X + 64.5 + i * 16, Y, Z + 38.5);
         ArmorStand suporte = this.mundo.spawn(local, ArmorStand.class, entidade -> entidade.setGravity(false));
         suporte.getPersistentDataContainer().set(new NamespacedKey(this.plugin, "veinminer_ativo"), PersistentDataType.BYTE, (byte)1);
         ItemStack picareta = new ItemStack(Material.DIAMOND_PICKAXE);
         picareta.editMeta(meta -> meta.setUnbreakable(true));
         UUID uuid = UUID.randomUUID();
         PlayerInventory inventario = (PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(),
            new Class<?>[]{PlayerInventory.class}, (obj, metodo, args) -> switch (metodo.getName()) {
               case "getHeldItemSlot" -> 0;
               case "getItemInMainHand" -> picareta;
               default -> throw new UnsupportedOperationException(metodo.getName());
            });
         Player jogador = (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
            (obj, metodo, args) -> switch (metodo.getName()) {
               case "getGameMode" -> GameMode.SURVIVAL;
               case "getInventory" -> inventario;
               case "getUniqueId" -> uuid;
               case "getPersistentDataContainer" -> suporte.getPersistentDataContainer();
               case "hasPermission", "isOnline" -> true;
               case "isDead", "isSneaking" -> false;
               case "getWorld" -> this.mundo;
               case "getLocation" -> local.clone();
               case "damageItemStack" -> null;
               default -> throw new UnsupportedOperationException(metodo.getName());
            });
         this.mineradores.add(new Minerador(jogador, local));
      }
   }

   private void iniciarVeios() throws Exception {
      for (Minerador minerador : this.mineradores) {
         Block origem = minerador.local.getBlock();
         for (int dz = 0; dz <= 12; dz++) origem.getRelative(0, 0, dz).setType(Material.IRON_ORE, false);
         this.minerar.invoke(this.veinMiner, new BlockBreakEvent(origem, minerador.jogador));
         origem.setType(Material.AIR, false);
      }
      if (this.filaVeios.size() != 4) throw new IllegalStateException("quatro veios precisam ser aceitos");
      this.rodadasMineracao++;
   }

   private void falhar(Exception erro) {
      this.medindo = false;
      getLogger().log(java.util.logging.Level.SEVERE, "CORE_CARGA_FAIL", erro);
      Bukkit.shutdown();
   }

   private record Minerador(Player jogador, Location local) {
   }
}
