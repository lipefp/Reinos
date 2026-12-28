import br.reinos.ReinosPlugin;
import br.reinos.colonia.Area;
import br.reinos.colonia.ArquivoHuts;
import br.reinos.colonia.Hut;
import br.reinos.colonia.RegistroHuts;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.servico.EstoqueBau;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Homologa a produção e a entrega nos serviços reais, em três partidas do mesmo Paper descartável. */
public final class EntregasR04Homologacao extends JavaPlugin implements Listener {
   private static final int Y = 140;
   private static final int Z = 4096;
   private static final int CUPULA = 4096;
   private static final int PEDREIRA = 4224;
   private static final int[] CANTEIROS = {11, 13, 15, 17};
   private static final Material[] CULTIVOS = {Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS};

   private final Path checkpoint = Path.of("entregas-r04.checkpoint");
   private final Path entregue = Path.of("entregas-r04.entregue");
   private final Set<String> bloqueados = new LinkedHashSet<>();
   private ReinosPlugin reinos;
   private World mundo;
   private Dados.Reino mar;
   private Dados.Reino terra;
   private Villager fazendeiro;
   private Villager minerador;
   private boolean retomada;
   private boolean confirmouOutraRota;
   private boolean liberouEstoque;
   private int ultimaCargaColheita;
   private int entregasAgricolas;
   private int entregasPorPrazo;
   private long inicioColheita = System.currentTimeMillis();
   private int tiques;

   @Override
   public void onEnable() {
      Bukkit.getPluginManager().registerEvents(this, this);
      Bukkit.getScheduler().runTask(this, () -> {
         try {
            preparar();
            if (!Files.exists(entregue)) Bukkit.getScheduler().runTaskTimer(this, this::observar, 1L, 1L);
         } catch (Exception erro) {
            falhar(erro);
         }
      });
   }

   private void preparar() throws Exception {
      reinos = JavaPlugin.getPlugin(ReinosPlugin.class);
      mundo = Bukkit.getWorlds().getFirst();
      mundo.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
      mundo.setGameRule(GameRule.DO_MOB_SPAWNING, false);
      mundo.setTime(2200L);
      reinos.getConfig().set("cidadaos.rotina", "desligada");
      reinos.getConfig().set("cidadaos.exigir-casa", false);
      reinos.getConfig().set("cidadaos.fisicos-maximo", 1);
      reinos.getConfig().set("cidadaos.guardas-minimo", 0);
      for (int x : new int[]{CUPULA, PEDREIRA}) {
         for (int dx = -16; dx <= 32; dx += 16) {
            for (int dz = -16; dz <= 16; dz += 16) {
               mundo.getChunkAt((x + dx) >> 4, (Z + dz) >> 4).addPluginChunkTicket(this);
            }
         }
      }
      retomada = Files.exists(checkpoint);
      if (retomada) {
         List<String> ids = Files.readAllLines(checkpoint);
         fazendeiro = (Villager) Bukkit.getEntity(UUID.fromString(ids.get(0)));
         minerador = (Villager) Bukkit.getEntity(UUID.fromString(ids.get(1)));
         mar = reinos.armazem.reinos.get("sonda-cupula");
         terra = reinos.armazem.reinos.get("sonda-mina");
         exigir(fazendeiro != null && minerador != null && mar != null && terra != null, "UUIDs ou reinos perdidos no reinício");
         if (Files.exists(entregue)) {
            verificarEntregaFinal();
            exigir(reinos.armazem.ultimaCarga(minerador.getUniqueId(), "ferro") > 0, "recibo do minério sumiu");
            getLogger().info("ENTREGAS_R04 PERSISTENCIA mesmas entidades, recipientes e recibo após o segundo reinício");
            Bukkit.shutdown();
            return;
         }
         ultimaCargaColheita = carga(fazendeiro, "carga_colheita");
         exigir(ultimaCargaColheita > 0 && carga(minerador, "carga_minerio") == 1,
            "reinício perdeu a carga dos cidadãos");
         exigir(saldo(mar, "comida") == 0 && saldo(terra, "ferro") == 0 && replantadas() > 0
            && vazioDeFerro() && minerio().getType().isAir(), "reinício perdeu o replantio, recriou a jazida ou creditou em trânsito");
         estoqueMar().clear();
         paredeDaMina(Material.AIR);
         return;
      }
      mar = reino("sonda-cupula", CUPULA, Raca.TRITAO);
      terra = reino("sonda-mina", PEDREIRA, Raca.HUMANO);
      montarCupula();
      montarPedreira();
      fazendeiro = morador(mar, local(CUPULA + 5, 0, 4), "FAZENDEIRO");
      minerador = morador(terra, local(PEDREIRA + 17, 0, 4), "MINERADOR");
   }

