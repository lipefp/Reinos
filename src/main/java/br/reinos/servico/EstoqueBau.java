package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.colonia.Hut;
import br.reinos.dados.PagamentoHut;
import br.reinos.dados.TransferenciaEstoque;
import br.reinos.servico.InventariosArmazem.Deposito;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class EstoqueBau implements Listener {
   private final ReinosPlugin p;
   private final Map<String, Long> ultimoAvisoSemBau = new HashMap<>();
   private final InventariosArmazem armazens;
   private final NamespacedKey identidade;
   private final NamespacedKey ultimoDeposito;
   private final NamespacedKey ultimoPagamentoHut;
   private final EstoqueManual manual;
   private long ultimoAvisoPendente;
   private int cursorVilas;

   public EstoqueBau(ReinosPlugin p) {
      this.p = p;
      this.armazens = new InventariosArmazem(p);
      this.identidade = new NamespacedKey(p, "deposito_identidade");
      this.ultimoDeposito = new NamespacedKey(p, "deposito_ultimo_recibo");
      this.ultimoPagamentoHut = new NamespacedKey(p, "deposito_ultima_melhoria");
      this.manual = new EstoqueManual(p, this, this.identidade);
   }

   public void iniciar() {
      Bukkit.getPluginManager().registerEvents(this, this.p);
      Bukkit.getScheduler().runTaskTimer(this.p, this::tique, 200L, 200L);
   }

   public static Material materialDaCategoria(String cat) {
      if (cat == null) {
         return null;
      } else {
         String nome = Regras.ITEM_DA_CATEGORIA.get(cat.toLowerCase(Locale.ROOT));
         return nome == null ? null : Material.matchMaterial(nome);
      }
   }

   public Block blocoBau(Dados.Reino r, boolean forcarChunk) {
      if (r == null || r.npc || r.bauEstoque == null || r.mundo == null) {
         return null;
      }
      World mundo = Bukkit.getWorld(r.mundo);
      Block b = mundo == null ? null : InventariosArmazem.localizar(mundo, r.bauEstoque, ",", forcarChunk);
      return b != null && b.getState() instanceof Container ? b : null;
   }

   public Block blocoBau(Dados.Reino r) {
      return this.blocoBau(r, false);
   }

   public Inventory inventarioBau(Dados.Reino r, boolean forcarChunk) {
      return this.inventarios(r, forcarChunk).stream().findFirst().map(Deposito::inventario).orElse(null);
   }

   public Inventory inventarioBau(Dados.Reino r) {
      return this.inventarioBau(r, false);
   }

   public String coordenadasHut(Block b) {
      return InventariosArmazem.coordenadas(b);
   }

   public List<Block> validarVinculo(Dados.Reino r, Hut h, Block b, String categoria) {
      return this.armazens.validar(r, h, b, categoria);
   }

   public void marcarVinculo(Hut h, List<Block> partes, String categoria) {
      this.armazens.marcar(h, partes, categoria);
   }

   public void liberarVinculos(Dados.Reino r, Hut h) {
      this.armazens.liberar(r, h, this.blocoBau(r, true));
   }

   public void liberarAnexo(Dados.Reino r, Hut h, List<String> partes) {
      this.armazens.liberar(r, h, this.blocoBau(r), partes);
   }

   private List<Deposito> inventarios(Dados.Reino r, boolean forcarChunk) {
      return r == null || r.npc ? List.of() : this.armazens.listar(r, this.blocoBau(r, forcarChunk));
   }

   List<Deposito> depositosManuais(Dados.Reino reino) {
      return this.inventarios(reino, false);
   }

   public Reinos.R depositarDoJogador(Player jogador, Dados.Reino reino) {
      return this.manual.depositar(jogador, reino);
   }

   public Reinos.R retirarParaJogador(Player jogador, Dados.Reino reino, String categoria, int quantidade) {
      return this.manual.retirar(jogador, reino, categoria, quantidade);
   }

   private boolean emMovimentoManual(Deposito deposito) {
      return deposito.partes().stream().anyMatch(this.manual::bloqueado);
   }

   private List<Deposito> paraCategoria(Dados.Reino r, String categoria) {
      return this.inventarios(r, false).stream().filter(d -> !this.emMovimentoManual(d))
         .filter(d -> d.categoria().isEmpty() || d.categoria().equals(categoria))
         .sorted(Comparator.comparing(d -> d.categoria().isEmpty())).toList();
   }

   public record ResumoArmazem(int depositos, int livres, int slots) {}

   public ResumoArmazem resumo(Dados.Reino reino, Hut hut) {
      int depositos = 0, livres = 0, slots = 0;
      for (Deposito d : this.armazens.listar(reino, null)) {
         if (!hut.inventarios().contains(this.coordenadasHut(d.entrada()))) continue;
         depositos++;
         for (ItemStack item : d.inventario().getStorageContents()) {
            slots++;
            if (item == null || item.isEmpty()) livres++;
         }
      }
      return new ResumoArmazem(depositos, livres, slots);
   }

   boolean temEspaco(Dados.Reino reino, String categoria, Block destino) {
      ItemStack item = new ItemStack(materialDaCategoria(categoria));
      return this.paraCategoria(reino, categoria).stream().anyMatch(d -> d.entrada().equals(destino)
         && InventariosArmazem.capacidade(d.inventario(), item) > 0);
   }

   public Block destino(Dados.Reino r, String categoria, Location local) {
      Material material = materialDaCategoria(categoria);
      if (material == null) {
         return null;
      }
      ItemStack item = new ItemStack(material);
      return this.paraCategoria(r, categoria).stream().filter(d -> d.entrada().getWorld().equals(local.getWorld()))
         .min(Comparator.<Deposito, Boolean>comparing(d -> InventariosArmazem.capacidade(d.inventario(), item) == 0)
            .thenComparing(d -> d.categoria().isEmpty()).thenComparingDouble(d -> d.entrada().getLocation().distanceSquared(local)))
         .map(Deposito::entrada).orElse(null);
   }

   private int distribuir(Dados.Reino r, String categoria, int quantidade, Material material) {
      if (material != null) {
         for (Deposito d : this.paraCategoria(r, categoria)) {
            quantidade = adicionarAoInventario(d.inventario(), material, quantidade);
            if (quantidade == 0) {
               break;
            }
         }
      }
      return quantidade;
   }

   /** Anota de que árvore veio a madeira que entrou no saldo. Carvalho é o padrão e não precisa de anotação. */
   static void creditarTipo(Dados.Reino r, Material tipo, int quantidade) {
      if (!r.npc && quantidade > 0 && tipo != null && tipo != Material.OAK_LOG && tipo.isItem()
         && "madeira".equals(Regras.categoria(tipo.name()))) {
         r.tiposMadeira.merge(tipo.name(), quantidade, Integer::sum);
      }
   }

   /** Itens que podem sair do saldo, com o máximo de cada um. O padrão fica por último e cobre todo o saldo. */
   private static Map<Material, Integer> opcoes(Dados.Reino r, String categoria, int saldo) {
      Map<Material, Integer> opcoes = new LinkedHashMap<>();
      if ("madeira".equals(categoria)) {
         r.tiposMadeira.forEach((nome, quantidade) -> {
            Material tipo = Material.matchMaterial(nome);
            if (tipo != null && tipo.isItem() && quantidade > 0) opcoes.put(tipo, Math.min(saldo, quantidade));
         });
      }
      Material padrao = materialDaCategoria(categoria);
      if (padrao != null) opcoes.put(padrao, saldo);
      return opcoes;
   }

   public int depositar(Dados.Reino r, String categoria, int qtd) {
      return this.depositar(r, categoria, qtd, null);
   }

   int depositar(Dados.Reino r, String categoria, int qtd, Material tipo) {
      if (r == null || qtd <= 0) {
         return 0;
      }
      if (r.npc) {
         r.estoque.merge(categoria, qtd, Integer::sum);
         return qtd;
      }
      int falta = this.distribuir(r, categoria, qtd, tipo == null || !tipo.isItem() ? materialDaCategoria(categoria) : tipo);
      if (falta > 0) {
         r.estoque.merge(categoria, falta, Integer::sum);
         creditarTipo(r, tipo, falta);
         if (!this.temBau(r)) {
            this.avisarSemBau(r);
         }
      }
      return qtd - falta;
   }

   public static int adicionarAoInventario(Inventory inv, Material mat, int qtd) {
      int falta = qtd;
      int max = Math.max(1, mat.getMaxStackSize());

      while (falta > 0) {
         int lote = Math.min(falta, max);
         Map<Integer, ItemStack> sobra = inv.addItem(new ItemStack(mat, lote));
         int naoCoube = 0;

         for (ItemStack it : sobra.values()) {
            naoCoube += it.getAmount();
         }

         falta -= lote - naoCoube;
         if (naoCoube > 0) {
            break;
         }
      }

      return falta;
   }

   public int despejarPendentes(Dados.Reino r) {
      if (r == null || r.npc || this.manual.reinoPendente(r)) {
         return 0;
      }
      try {
         TransferenciaEstoque pendente = this.p.armazem.depositoPendente();
         if (pendente != null) {
            return pendente.reino().equals(r.id) ? this.confirmarDeposito(pendente) : 0;
         }
         for (Map.Entry<String, Integer> saldo : r.estoque.entrySet()) {
            if (saldo.getValue() <= 0) {
               if ("madeira".equals(saldo.getKey())) r.tiposMadeira.clear();
               continue;
            }
            for (var opcao : opcoes(r, saldo.getKey(), saldo.getValue()).entrySet()) {
               ItemStack item = new ItemStack(opcao.getKey());
               for (Deposito d : this.paraCategoria(r, saldo.getKey())) {
                  for (Block parte : d.partes()) {
                     if (!(parte.getState() instanceof Container estado)) {
                        continue;
                     }
                     int quantidade = Math.min(opcao.getValue(), InventariosArmazem.capacidade(estado.getSnapshotInventory(), item));
                     if (quantidade <= 0) {
                        continue;
                     }
                     String id = estado.getPersistentDataContainer().get(this.identidade, PersistentDataType.STRING);
                     if (id == null) {
                        id = UUID.randomUUID().toString();
                        estado.getPersistentDataContainer().set(this.identidade, PersistentDataType.STRING, id);
                        if (!estado.update(false, false)) {
                           return 0;
                        }
                        // Uma reserva só aponta para uma identidade já salva na região do depósito.
                        parte.getWorld().save(true);
                     }
                     TransferenciaEstoque ordem = new TransferenciaEstoque(UUID.randomUUID(), r.id, r.fundadoEm,
                        saldo.getKey(), quantidade, parte.getWorld().getUID(), parte.getX(), parte.getY(), parte.getZ(), UUID.fromString(id));
                     this.p.armazem.reservarDeposito(ordem);
                     return this.confirmarDeposito(ordem);
                  }
               }
            }
         }
      } catch (IOException | RuntimeException erro) {
         this.avisarPendente(erro.getMessage());
      }
      return 0;
   }

   private int confirmarDeposito(TransferenciaEstoque ordem) throws IOException {
      this.p.armazem.confirmarReservaDeposito();
      World mundo = Bukkit.getWorld(ordem.mundo());
      if (mundo == null || !mundo.isChunkLoaded(ordem.x() >> 4, ordem.z() >> 4)) {
         return 0;
      }
      Block bloco = mundo.getBlockAt(ordem.x(), ordem.y(), ordem.z());
      if (!(bloco.getState() instanceof Container estado)
         || !ordem.deposito().toString().equals(estado.getPersistentDataContainer().get(this.identidade, PersistentDataType.STRING))) {
         this.avisarPendente("O depósito reservado foi substituído ou removido. Ordem " + ordem.id());
         return 0;
      }
      if (!ordem.id().toString().equals(estado.getPersistentDataContainer().get(this.ultimoDeposito, PersistentDataType.STRING))) {
         Dados.Reino r = this.p.armazem.reinos.get(ordem.reino());
         if (r == null || r.fundadoEm != ordem.fundadoEm() || materialDaCategoria(ordem.categoria()) == null) {
            return 0;
         }
         boolean autorizado = this.paraCategoria(r, ordem.categoria()).stream()
            .anyMatch(d -> d.partes().contains(bloco));
         Inventory snapshot = estado.getSnapshotInventory();
         // A ordem guarda só a categoria. Em uma retomada, qualquer madeira que caiba vale a mesma quantidade.
         Material material = opcoes(r, ordem.categoria(), ordem.quantidade()).entrySet().stream()
            .filter(o -> o.getValue() >= ordem.quantidade()
               && InventariosArmazem.capacidade(snapshot, new ItemStack(o.getKey())) >= ordem.quantidade())
            .map(Map.Entry::getKey).findFirst().orElse(null);
         if (!autorizado || material == null) {
            this.p.armazem.encerrarDeposito(ordem, true);
            return 0;
         }
         if (adicionarAoInventario(snapshot, material, ordem.quantidade()) != 0) {
            throw new IOException("O snapshot do depósito perdeu capacidade");
         }
         estado.getPersistentDataContainer().set(this.ultimoDeposito, PersistentDataType.STRING, ordem.id().toString());
         if (!estado.update(false, false)) {
            return 0;
         }
         if ("madeira".equals(ordem.categoria())) {
            r.tiposMadeira.computeIfPresent(material.name(), (nome, n) -> n > ordem.quantidade() ? n - ordem.quantidade() : null);
         }
      }

      // Conteúdo e recibo ficam no mesmo bloco. A reserva só fecha após o flush do Paper.
      mundo.save(true);
      this.p.armazem.encerrarDeposito(ordem, false);
      return ordem.quantidade();
   }

   private void avisarPendente(String motivo) {
      long agora = System.currentTimeMillis();
      if (agora - this.ultimoAvisoPendente >= 30000L) {
         this.ultimoAvisoPendente = agora;
         this.p.getLogger().warning("Estoque pendente: " + motivo);
      }
   }

   public Map<String, Integer> conteudoBau(Dados.Reino r) {
      Map<String, Integer> mapa = new LinkedHashMap<>();
      for (Deposito d : this.inventarios(r, false)) {
         for (ItemStack item : d.inventario().getContents()) {
            if (item != null && !item.isEmpty()) {
               String categoria = Regras.categoria(item.getType().name());
               if (categoria != null) {
                  mapa.merge(categoria, item.getAmount(), Integer::sum);
               }
            }
         }
      }
      return mapa;
   }

   public int totalDisponivel(Dados.Reino r, String categoria) {
      return r.estoque.getOrDefault(categoria, 0) + this.conteudoBau(r).getOrDefault(categoria, 0);
   }

   public boolean depositarItem(Dados.Reino r, ItemStack item) {
      if (r == null || item == null || item.isEmpty()) {
         return false;
      }
      for (Deposito d : this.paraCategoria(r, Regras.categoria(item.getType().name()))) {
         if (InventariosArmazem.capacidade(d.inventario(), item) >= item.getAmount()) {
            return d.inventario().addItem(item.clone()).isEmpty();
         }
      }
      return false;
   }

   public boolean temBau(Dados.Reino r) {
      return r != null && !r.npc && (r.bauEstoque != null && !r.bauEstoque.isBlank()
         || this.p.huts != null && this.p.huts.armazens(r).stream().anyMatch(h -> !h.inventarios().isEmpty()));
   }

   public PagamentoHut planejarMelhoria(Dados.Reino reino, Hut hut, int custo) throws IOException {
      if (this.manual.reinoPendente(reino)) throw new IOException("O estoque aguarda um movimento manual");
      World mundo = Bukkit.getWorld(reino.mundo);
      if (mundo == null) throw new IOException("Mundo do armazém indisponível");
      var baixas = new ArrayList<PagamentoHut.Baixa>();
      int falta = custo;
      boolean identidadeNova = false;
      for (Deposito deposito : this.inventarios(reino, false)) {
         for (Block bloco : deposito.partes()) {
            if (falta == 0) break;
            Container estado = (Container) bloco.getState();
            int quantidade = Math.min(falta, madeiraNoInventario(estado.getSnapshotInventory()));
            if (quantidade == 0) continue;
            String id = estado.getPersistentDataContainer().get(this.identidade, PersistentDataType.STRING);
            if (id == null) {
               id = UUID.randomUUID().toString();
               estado.getPersistentDataContainer().set(this.identidade, PersistentDataType.STRING, id);
               if (!estado.update(false, false)) throw new IOException("Não foi possível identificar um depósito");
               identidadeNova = true;
            }
            baixas.add(new PagamentoHut.Baixa(InventariosArmazem.coordenadas(bloco), UUID.fromString(id), quantidade));
            falta -= quantidade;
         }
      }
      if (falta > reino.estoque.getOrDefault("madeira", 0)) throw new IOException("Madeira insuficiente");
      if (identidadeNova) mundo.save(true);
      return new PagamentoHut(UUID.randomUUID(), hut.id(), reino.id, reino.fundadoEm, mundo.getUID(),
         hut.nivel(), falta, baixas);
   }

   public void confirmarMelhoria(PagamentoHut ordem, Dados.Reino reino) throws IOException {
      World mundo = Bukkit.getWorld(ordem.mundo());
      if (mundo == null || !reino.id.equals(ordem.reino()) || reino.fundadoEm != ordem.fundadoEm()
         || !mundo.getName().equals(reino.mundo)) {
         throw new IOException("O mundo ou o reino do pagamento está indisponível");
      }
      var pendentes = new LinkedHashMap<Container, Integer>();
      String id = ordem.id().toString();
      for (var baixa : ordem.baixas()) {
         Block bloco = InventariosArmazem.localizar(mundo, baixa.posicao(), ":", false);
         if (bloco == null || !(bloco.getState() instanceof Container estado)
            || !baixa.identidade().toString().equals(estado.getPersistentDataContainer()
               .get(this.identidade, PersistentDataType.STRING))) {
            throw new IOException("Depósito do pagamento indisponível em " + baixa.posicao());
         }
         if (id.equals(estado.getPersistentDataContainer().get(this.ultimoPagamentoHut, PersistentDataType.STRING))) continue;
         if (!this.armazens.permitido(reino, bloco) || !this.armazens.ehVinculado(reino, bloco, estado, this.blocoBau(reino))
            || madeiraNoInventario(estado.getSnapshotInventory()) < baixa.quantidade()) {
            throw new IOException("Madeira reservada indisponível em " + baixa.posicao());
         }
         pendentes.put(estado, baixa.quantidade());
      }
      this.p.armazem.debitarMadeiraHut(ordem, reino);
      for (var baixa : pendentes.entrySet()) {
         Container estado = baixa.getKey();
         retirarMadeira(estado.getSnapshotInventory(), baixa.getValue());
         estado.getPersistentDataContainer().set(this.ultimoPagamentoHut, PersistentDataType.STRING, id);
         if (!estado.update(false, false)) throw new IOException("Não foi possível confirmar a baixa da madeira");
      }
      if (!ordem.baixas().isEmpty()) mundo.save(true);
   }

   private static int madeiraNoInventario(Inventory inventario) {
      int madeira = 0;
      for (ItemStack pilha : inventario.getStorageContents()) {
         if (madeira(pilha)) madeira += pilha.getAmount();
      }
      return madeira;
   }

   private static boolean madeira(ItemStack pilha) {
      return pilha != null && !pilha.isEmpty() && "madeira".equals(Regras.categoria(pilha.getType().name()));
   }

   private static void retirarMadeira(Inventory inventario, int quantidade) {
      for (int slot = 0; quantidade > 0 && slot < inventario.getSize(); slot++) {
         ItemStack pilha = inventario.getItem(slot);
         if (!madeira(pilha)) continue;
         int baixa = Math.min(quantidade, pilha.getAmount());
         pilha.setAmount(pilha.getAmount() - baixa);
         inventario.setItem(slot, pilha.isEmpty() ? null : pilha);
         quantidade -= baixa;
      }
   }

   public int retirar(Dados.Reino r, String categoria, int qtd) {
      if (r == null || qtd <= 0) {
         return 0;
      }
      int falta = qtd;
      for (Deposito d : this.inventarios(r, false)) {
         if (this.emMovimentoManual(d)) continue;
         Inventory inv = d.inventario();
         for (int i = 0; i < inv.getSize() && falta > 0; i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && !item.isEmpty() && categoria.equals(Regras.categoria(item.getType().name()))) {
               int tirar = Math.min(falta, item.getAmount());
               if (tirar == item.getAmount()) {
                  inv.setItem(i, null);
               } else {
                  item.setAmount(item.getAmount() - tirar);
                  inv.setItem(i, item);
               }
               falta -= tirar;
            }
         }
         if (falta == 0) {
            return qtd;
         }
      }
      int pendente = r.estoque.getOrDefault(categoria, 0);
      int tirar = Math.min(falta, pendente);
      if (tirar > 0) {
         int sobra = pendente - tirar;
         r.estoque.compute(categoria, (chave, valor) -> sobra == 0 ? null : sobra);
      }
      return qtd - falta + tirar;
   }

   private void avisarSemBau(Dados.Reino r) {
      long agora = System.currentTimeMillis();
      if (agora - this.ultimoAvisoSemBau.getOrDefault(r.id, 0L) >= 600000L) {
         this.ultimoAvisoSemBau.put(r.id, agora);
         if (r.dono != null) {
            Player sob = Bukkit.getPlayer(r.dono);
            if (sob != null) {
               sob.sendMessage(
                  Component.text(
                     "\ud83d\udce6 Dica: mire em um baú ou barril da sua vila e use /reino estoque para os trabalhadores guardarem os recursos lá dentro!",
                     NamedTextColor.YELLOW
                  )
               );
            }
         }
      }
   }

   private void tique() {
      this.manual.retomar();
      TransferenciaEstoque ordem = this.p.armazem.depositoPendente();
      if (ordem != null) {
         try {
            this.confirmarDeposito(ordem);
         } catch (IOException | RuntimeException erro) {
            this.avisarPendente(erro.getMessage());
         }
         return;
      }

      List<Dados.Reino> reinos = this.p.armazem.reinos.values().stream().filter(this::temBau)
         .filter(reino -> this.p.huts == null || !this.p.huts.reinoEmPagamento(reino)).toList();
      if (reinos.isEmpty()) {
         return;
      }
      // Uma confirmação física por ciclo, com rodízio entre vilas.
      for (int i = 0; i < reinos.size(); i++) {
         Dados.Reino r = reinos.get(Math.floorMod(this.cursorVilas++, reinos.size()));
         this.p.reinos.recolherParaEstoque(r);
         if (this.despejarPendentes(r) > 0 || this.p.armazem.depositoPendente() != null) {
            return;
         }
      }
   }

   public void comando(Player pl, Dados.Reino r, String[] a) {
      if (r == null) {
         pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED));
      } else if (a.length > 1 && (a[1].equalsIgnoreCase("area") || a[1].equalsIgnoreCase("área"))) {
         this.p.menuHuts.criarArmazem(pl, r, pl.getTargetBlockExact(6));
      } else if (a.length > 1 && a[1].equalsIgnoreCase("menu")) {
         this.p.menuHuts.estoque(pl, r, null);
      } else if (a.length <= 1 || !a[1].equalsIgnoreCase("remover")) {
         Block mirado = pl.getTargetBlockExact(6);
         if (a.length == 1 && (mirado == null || !(mirado.getState() instanceof Container))) {
            this.p.menuHuts.estoque(pl, r, mirado);
         } else if (mirado == null || !(mirado.getState() instanceof Container) || a.length != 1 && !a[1].equalsIgnoreCase("definir")) {
            if (!this.temBau(r)) {
               pl.sendMessage(Component.text("\ud83d\udce6 " + r.nome + " ainda não tem um Baú de Estoque definido.", NamedTextColor.YELLOW));
               pl.sendMessage(Component.text("Mire em um Baú, Baú Duplo ou Barril dentro da vila e use /reino estoque para definir!", NamedTextColor.GRAY));
               if (!r.estoque.isEmpty()) {
                  pl.sendMessage(Component.text("Aguardando baú (pendente): " + r.estoque, NamedTextColor.GRAY));
               }
            } else {
               Block b = this.blocoBau(r);
               Map<String, Integer> noBau = this.conteudoBau(r);
               pl.sendMessage(Component.text("— Estoque de " + r.nome + " —", NamedTextColor.GOLD));
               pl.sendMessage(Component.text("Itens no baú: " + (noBau.isEmpty() ? "vazio (ou chunk longe)" : noBau.toString()), NamedTextColor.YELLOW));
               if (!r.estoque.isEmpty()) {
                  pl.sendMessage(Component.text("Pendente para entrar no baú (se estiver cheio): " + r.estoque, NamedTextColor.GRAY));
               }

               if (b != null && pl.getWorld().equals(b.getWorld()) && pl.getLocation().distanceSquared(b.getLocation()) < 4096.0) {
                  pl.spawnParticle(Particle.END_ROD, b.getLocation().add(0.5, 1.2, 0.5), 12, 0.25, 0.35, 0.25, 0.02);
               }

               pl.sendMessage(Component.text("Para trocar de baú, mire em outro baú/barril e use /reino estoque.", NamedTextColor.DARK_GRAY));
            }
         } else {
            this.definir(pl, r, mirado);
         }
      } else if (!pl.getUniqueId().equals(r.dono)) {
         pl.sendMessage(Component.text("Só o soberano pode desvincular o Baú de Estoque.", NamedTextColor.RED));
      } else {
         r.bauEstoque = null;
         this.p.armazem.salvar();
         pl.sendMessage(Component.text("Baú de Estoque desvinculado. Os armazéns permanecem ativos.", NamedTextColor.YELLOW));
      }
   }

   public void definir(Player pl, Dados.Reino r, Block mirado) {
         if (r == null || this.p.armazem.reinoDe(pl.getUniqueId()) != r || !pl.getUniqueId().equals(r.dono)) {
            pl.sendMessage(Component.text("Só o soberano pode definir o Baú de Estoque da vila.", NamedTextColor.RED));
         } else if (InventariosArmazem.partes(mirado).isEmpty()
            || InventariosArmazem.partes(mirado).stream().anyMatch(parte -> !this.armazens.permitido(r, parte))) {
            pl.sendMessage(Component.text("O Baú de Estoque precisa estar dentro do território de " + r.nome + ".", NamedTextColor.RED));
         } else {
            this.armazens.marcarLegado(r, InventariosArmazem.partes(mirado));
            r.bauEstoque = mirado.getX() + "," + mirado.getY() + "," + mirado.getZ();
            this.p.armazem.salvar();
            this.p.reinos.recolherParaEstoque(r);
            int entrou = this.despejarPendentes(r);
            this.conteudoBau(r);
            mirado.getWorld().playSound(mirado.getLocation(), Sound.BLOCK_CHEST_CLOSE, 1.0F, 1.1F);
            mirado.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mirado.getLocation().add(0.5, 1.1, 0.5), 14, 0.4, 0.3, 0.4);
            pl.sendMessage(
               Component.text(
                  "✔ Baú de Estoque de "
                     + r.nome
                     + " definido em "
                     + r.bauEstoque
                     + "!"
                     + (
                        entrou > 0
                           ? " (" + entrou + " itens que já estavam pendentes foram colocados dentro dele!)"
                           : " Os trabalhadores vão guardar a parte da vila aqui dentro."
                     ),
                  NamedTextColor.GREEN
               )
            );
         }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void verificarQuebra(BlockBreakEvent e) {
      Block b = e.getBlock();
      if (!(b.getState() instanceof Container recipiente)) {
         return;
      }
      if (this.manual.bloqueado(b) || InventariosArmazem.partes(b).stream().anyMatch(this.manual::bloqueado)) {
         e.setCancelled(true);
         e.getPlayer().sendMessage(Component.text("Este depósito aguarda um movimento de estoque.", NamedTextColor.YELLOW));
         return;
      }
      TransferenciaEstoque pendente = this.p.armazem.depositoPendente();
      if (pendente != null && pendente.mundo().equals(b.getWorld().getUID())
         && InventariosArmazem.partes(b).stream().anyMatch(parte ->
            parte.getX() == pendente.x() && parte.getY() == pendente.y() && parte.getZ() == pendente.z())) {
         e.setCancelled(true);
         e.getPlayer().sendMessage(Component.text("Este depósito aguarda a confirmação da entrega.", NamedTextColor.YELLOW));
         return;
      }
      Dados.Reino r = this.p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
      if (this.p.huts != null && (this.p.huts.depositoEmPagamento(b)
         || InventariosArmazem.partes(b).stream().anyMatch(this.p.huts::depositoEmPagamento))) {
         e.setCancelled(true);
         e.getPlayer().sendMessage(Component.text("Este depósito aguarda a confirmação de uma melhoria.", NamedTextColor.YELLOW));
         return;
      }
      if (r != null && this.armazens.ehVinculado(r, b, recipiente, this.blocoBau(r))
         && !e.getPlayer().getUniqueId().equals(r.dono) && !e.getPlayer().hasPermission("reinos.admin")) {
         e.setCancelled(true);
         e.getPlayer().sendMessage(Component.text("Só o soberano pode quebrar um depósito vinculado.", NamedTextColor.RED));
      }
   }

   @EventHandler
   public void retomarEstoqueManual(PlayerJoinEvent evento) {
      this.manual.retomar(evento.getPlayer());
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void protegerAberturaManual(InventoryOpenEvent evento) {
      if (this.manual.bloqueado(evento.getInventory())) evento.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void protegerMovimentoManual(InventoryMoveItemEvent evento) {
      if (this.manual.bloqueado(evento.getSource()) || this.manual.bloqueado(evento.getDestination())) {
         evento.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void protegerCliqueManual(InventoryClickEvent evento) {
      if (this.manual.jogadorPendente(evento.getWhoClicked().getUniqueId())
         || this.manual.bloqueado(evento.getView().getTopInventory())) evento.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void protegerArrasteManual(InventoryDragEvent evento) {
      if (this.manual.jogadorPendente(evento.getWhoClicked().getUniqueId())
         || this.manual.bloqueado(evento.getView().getTopInventory())) evento.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void desvincularQuebra(BlockBreakEvent e) {
      Block b = e.getBlock();
      if (b.getState() instanceof Container) {
         Dados.Reino r = this.p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
         if (r != null && this.p.huts != null) {
            this.p.huts.removerAnexoQuebrado(r, b);
         }
         if (r != null && b.equals(this.blocoBau(r))) {
            r.bauEstoque = null;
            this.p.armazem.salvar();
         }
      }
   }
}
