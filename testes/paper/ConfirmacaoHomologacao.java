import br.reinos.ReinosPlugin;
import br.reinos.menu.Confirmacao;
import br.reinos.modelo.*;
import br.reinos.regras.Mundo;
import java.lang.reflect.Proxy;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Guerra e fim de aliança pelos três caminhos. Só o jogador é sintético: telas, eventos e regras são do Paper e do Reinos. */
public final class ConfirmacaoHomologacao extends JavaPlugin {
    private static final String ID = "teste-confirma";
    private ReinosPlugin plugin;
    private World mundo;
    private Dados.Reino reino, vizinho, npc;
    private Sujeito dono, membro;
    private record Passo(int espera, Caso caso) {}
    private final Queue<Passo> passos = new ArrayDeque<>();

    private interface Caso { void rodar() throws Exception; }

    private final class Sujeito {
        final UUID id;
        final String nome;
        final Inventory mochila = Bukkit.createInventory(null, 36);
        Inventory tela;
        int abertas;
        String aviso = "";
        final InventoryView vista;
        final Player jogador;

        Sujeito(String nome, String reinoId) {
            this.nome = nome;
            id = UUID.nameUUIDFromBytes(nome.getBytes());
            var dados = new Dados.Jogador(id, nome);
            dados.reino = reinoId;
            plugin.armazem.jogadores.put(id, dados);
            PlayerInventory inv = (PlayerInventory)Proxy.newProxyInstance(getClassLoader(), new Class[]{PlayerInventory.class}, (o, m, a) -> {
                try { return Inventory.class.getMethod(m.getName(), m.getParameterTypes()).invoke(mochila, a); }
                catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
            });
            vista = (InventoryView)Proxy.newProxyInstance(getClassLoader(), new Class[]{InventoryView.class}, (o, m, a) -> switch (m.getName()) {
                case "getTopInventory" -> tela == null ? mochila : tela; // sem tela aberta, o cliente mostra a mochila
                case "getInventory" -> (int)a[0] < tela.getSize() ? tela : mochila;
                case "getBottomInventory" -> inv;
                case "getPlayer" -> jogador();
                case "convertSlot" -> (int)a[0] < tela.getSize() ? a[0] : (int)a[0] - tela.getSize();
                case "getType" -> InventoryType.CHEST;
                default -> throw new UnsupportedOperationException(m.getName());
            });
            jogador = (Player)Proxy.newProxyInstance(getClassLoader(), new Class[]{Player.class}, (o, m, a) -> switch (m.getName()) {
                case "getUniqueId" -> id;
                case "getName" -> nome;
                case "getGameMode" -> GameMode.SURVIVAL;
                case "getWorld" -> mundo;
                case "getLocation" -> new Location(mundo, 512, 140, 512);
                case "getInventory" -> inv;
                case "hasPermission", "isSneaking" -> false;
                case "isOnline" -> true;
                case "getOpenInventory" -> vista;
                case "openInventory" -> { tela = (Inventory)a[0]; abertas++; yield vista; }
                case "closeInventory" -> { tela = null; yield null; }
                case "playSound" -> null;
                case "sendActionBar", "sendMessage" -> { aviso = a[0] instanceof Component c ? texto(c) : String.valueOf(a[0]); yield null; }
                case "equals" -> o == a[0];
                case "hashCode" -> id.hashCode();
                case "toString" -> nome;
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }

        Player jogador() { return jogador; }

        void diplomacia(String... args) { plugin.getCommand("diplomacia").getExecutor().onCommand(jogador, plugin.getCommand("diplomacia"), "diplomacia", args); }

        /** Dispara pelo gerenciador de eventos, como um clique de cliente. */
        boolean clique(int slot, ClickType tipo) {
            var e = new InventoryClickEvent(vista, InventoryType.SlotType.CONTAINER, slot, tipo, InventoryAction.PICKUP_ALL, tipo == ClickType.NUMBER_KEY ? 3 : -1);
            Bukkit.getPluginManager().callEvent(e);
            return e.isCancelled();
        }

        void clicar(int slot) {
            exigir(tela != null && tela.getItem(slot) != null, nome + " sem botão " + slot);
            exigir(clique(slot, ClickType.LEFT), "clique não cancelado em " + slot);
        }

        String lore(int slot) {
            ItemStack i = tela.getItem(slot);
            return i == null || i.lore() == null ? "" : String.join("~", i.lore().stream().map(ConfirmacaoHomologacao::texto).toList());
        }

        String item(int slot) {
            ItemStack i = tela == null ? null : tela.getItem(slot);
            return i == null || i.isEmpty() ? "" : i.getItemMeta().hasDisplayName() ? texto(i.getItemMeta().displayName()) : texto(i.effectiveName());
        }
    }

    @Override public void onEnable() { Bukkit.getScheduler().runTaskLater(this, () -> executar(this::iniciar), 20); }

    private void executar(Caso caso) {
        try { caso.rodar(); }
        catch (Throwable e) {
            getLogger().log(java.util.logging.Level.SEVERE, "CONFIRMACAO FAIL", e);
            passos.clear();
            Bukkit.shutdown();
        }
    }

    private static String texto(Component c) { return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c); }
    private void ok(String nome) { getLogger().info("CONFIRMACAO PASS " + nome); }
    private static void exigir(boolean ok, String erro) { if (!ok) throw new IllegalStateException(erro); }
    private void depois(int tiques, Caso c) { passos.add(new Passo(tiques, c)); }
    private void proximo() {
        Passo p = passos.poll();
        if (p != null) Bukkit.getScheduler().runTaskLater(this, () -> { executar(p.caso()); proximo(); }, p.espera());
    }
    private Mundo.Relacao com(Dados.Reino r) { return plugin.diplomacia.relacao(reino, r); }
    private boolean perguntando(Sujeito s) { return s.tela != null && s.tela.getSize() == 27 && s.item(11).equals("O que muda"); }

