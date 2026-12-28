import br.reinos.ReinosPlugin;
import br.reinos.colonia.*;
import br.reinos.modelo.Dados;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Mundo descartável. Só o jogador é sintético: telas, eventos, baú, comandos e arquivos são do Paper e do Reinos. */
public final class PainelHutsHomologacao extends JavaPlugin {
    private static final String ID = "teste-painel-huts", OUTRO = "teste-painel-vizinho";
    private ReinosPlugin plugin;
    private World mundo;
    private Dados.Reino reino;
    private RegistroHuts registro;
    private Path huts;
    private Sujeito dono, membro, fora;
    private final Queue<Caso> passos = new ArrayDeque<>();

    private interface Caso { void rodar() throws Exception; }

    private final class Sujeito {
        final UUID id;
        final String nome;
        final Inventory mochila = Bukkit.createInventory(null, 36);
        Inventory tela;
        int abertas;
        Block mirado;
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
                case "getInventory" -> (int)a[0] < 54 ? tela : mochila;
                case "getBottomInventory" -> inv;
                case "getPlayer" -> jogador();
                case "convertSlot" -> (int)a[0] < 54 ? a[0] : (int)a[0] - 54;
                case "getType" -> InventoryType.CHEST;
                default -> throw new UnsupportedOperationException(m.getName());
            });
            jogador = (Player)Proxy.newProxyInstance(getClassLoader(), new Class[]{Player.class}, (o, m, a) -> switch (m.getName()) {
                case "getUniqueId" -> id;
                case "getName" -> nome;
                case "getGameMode" -> GameMode.SURVIVAL;
                case "getWorld" -> mundo;
                case "getLocation" -> bloco(0, 0, 0).getLocation();
                case "getInventory" -> inv;
                case "hasPermission", "isSneaking" -> false;
                case "getTargetBlockExact" -> mirado;
                case "isOnline" -> true;
                case "getOpenInventory" -> vista;
                case "openInventory" -> { tela = (Inventory)a[0]; abertas++; yield vista; }
                case "closeInventory" -> { tela = null; yield null; }
                case "sendActionBar", "sendMessage" -> { aviso = a[0] instanceof Component c ? texto(c) : String.valueOf(a[0]); yield null; }
                case "equals" -> o == a[0];
                case "hashCode" -> id.hashCode();
                case "toString" -> nome;
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }

        Player jogador() { return jogador; }

        void reino(String... args) { plugin.getCommand("reino").getExecutor().onCommand(jogador, plugin.getCommand("reino"), "reino", args); }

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
            return i == null || i.lore() == null ? "" : String.join("~", i.lore().stream().map(PainelHutsHomologacao::texto).toList());
        }

        String item(int slot) {
            ItemStack i = tela == null ? null : tela.getItem(slot);
            return i == null || i.isEmpty() ? "" : texto(i.getItemMeta().displayName());
        }
    }

    @Override public void onEnable() { Bukkit.getScheduler().runTaskLater(this, () -> executar(this::iniciar), 20); }

    private void executar(Caso caso) {
        try { caso.rodar(); }
        catch (Throwable e) {
            getLogger().log(java.util.logging.Level.SEVERE, "PAINEL_HUTS FAIL", e);
            passos.clear();
            Bukkit.shutdown();
        }
    }

    private static String texto(Component c) { return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c); }
    private Block bloco(int x, int y, int z) { return mundo.getBlockAt(512 + x, 140 + y, 512 + z); }
    private Inventory bau() { return ((Container)bloco(3, 0, 3).getState()).getInventory(); }
    private void ok(String nome) { getLogger().info("PAINEL_HUTS PASS " + nome); }
    private static void exigir(boolean ok, String erro) { if (!ok) throw new IllegalStateException(erro); }

    /** Tudo que o painel não pode mudar: arquivo, saldo virtual, baú, tesouro e níveis. */
    private String retrato() throws Exception {
        return Files.readString(huts) + reino.estoque + Arrays.toString(bau().getContents()) + reino.tesouro + reino.nivel + registro.doReino(ID);
    }

    private void iniciar() throws Exception {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        mundo = Bukkit.getWorlds().getFirst();
        mundo.getChunkAt(32, 32).addPluginChunkTicket(this);
        plugin.getConfig().set("cidadaos.rotina", "desligada");
        huts = plugin.getDataFolder().toPath().resolve("huts.yml");
        var campo = plugin.huts.getClass().getDeclaredField("registro");
        campo.setAccessible(true);
        registro = (RegistroHuts)campo.get(plugin.huts);
        reino = plugin.armazem.reinos.get(ID);
        boolean segunda = reino != null;
        if (!segunda) {
            reino = novoReino(ID, "Vila da Sonda");
            novoReino(OUTRO, "Vizinho");
        }
        dono = new Sujeito("SondaDono", ID);
        membro = new Sujeito("SondaMembro", ID);
        fora = new Sujeito("SondaFora", null);
        reino.dono = dono.id;
        if (segunda) {
            reinicio();
        } else {
            bloco(3, 0, 3).setType(Material.BARREL);
            bloco(1, 0, 1).setType(Material.LECTERN);
            reino.membros.add(dono.id);
            reino.membros.add(membro.id);
            reino.tesouro = 1250.5;
            reino.bauEstoque = "515,140,515";
            bau().addItem(new ItemStack(Material.OAK_LOG, 40));
            hut("hut-sede", Hut.Tipo.SEDE, 0, 3, List.of(), List.of());
            hut("hut-lenhador", Hut.Tipo.LENHADOR, 1, 2, List.of(0), List.of());
            registro.registrar(new Hut("hut-armazem", ID, mundo.getName(), Hut.Tipo.ARMAZEM, 513, 140, 513, 1,
                Area.entre(512, 139, 512, 516, 145, 516), List.of(), List.of()));
            for (int i = 3; i < 33; i++) hut("hut-casa-" + i, Hut.Tipo.RESIDENCIA, i, 1 + i % 5, List.of(), List.of());
            ArquivoHuts.salvar(huts, registro);
            primeira();
        }
        Bukkit.getScheduler().runTaskTimer(this, () -> { if (!passos.isEmpty()) executar(passos.remove()); }, 2, 3);
    }

    private Dados.Reino novoReino(String id, String nome) {
        var r = new Dados.Reino(id, nome);
        r.nivel = 2;
        r.mundo = mundo.getName();
        r.x = id.equals(ID) ? 520 : 5000; r.y = 140; r.z = 520;
        r.ultimaProducao = plugin.armazem.agora();
        plugin.armazem.reinos.put(id, r);
        return r;
    }

    private void hut(String id, Hut.Tipo tipo, int i, int nivel, List<Integer> equipe, List<String> baus) {
        int x = 700 + i * 4;
        registro.registrar(new Hut(id, ID, mundo.getName(), tipo, x, 64, 520, nivel, Area.entre(x, 64, 520, x + 2, 70, 522), equipe, baus));
    }

    private void cidadao(int indice, String nome, String oficio) {
        mundo.spawn(bloco(6 + indice, 1, 6).getLocation(), org.bukkit.entity.Villager.class, v -> {
            v.setAI(false);
            v.setGravity(false);
            v.customName(Component.text(nome));
            var pdc = v.getPersistentDataContainer();
            pdc.set(new NamespacedKey(plugin, "reino"), org.bukkit.persistence.PersistentDataType.STRING, ID);
            pdc.set(new NamespacedKey(plugin, "papel"), org.bukkit.persistence.PersistentDataType.STRING, "cidadao");
            pdc.set(plugin.vida.kIndice, org.bukkit.persistence.PersistentDataType.INTEGER, indice);
            pdc.set(new NamespacedKey(plugin, "profissao"), org.bukkit.persistence.PersistentDataType.STRING, oficio);
        });
    }

    private void primeira() {
        passos.add(() -> {
            dono.reino("hut", "painel");
            exigir(dono.tela == null && dono.aviso.contains("desligado"), "piloto deveria nascer desligado: " + dono.aviso);
            plugin.getConfig().set(PainelHuts.CHAVE, true);
            fora.reino("hut", "painel");
            exigir(fora.tela == null && fora.aviso.contains("reino"), "visitante abriu o painel");
            ok("desligado por padrao e fechado para visitante");
            dono.reino("hut", "painel");
            membro.reino("hut", "painel");
            exigir(dono.item(1).contains("Nível 2 · Vila") && dono.item(3).equals("População: 6")
                && dono.item(5).contains("1250,50") && dono.item(7).equals("Construções: 33"),
                "indicadores: " + dono.item(1) + "|" + dono.item(3) + "|" + dono.item(5) + "|" + dono.item(7));
            exigir(membro.item(7).equals(dono.item(7)), "membro vê outra contagem");
            exigir(dono.item(18).startsWith("Sede") && !dono.item(44).isEmpty() && dono.item(48).isEmpty() && !dono.item(50).isEmpty(), "página 1");
            despejar("lista", dono.tela);
            ok("indicadores para soberano e membro");
        });
        passos.add(() -> {
            String antes = retrato();
            ItemStack icone = dono.tela.getItem(18).clone();
            for (ClickType tipo : ClickType.values())
                for (int slot : new int[]{0, 5, 18, 53, 60}) {
                    if (tipo == ClickType.LEFT || tipo == ClickType.RIGHT) { if (slot != 0 && slot != 5 && slot != 60) continue; }
                    exigir(dono.clique(slot, tipo), "não cancelou " + tipo + " no slot " + slot);
                }
            for (Set<Integer> slots : List.of(Set.of(0, 1, 18), Set.of(60, 61))) {
                Map<Integer, ItemStack> novos = new HashMap<>();
                for (int s : slots) novos.put(s, new ItemStack(Material.DIAMOND));
                var arrasto = new InventoryDragEvent(dono.vista, null, new ItemStack(Material.DIAMOND, 3), false, novos);
                Bukkit.getPluginManager().callEvent(arrasto);
                exigir(arrasto.isCancelled(), "arraste passou");
            }
            exigir(icone.equals(dono.tela.getItem(18)) && dono.mochila.isEmpty() && antes.equals(retrato()), "clique mudou algo");
            ok("todo tipo de clique e arraste cancelado, sem item no jogador");
        });
        // Cinco cliques no mesmo tique abrem uma tela só.
        passos.add(() -> { dono.abertas = 0; for (int i = 0; i < 5; i++) dono.clicar(50); });
        passos.add(() -> {
            exigir(dono.abertas == 1 && dono.item(49).equals("Página 2 de 2") && dono.item(50).isEmpty(), "clique repetido: " + dono.abertas + " " + dono.item(49));
            dono.clicar(14);
        });
        passos.add(() -> { exigir(dono.item(18).startsWith("Lenhador") && dono.item(19).isEmpty(), "filtro"); dono.clicar(18); });
        passos.add(() -> {
            exigir(dono.item(13).equals("Lenhador · Nível 2 de 5") && dono.item(38).equals("Equipe: 1") && dono.item(40).equals("Em ordem") && dono.item(1).isEmpty(), "detalhe: " + dono.item(40));
            exigir(dono.lore(20).equals("5% menos tempo de corte") && dono.lore(24).equals("10% menos tempo de corte") && dono.item(22).isEmpty(), "benefícios: " + dono.lore(20) + "|" + dono.lore(24));
            exigir(dono.item(29).equals("Exige reino no nível 3") && dono.item(31).equals("Custa 32 de madeira") && dono.lore(31).equals("No estoque: 40")
                && dono.lore(33).equals("Falta o reino chegar ao nível 3"), "requisitos: " + dono.lore(33));
            ok("clique repetido, paginas, filtro e detalhe");
            // Outra tela muda a construção enquanto esta está aberta.
            plugin.huts.comando(dono.jogador, new String[]{"hut", "melhorar", "hut-lenhador"});
            exigir(dono.aviso.contains("recusada"), "nível do reino deveria impedir: " + dono.aviso);
            plugin.huts.comando(dono.jogador, new String[]{"hut", "remover", "hut-lenhador", "0"});
            dono.clicar(40);
        });
        passos.add(() -> {
            exigir(dono.item(38).equals("Equipe: 0") && dono.item(40).contains("Falta escolher"), "detalhe não releu: " + dono.item(38));
            plugin.huts.comando(dono.jogador, new String[]{"hut", "apagar", "hut-lenhador"});
            dono.clicar(40);
        });
        passos.add(() -> {
            exigir(dono.aviso.contains("não existe mais") && dono.item(7).equals("Construções: 32"), "construção apagada: " + dono.aviso + " " + dono.item(7));
            ok("mudanca e remocao concorrentes");
            // Membro perde o vínculo com a tela aberta.
            plugin.armazem.jogadores.get(membro.id).reino = OUTRO;
            membro.clicar(18);
        });
        passos.add(() -> {
            exigir(membro.tela == null, "ex-membro continuou navegando");
            plugin.armazem.jogadores.get(membro.id).reino = ID;
            membro.reino("hut", "painel");
            plugin.painelHuts.fechar(List.of(dono.jogador, membro.jogador, fora.jogador));
            exigir(dono.tela == null && membro.tela == null, "tela aberta ao desligar o plugin");
            ok("saida do reino e desligamento fecham a tela");
        });
        // Armazém e melhoria de verdade: baú vinculado, custo do contrato e confirmação pelo serviço do Miguel.
        passos.add(() -> {
            dono.mirado = bloco(3, 0, 3);
            plugin.huts.comando(dono.jogador, new String[]{"hut", "bau", "hut-armazem"});
            reino.nivel = 3;
            dono.reino("hut", "painel");
            dono.clicar(15);
        });
        passos.add(() -> dono.clicar(18));
        passos.add(() -> {
            exigir(dono.item(22).equals("Espaços livres: 26 de 27") && dono.lore(22).equals("Baús ao alcance: 1~Anexos: 0 de 0"), "capacidade: " + dono.item(22) + dono.lore(22));
            exigir(dono.lore(24).equals("Até 1 baú em anexo") && dono.item(31).equals("Custa 16 de madeira") && dono.item(33).equals("Pronta para melhorar"), "melhoria: " + dono.item(33));
            String antes = retrato();
            for (int slot : new int[]{20, 22, 24, 29, 31, 33, 38, 42}) dono.clicar(slot);
            exigir(antes.equals(retrato()), "o painel cobrou ou melhorou");
            despejar("armazem", dono.tela);
            ok("beneficios, capacidade, requisitos e custo, sem cobrar");
        });
        passos.add(() -> {
            plugin.huts.comando(dono.jogador, new String[]{"hut", "melhorar", "hut-armazem"});
            dono.clicar(40);
        });
        passos.add(() -> {
            exigir(dono.item(13).equals("Armazém · Nível 2 de 5") && dono.lore(20).equals("Até 1 baú em anexo") && dono.lore(22).endsWith("Anexos: 0 de 1"), "após melhorar: " + dono.item(13));
            exigir(dono.lore(31).equals("No estoque: 24") && dono.lore(33).equals("Falta madeira: 8"), "custo relido: " + dono.lore(31) + dono.lore(33));
            exigir(modelo(13) == null, "arte sem pack entregue");
            // Simula o cliente com o pack deste JAR. Sem a arte dentro dele, ficam os itens do jogo.
            plugin.getConfig().set("renaissance.ativo", "sim");
            dono.clicar(40);
        });
        passos.add(() -> {
            boolean arte = temArte();
            exigir(arte ? "reinos:interface/bau".equals(modelo(13)) : modelo(13) == null, "modelo: " + modelo(13));
            getLogger().info("PAINEL_HUTS ARTE no jar=" + arte + " modelo=" + modelo(13));
            plugin.getConfig().set("renaissance.ativo", "auto");
            reino.nivel = 2;
            ok("melhoria pelo servico relida e arte so com o pack certo");
        });
        // Cidadãos e residências: três moradores de verdade, um deles com posto.
        passos.add(() -> {
            for (int i = 0; i < 3; i++) cidadao(i, new String[]{"Bruna · Lenhador", "Caio · Fazendeiro", "Davi · Minerador"}[i], new String[]{"LENHADOR", "FAZENDEIRO", "MINERADOR"}[i]);
            hut("hut-posto", Hut.Tipo.LENHADOR, 40, 2, List.of(0), List.of());
            membro.reino("hut", "painel");
            membro.clicar(3);
        });
        passos.add(() -> {
            exigir(membro.item(4).equals("Na vila agora: 3") && membro.item(9).equals("Bruna") && membro.item(11).equals("Davi") && membro.item(12).isEmpty(),
                "cidadãos: " + membro.item(4) + "|" + membro.item(9) + "|" + membro.item(11) + "|" + membro.item(12));
            exigir(membro.lore(9).equals("Ofício: Lenhador~Posto: Lenhador · Nível 2~Número 0. Clique para ver o posto."), "posto: " + membro.lore(9));
            exigir(membro.lore(10).contains("Sem posto fixo") && membro.lore(11).startsWith("Ofício: Minerador"), "sem posto: " + membro.lore(10) + "|" + membro.lore(11));
            despejar("cidadaos", membro.tela);
            membro.clicar(9);
        });
        passos.add(() -> {
            exigir(membro.item(13).equals("Lenhador · Nível 2 de 5") && membro.lore(38).equals("Cidadãos: Bruna"), "posto aberto: " + membro.item(13) + membro.lore(38));
            membro.clicar(45);
        });
        passos.add(() -> membro.clicar(3));
        passos.add(() -> membro.clicar(47));
        passos.add(() -> {
            exigir(membro.item(11).startsWith("Camas prontas: ") && membro.item(13).equals("Moradores: 3 de 6") && membro.item(15).equals("Residências registradas: 30"),
                "residências: " + membro.item(11) + "|" + membro.item(13) + "|" + membro.item(15));
            String antes = retrato();
            for (int slot : new int[]{11, 13}) membro.clicar(slot);
            exigir(antes.equals(retrato()), "a tela de residências mudou algo");
            despejar("residencias", membro.tela);
            plugin.vida.entidades(reino, "cidadao").forEach(org.bukkit.entity.Entity::remove);
            registro.apagar("hut-posto");
            ok("cidadaos com posto e residencias, so consulta");
        });
        passos.add(() -> { membro.reino("hut", "painel"); membro.clicar(46); });
        passos.add(() -> {
            exigir(membro.item(9).contains("•") && membro.item(20).isEmpty() && membro.item(24).isEmpty(), "estoque do membro: " + membro.item(9) + membro.item(20));
            membro.tela = null;
            ok("atalho do estoque abre sem botoes de soberano para o membro");
        });
        passos.add(() -> {
            plugin.armazem.salvar();
            Files.writeString(getDataFolder().toPath().getParent().resolve("retrato-painel.txt"), registro.doReino(ID).toString());
            Bukkit.shutdown();
        });
    }

    private String modelo(int slot) {
        var chave = dono.tela.getItem(slot).getData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL);
        return chave == null || chave.namespace().equals("minecraft") ? null : chave.asString();
    }

    private boolean temArte() throws Exception {
        try (var zip = new java.util.zip.ZipInputStream(plugin.getResource("REINOS-pack.zip"))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) if (e.getName().equals("assets/reinos/items/interface/coroa.json")) return true;
            return false;
        }
    }

    private void reinicio() {
        passos.add(() -> {
            String antes = Files.readString(getDataFolder().toPath().getParent().resolve("retrato-painel.txt"));
            exigir(registro.doReino(ID).toString().equals(antes), "huts mudaram no reinício");
            plugin.getConfig().set(PainelHuts.CHAVE, true);
            membro.reino("hut", "painel");
            exigir(membro.item(7).equals("Construções: 32") && membro.item(5).contains("1250,50"), "indicadores após reinício: " + membro.item(7) + membro.item(5));
            ok("reinicio preserva construcoes e indicadores");
            Bukkit.shutdown();
        });
    }

    /** Conteúdo real da tela, usado para desenhar a prévia sem cliente. */
    private void despejar(String nome, Inventory tela) {
        for (int i = 0; i < tela.getSize(); i++) {
            ItemStack item = tela.getItem(i);
            if (item == null || item.isEmpty()) continue;
            List<String> lore = item.lore() == null ? List.of() : item.lore().stream().map(PainelHutsHomologacao::texto).toList();
            getLogger().info("TELA|" + nome + "|" + i + "|" + item.getType() + "|" + item.getAmount() + "|" + texto(item.getItemMeta().displayName()) + "|" + String.join("~", lore));
        }
    }
}