   private Dados.Reino reino(String id, int x, Raca raca) {
      Dados.Reino reino = new Dados.Reino(id, id);
      reino.dono = UUID.randomUUID();
      reino.membros.add(reino.dono);
      reino.mundo = mundo.getName();
      reino.nivel = 1;
      reino.aldeiaReal = true;
      reino.x = x + (raca == Raca.TRITAO ? 24 : 6);
      reino.y = Y;
      reino.z = Z + 4;
      reino.cotaVila = 100;
      reino.ultimaProducao = reinos.armazem.agora();
      reino.ultimoImposto = reino.ultimaProducao;
      Dados.Jogador jogador = reinos.armazem.jogador(reino.dono, id);
      jogador.raca = raca;
      jogador.reino = id;
      reinos.armazem.reinos.put(id, reino);
      return reino;
   }

   private Villager morador(Dados.Reino reino, Location local, String profissao) {
      Villager v = mundo.spawn(local, Villager.class, npc -> {
         npc.setPersistent(true);
         npc.getPersistentDataContainer().set(reinos.vida.kReino, PersistentDataType.STRING, reino.id);
         npc.getPersistentDataContainer().set(reinos.vida.kPapel, PersistentDataType.STRING, "cidadao");
         npc.getPersistentDataContainer().set(reinos.vida.kIndice, PersistentDataType.INTEGER, 0);
         npc.getPersistentDataContainer().set(reinos.vida.kProfissao, PersistentDataType.STRING, profissao);
      });
      reinos.rotina.preparar(v, reinos.vida.racaDo(reino));
      return v;
   }

   private void montarCupula() {
      for (int dx = 0; dx <= 21; dx++) {
         for (int dz = 0; dz <= 8; dz++) {
            bloco(CUPULA + dx, -1, dz).setType(Material.STONE, false);
            bloco(CUPULA + dx, 3, dz).setType(Material.SEA_LANTERN, false);
            for (int dy = 0; dy <= 2; dy++) {
               boolean parede = dx == 0 || dx == 21 || dz == 0 || dz == 8 || dx == 8 && dz != 4;
               bloco(CUPULA + dx, dy, dz).setType(parede ? Material.GLASS : dx < 8 ? Material.WATER : Material.AIR, false);
            }
         }
      }
      Door porta = (Door) Material.OAK_DOOR.createBlockData();
      porta.setFacing(BlockFace.EAST);
      bloco(CUPULA + 8, 0, 4).setBlockData(porta, false);
      porta.setHalf(Bisected.Half.TOP);
      bloco(CUPULA + 8, 1, 4).setBlockData(porta, false);
      bloco(CUPULA + 8, 2, 4).setType(Material.GLASS, false);
      for (int i = 0; i < CANTEIROS.length; i++) {
         int x = CUPULA + CANTEIROS[i];
         bloco(x, -1, 5).setType(Material.FARMLAND, false);
         Ageable maduro = (Ageable) CULTIVOS[i].createBlockData();
         maduro.setAge(maduro.getMaximumAge());
         bloco(x, 0, 5).setBlockData(maduro, false);
      }
      bloco(CUPULA + 3, 0, 4).setType(Material.CHEST, false);
      mar.bauEstoque = coordenadas(bloco(CUPULA + 3, 0, 4));
      encher(estoqueMar());
   }

   private void montarPedreira() throws Exception {
      for (int dx = -2; dx <= 28; dx++) {
         for (int dz = 0; dz <= 10; dz++) {
            bloco(PEDREIRA + dx, -1, dz).setType(Material.STONE, false);
         }
      }
      paredeDaMina(Material.GLASS);
      minerio().setType(Material.IRON_ORE, false);
      terra.pedreira = coordenadas(minerio());
      terra.pedreiraFundo = Y;
      Block bau = bloco(PEDREIRA + 3, 0, 4);
      bau.setType(Material.CHEST, false);
      encher(estoqueTerra());

      var campo = reinos.huts.getClass().getDeclaredField("registro");
      campo.setAccessible(true);
      RegistroHuts registro = (RegistroHuts) campo.get(reinos.huts);
      String entrada = reinos.estoqueBau.coordenadasHut(bau);
      Hut hut = new Hut("armazem-sonda-mina", terra.id, mundo.getName(), Hut.Tipo.ARMAZEM,
         PEDREIRA + 3, Y, Z + 4, 1,
         new Area(PEDREIRA + 2, Y, Z + 3, PEDREIRA + 5, Y + 2, Z + 5), List.of(), List.of(entrada));
      registro.registrar(hut);
      reinos.estoqueBau.marcarVinculo(hut, List.of(bau), "ferro");
      ArquivoHuts.salvar(reinos.getDataFolder().toPath().resolve("huts.yml"), registro);
   }