    private Dados.Reino novoReino(String id, String nome, int x) {
        var r = new Dados.Reino(id, nome);
        r.nivel = 2; r.mundo = mundo.getName(); r.x = x; r.y = 140; r.z = 520;
        r.fundadoEm = r.ultimaProducao = plugin.armazem.agora();
        plugin.armazem.reinos.put(id, r);
        return r;
    }

    private void iniciar() {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        mundo = Bukkit.getWorlds().getFirst();
        plugin.getConfig().set("cidadaos.rotina", "desligada");
        reino = novoReino(ID, "Vila da Sonda", 520);
        vizinho = novoReino("teste-vizinho", "Vizinho", 5000);
        npc = plugin.diplomacia.criarNpc("Teste Npc", Raca.TRITAO, Mundo.Personalidade.MERCADOR, mundo.getName(), 9000, 140, 520);
        dono = new Sujeito("SondaDono", ID);
        membro = new Sujeito("SondaMembro", ID);
        reino.dono = dono.id;
        reino.membros.add(dono.id);
        reino.membros.add(membro.id);
        int rep = plugin.diplomacia.rep(npc, reino);

        // Rei NPC: era aqui que um clique bastava.
        depois(2, () -> { plugin.menus.abrirDiplomacia(dono.jogador, npc); dono.clicar(40); });
        depois(3, () -> {
            exigir(perguntando(dono) && com(npc) == Mundo.Relacao.NEUTRO, "um clique no rei NPC: " + com(npc));
            exigir(dono.lore(11).contains("Reputação com ele: −30") && dono.lore(11).contains("tributo"), "consequências: " + dono.lore(11));
            exigir(dono.item(Confirmacao.CONFIRMAR).equals("Aguarde um instante"), "botão nasceu armado: " + dono.item(Confirmacao.CONFIRMAR));
            for (int i = 0; i < 5; i++) dono.clicar(Confirmacao.CONFIRMAR);
        });
        depois(3, () -> {
            exigir(perguntando(dono) && com(npc) == Mundo.Relacao.NEUTRO && plugin.diplomacia.rep(npc, reino) == rep, "clique duplo confirmou");
            ok("um clique e clique duplo nao declaram guerra");
        });
        depois(22, () -> {
            exigir(dono.item(Confirmacao.CONFIRMAR).equals("Declarar guerra a Teste Npc"), "botão: " + dono.item(Confirmacao.CONFIRMAR));
            for (ClickType t : ClickType.values())
                for (int slot : new int[]{0, 4, 11, 15, Confirmacao.CONFIRMAR, 30})
                    if (t != ClickType.LEFT || slot != Confirmacao.CONFIRMAR) exigir(dono.clique(slot, t), "não cancelou " + t + " em " + slot);
            var arrasto = new InventoryDragEvent(dono.vista, null, new ItemStack(Material.DIAMOND, 2), false, Map.of(1, new ItemStack(Material.DIAMOND)));
            Bukkit.getPluginManager().callEvent(arrasto);
            exigir(arrasto.isCancelled(), "arraste passou");
        });
        depois(3, () -> {
            exigir(perguntando(dono) && com(npc) == Mundo.Relacao.NEUTRO && dono.mochila.isEmpty(), "outro tipo de clique confirmou");
            ok("so o clique esquerdo no botao vale e nenhum icone vira item");
            dono.clicar(Confirmacao.VOLTAR);
        });
        depois(3, () -> {
            exigir(dono.tela != null && dono.tela.getSize() == 54 && com(npc) == Mundo.Relacao.NEUTRO, "voltar");
            ok("voltar nao muda nada");
            dono.clicar(40);
        });
        depois(25, () -> { for (int i = 0; i < 3; i++) dono.clicar(Confirmacao.CONFIRMAR); });
        depois(3, () -> {
            exigir(com(npc) == Mundo.Relacao.GUERRA && plugin.diplomacia.rep(npc, reino) == rep - 30, "guerra: " + com(npc) + " rep " + plugin.diplomacia.rep(npc, reino));
            ok("confirmar declara uma vez so, mesmo com tres cliques");
            // Já em guerra: nem abre a pergunta.
            dono.tela = null;
            dono.diplomacia("guerra", npc.id);
            exigir(dono.tela == null && dono.aviso.contains("já estão em guerra"), "repetida: " + dono.aviso);
        });

        // Comando e membro comum.
        depois(2, () -> {
            membro.diplomacia("guerra", vizinho.id);
            exigir(membro.tela == null && membro.aviso.contains("Só o soberano"), "membro: " + membro.aviso);
            dono.diplomacia("guerra", vizinho.id);
            exigir(perguntando(dono) && com(vizinho) == Mundo.Relacao.NEUTRO, "comando não perguntou");
        });
        // A situação muda enquanto a tela está aberta: outro acordo e perda do trono.
        depois(25, () -> { plugin.armazem.tratado(ID, vizinho.id).relacao = Mundo.Relacao.ALIANCA; dono.clicar(Confirmacao.CONFIRMAR); });
        depois(3, () -> {
            exigir(com(vizinho) == Mundo.Relacao.ALIANCA && dono.tela == null && dono.aviso.contains("Algo mudou"), "situação velha: " + dono.aviso);
            dono.diplomacia("guerra", vizinho.id);
            exigir(dono.lore(11).contains("aliança entre vocês acaba"), "não avisou do fim da aliança: " + dono.lore(11));
        });
        depois(25, () -> { reino.dono = membro.id; dono.clicar(Confirmacao.CONFIRMAR); });
        depois(3, () -> {
            exigir(com(vizinho) == Mundo.Relacao.ALIANCA && dono.aviso.contains("Só o soberano"), "ex-soberano: " + dono.aviso);
            reino.dono = dono.id;
            ok("comando pergunta, e mudanca de relacao ou de soberano impede");
        });

        // Central de diplomacia: romper e depois guerra.
        depois(2, () -> { plugin.diplomaciaGui.abrirAcoes(dono.jogador, vizinho); dono.clicar(11); });
        depois(25, () -> { exigir(perguntando(dono) && com(vizinho) == Mundo.Relacao.ALIANCA, "romper sem perguntar"); dono.clicar(Confirmacao.CONFIRMAR); });
        depois(3, () -> {
            exigir(com(vizinho) == Mundo.Relacao.NEUTRO && dono.tela != null && !perguntando(dono), "romper: " + com(vizinho));
            dono.clicar(15);
        });
        // Fechar no meio da espera desiste, e a espera antiga não arma a tela seguinte.
        depois(10, () -> { exigir(perguntando(dono), "guerra na central"); dono.tela = null; dono.diplomacia("guerra", vizinho.id); });
        depois(13, () -> {
            exigir(dono.item(Confirmacao.CONFIRMAR).equals("Aguarde um instante"), "espera antiga armou a tela nova");
            dono.clicar(Confirmacao.CONFIRMAR);
        });
        depois(12, () -> dono.clicar(Confirmacao.CONFIRMAR));
        depois(3, () -> {
            exigir(com(vizinho) == Mundo.Relacao.GUERRA, "guerra pela central: " + com(vizinho));
            ok("central de diplomacia: romper, desistir e declarar");
            Bukkit.shutdown();
        });
        proximo();
    }
}