   private void paredeDaMina(Material material) {
      for (int dz = 0; dz <= 10; dz++) {
         for (int dy = 0; dy < 3; dy++) {
            bloco(PEDREIRA + 11, dy, dz).setType(material, false);
         }
      }
   }

   @EventHandler
   public void caminho(EntityPathfindEvent evento) {
      if (!retomada || minerador == null || !evento.getEntity().equals(minerador)) {
         return;
      }
      Location destino = evento.getLoc();
      if (destino.distanceSquared(local(PEDREIRA + 3, 0, 4)) > 5.0) {
         return;
      }
      String chave = coordenadas(destino.getBlock());
      if (bloqueados.size() < 3 || bloqueados.contains(chave)) {
         bloqueados.add(chave);
         evento.setCancelled(true);
      } else {
         confirmouOutraRota = true;
      }
   }

   private void observar() {
      try {
         tiques++;
         mar.ultimaProducao = terra.ultimaProducao = reinos.armazem.agora();
         if (tiques % 200 == 0) {
            getLogger().info("ENTREGAS_R04 progresso colheitas=" + replantadas() + " cargaAgricola="
               + carga(fazendeiro, "carga_colheita") + " fazendeiro=" + fazendeiro.getLocation()
               + " minerador=" + minerador.getLocation() + " cargaMinerio=" + carga(minerador, "carga_minerio")
               + " rotasBloqueadas=" + bloqueados + " outraRota=" + confirmouOutraRota
               + " tarefa=" + reinos.trabalho.estado(fazendeiro.getUniqueId())
               + " alvo=" + bloco(CUPULA + 11, 0, 5).getBlockData().getAsString()
               + " passagem=" + bloco(CUPULA + 8, 0, 4).getBlockData().getAsString()
               + " motivos=" + reinos.trabalho.diagnostico());
         }
         exigir(tiques < 3000, "tempo esgotado");
         if (!retomada) {
            if (carga(fazendeiro, "carga_colheita") <= 0 || carga(minerador, "carga_minerio") != 1) return;
            exigir(fazendeiro.getX() > CUPULA + 8 && replantadas() > 0 && minerio().getType().isAir()
               && minerador.getX() > PEDREIRA + 11,
               "a produção deve ocorrer após chegar fisicamente ao alvo");
            exigir(saldo(mar, "comida") == 0 && saldo(terra, "ferro") == 0 && vazioDeFerro(),
               "crédito antes do transporte");
            Files.write(checkpoint, List.of(fazendeiro.getUniqueId().toString(), minerador.getUniqueId().toString()));
            reinos.armazem.salvar();
            getLogger().info("ENTREGAS_R04 CHECKPOINT carga agrícola, minério e UUIDs antes da entrega");
            Bukkit.shutdown();
            return;
         }

         if (!liberouEstoque && minerador.getLocation().distanceSquared(local(PEDREIRA + 3, 0, 4)) <= 4.0) {
            exigir(carga(minerador, "carga_minerio") == 1 && vazioDeFerro() && saldo(terra, "ferro") == 0,
               "estoque cheio não preservou o minério com o cidadão");
            exigir(confirmouOutraRota && bloqueados.size() == 3, "a entrega não testou uma aproximação além das três bloqueadas");
            estoqueTerra().setItem(0, null);
            liberouEstoque = true;
         }
         int cargaColheita = carga(fazendeiro, "carga_colheita");
         if (ultimaCargaColheita > 0 && cargaColheita == 0) {
            double distancia = Math.sqrt(fazendeiro.getLocation().distanceSquared(local(CUPULA + 3, 0, 4)));
            long viagem = System.currentTimeMillis() - inicioColheita;
            boolean noBau = distancia * distancia <= 4.1;
            // Trabalho.entregarCarga credita comida depois de 15 s de caminho, mesmo longe do baú. Um segundo de folga entre os relógios.
            exigir(noBau || viagem >= 14000L, "a carga agrícola chegou ao estoque sem o fazendeiro alcançar o baú: distância="
               + distancia + ", " + viagem + " ms depois da colheita");
            entregasAgricolas++;
            if (!noBau) entregasPorPrazo++;
            getLogger().info("ENTREGAS_R04 colheita entregue " + (noBau ? "no baú" : "por prazo") + " distancia=" + distancia + " ms=" + viagem);
         }
         if (ultimaCargaColheita == 0 && cargaColheita > 0) inicioColheita = System.currentTimeMillis();
         ultimaCargaColheita = cargaColheita;
         Material comida = EstoqueBau.materialDaCategoria("comida");
         if (liberouEstoque && replantadas() == 4 && quantidade(estoqueMar(), comida) == 7
            && quantidade(estoqueTerra(), Material.IRON_INGOT) == 1) {
            exigir(entregasAgricolas == 4, "nem todas as culturas foram entregues");
            exigir(entregasPorPrazo <= 1, "o fazendeiro quase não chega ao baú: " + entregasPorPrazo + " de 4 entregas só pelo prazo");
            verificarEntregaFinal();
            Files.createFile(entregue);
            reinos.armazem.salvar();
            getLogger().info("ENTREGAS_R04 PASS quatro culturas, 7 comidas, 1 ferro, mesmas entidades e rota alternativa");
            Bukkit.shutdown();
         }
      } catch (Exception erro) {
         falhar(erro);
      }
   }

   private void verificarEntregaFinal() {
      exigir(replantadas() == 4 && carga(fazendeiro, "carga_colheita") == 0 && carga(minerador, "carga_minerio") == 0
         && quantidade(estoqueMar(), EstoqueBau.materialDaCategoria("comida")) == 7
         && quantidade(estoqueTerra(), Material.IRON_INGOT) == 1
         && saldo(mar, "comida") == 7 && saldo(terra, "ferro") == 1, "saldo, estoque físico e carga divergiram");
      exigir(quantidade(estoqueTerra(), Material.COBBLESTONE) == 26 * 64, "inventário anterior sofreu alteração");
   }

   private int replantadas() {
      int prontas = 0;
      for (int i = 0; i < CANTEIROS.length; i++) {
         Block cultura = bloco(CUPULA + CANTEIROS[i], 0, 5);
         if (cultura.getType() == CULTIVOS[i] && ((Ageable) cultura.getBlockData()).getAge() == 0) prontas++;
      }
      return prontas;
   }

   private int saldo(Dados.Reino reino, String categoria) {
      return reinos.estoqueBau.totalDisponivel(reino, categoria) + reino.reservaCidadaos.getOrDefault(categoria, 0);
   }

   private int carga(Villager v, String chave) {
      return v.getPersistentDataContainer().getOrDefault(new NamespacedKey(reinos, chave), PersistentDataType.INTEGER, 0);
   }

   private static int quantidade(Inventory inventario, Material material) {
      return inventario.all(material).values().stream().mapToInt(ItemStack::getAmount).sum();
   }

   private boolean vazioDeFerro() {
      return quantidade(estoqueTerra(), Material.IRON_INGOT) == 0;
   }

   private static void encher(Inventory inventario) {
      for (int i = 0; i < inventario.getSize(); i++) inventario.setItem(i, new ItemStack(Material.COBBLESTONE, 64));
   }

   private Block minerio() { return bloco(PEDREIRA + 18, 0, 4); }
   private Inventory estoqueMar() { return ((Chest) bloco(CUPULA + 3, 0, 4).getState()).getInventory(); }
   private Inventory estoqueTerra() { return ((Chest) bloco(PEDREIRA + 3, 0, 4).getState()).getInventory(); }
   private Block bloco(int x, int dy, int dz) { return mundo.getBlockAt(x, Y + dy, Z + dz); }
   private Location local(int x, int dy, int dz) { return new Location(mundo, x + 0.5, Y + dy, Z + dz + 0.5); }
   private static String coordenadas(Block bloco) { return bloco.getX() + "," + bloco.getY() + "," + bloco.getZ(); }

   private static void exigir(boolean condicao, String mensagem) {
      if (!condicao) throw new IllegalStateException(mensagem);
   }

   private void falhar(Exception erro) {
      getLogger().log(java.util.logging.Level.SEVERE, "ENTREGAS_R04 FAIL", erro);
      Bukkit.shutdown();
   }
}
