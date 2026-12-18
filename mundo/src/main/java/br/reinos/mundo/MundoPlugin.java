package br.reinos.mundo;

import com.google.gson.JsonObject;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class MundoPlugin extends JavaPlugin {
    public static final String NS = "reinos_mundo";
    public Catalogo catalogo;
    public Itens itens;
    public Criaturas criaturas;
    public Magia magia;
    public Moveis moveis;
    public EventosMundo eventos;
    public PackMundo pack;
    public Blocos blocos;
    public Spawn spawn;
    public BauInicial bau;
    private Object combateReinos;
    private Method podeReinos;

    @Override
    public void onLoad() {
        saveDefaultConfig();
        catalogo = new Catalogo(this);
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String mundo, String id) { return new Gerador(this); }

    @Override
    public void onEnable() {
        itens = new Itens(this);
        criaturas = new Criaturas(this);
        magia = new Magia(this);
        moveis = new Moveis(this);
        eventos = new EventosMundo(this);
        pack = new PackMundo(this);
        blocos = new Blocos(this);
        spawn = new Spawn(this);
        bau = new BauInicial(this);
        var pm = getServer().getPluginManager();
        for (var l : List.of(itens, criaturas, magia, moveis, eventos, pack, blocos, spawn, bau)) pm.registerEvents(l, this);
        itens.registrarReceitas();
        var sch = getServer().getScheduler();
        sch.runTaskTimer(this, criaturas::tique, 1, 1);
        sch.runTaskTimer(this, magia::regenerar, 10, 10);
        sch.runTaskTimer(this, moveis::runas, 5, 5);
        sch.runTaskTimer(this, moveis::crescer, 100, 200);
        sch.runTaskTimer(this, eventos::verificar, 100, 100);
        sch.runTaskTimer(this, blocos::varrer, 100, 100);
        // depois que todos os plugins (inclusive o REINOS) e mundos carregaram
        sch.runTask(this, () -> {
            pack.iniciar();
            criaturas.varrerMundos();
            moveis.varrerMundos();
            blocos.varrerMundos();
            ligarReinos();
            spawn.iniciar();
        });
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, ev -> {
            ev.registrar().register("mundo", "Comandos do REINOS Mundo", List.of("rm"), new Comando());
            ev.registrar().register("spawn", "Volta ao spawn protegido", List.of(), spawn.new ComandoSpawn());
        });
        getLogger().info("REINOS Mundo: " + catalogo.biomas.size() + " biomas, " + catalogo.criaturas.size() + " criaturas, "
                + catalogo.itens.size() + " itens, " + itens.totalReceitas() + " receitas");
    }

    @Override
    public void onDisable() {
        if (criaturas != null) criaturas.desligar();
        if (eventos != null) eventos.desligar();
        if (pack != null) pack.parar();
    }

    private void ligarReinos() {
        try {
            Plugin r = getServer().getPluginManager().getPlugin("Reinos");
            if (r == null || !r.isEnabled()) return;
            combateReinos = r.getClass().getField("combate").get(r);
            podeReinos = combateReinos.getClass().getMethod("pode", Player.class, LivingEntity.class);
            getLogger().info("Regras de PvP do REINOS valem também para magias e armas do Mundo.");
        } catch (ReflectiveOperationException | RuntimeException e) {
            combateReinos = null;
        }
    }

    /** Pode o jogador ferir esse alvo? Usa as regras de combate do REINOS quando ele está instalado. */
    public boolean pode(Player a, LivingEntity b) {
        if (a == b) return false;
        if (b instanceof Player pb) {
            if (!a.getWorld().getPVP() || pb.getGameMode() == GameMode.CREATIVE || pb.getGameMode() == GameMode.SPECTATOR) return false;
        }
        if (podeReinos != null) {
            try { return (Boolean) podeReinos.invoke(combateReinos, a, b); } catch (ReflectiveOperationException | RuntimeException e) { return true; }
        }
        return true;
    }

    // ------------------------------------------------------------ /mundo
    final class Comando implements BasicCommand {
        @Override
        public void execute(CommandSourceStack src, String[] a) {
            CommandSender s = src.getSender();
            String sub = a.length == 0 ? "ajuda" : a[0].toLowerCase(Locale.ROOT);
            boolean adm = s.hasPermission("reinos.mundo.admin") || s.isOp();
            switch (sub) {
                case "mana" -> { if (s instanceof Player pl) { pl.sendMessage(Component.text("Mana: " + (int) magia.mana(pl) + "/" + (int) magia.max(), NamedTextColor.AQUA)); } }
                case "pack" -> { if (s instanceof Player pl) s.sendMessage(Component.text(pack.enviar(pl) ? "Pack enviado." : "Pack indisponível.", NamedTextColor.YELLOW)); }
                case "guia" -> guia(s);
                case "creditos" -> creditos(s);
                case "verificar" -> verificar(s);
                case "spawn" -> spawn.comandoAdmin(s, a, adm);
                case "dar" -> {
                    if (!adm) { negar(s); return; }
                    if (a.length < 2 || !catalogo.itens.containsKey(a[1])) { s.sendMessage(Component.text("Uso: /mundo dar <item> [quantidade] [jogador]", NamedTextColor.RED)); return; }
                    int q = a.length > 2 ? Integer.parseInt(a[2]) : 1;
                    Player alvo = a.length > 3 ? Bukkit.getPlayerExact(a[3]) : s instanceof Player pl ? pl : null;
                    if (alvo == null) { s.sendMessage(Component.text("Jogador não encontrado.", NamedTextColor.RED)); return; }
                    alvo.getInventory().addItem(itens.criar(a[1], q)).values().forEach(x -> alvo.getWorld().dropItem(alvo.getLocation(), x));
                    s.sendMessage(Component.text("Dado: " + q + "x " + a[1] + " para " + alvo.getName(), NamedTextColor.GREEN));
                }
                case "itens" -> {
                    if (!adm) { negar(s); return; }
                    if (!(s instanceof Player pl)) return;
                    String filtro = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "1";
                    List<String> lista = new ArrayList<>();
                    String rotulo;
                    int pag = 1;
                    if (filtro.equals("blocos") || filtro.equals("bloco")) {
                        for (var e : catalogo.itens.entrySet()) if ("bloco".equals(Catalogo.txt(e.getValue(), "tipo", ""))) lista.add(e.getKey());
                        rotulo = "Blocos (" + lista.size() + ")";
                    } else if (filtro.equals("moveis") || filtro.equals("movel") || filtro.equals("decoracao")) {
                        for (var e : catalogo.itens.entrySet()) if ("movel".equals(Catalogo.txt(e.getValue(), "tipo", ""))) lista.add(e.getKey());
                        rotulo = "Móveis (" + lista.size() + ")";
                    } else {
                        lista.addAll(catalogo.itens.keySet());
                        try { pag = Math.max(1, Integer.parseInt(filtro)); } catch (NumberFormatException ignored) { pag = 1; }
                        int paginas = Math.max(1, (lista.size() + 53) / 54);
                        pag = Math.min(pag, paginas);
                        rotulo = "itens " + pag + "/" + paginas;
                    }
                    int ini = (pag - 1) * 54;
                    int fim = Math.min(lista.size(), ini + 54);
                    Inventory inv = Bukkit.createInventory(null, 54, Component.text("REINOS Mundo · " + rotulo));
                    for (int i = ini; i < fim; i++) inv.addItem(itens.criar(lista.get(i), 1));
                    pl.openInventory(inv);
                }
                case "invocar" -> {
                    if (!adm) { negar(s); return; }
                    if (a.length < 2 || !catalogo.criaturas.containsKey(a[1])) { s.sendMessage(Component.text("Uso: /mundo invocar <criatura> [x y z mundo]", NamedTextColor.RED)); return; }
                    Location l;
                    if (a.length >= 5) l = new Location(a.length > 5 ? Bukkit.getWorld(a[5]) : Bukkit.getWorlds().get(0), Double.parseDouble(a[2]), Double.parseDouble(a[3]), Double.parseDouble(a[4]));
                    else if (s instanceof Player pl) l = pl.getLocation().add(pl.getLocation().getDirection().setY(0).normalize().multiply(3));
                    else { s.sendMessage(Component.text("Informe x y z.", NamedTextColor.RED)); return; }
                    LivingEntity e = criaturas.invocar(a[1], l);
                    s.sendMessage(Component.text("Invocado: " + a[1] + " (" + e.getUniqueId() + ")", NamedTextColor.GREEN));
                }
                case "evento" -> {
                    if (!adm) { negar(s); return; }
                    World w = s instanceof Player pl ? pl.getWorld() : Bukkit.getWorlds().get(0);
                    String ev = a.length > 1 ? a[1] : "";
                    switch (ev) {
                        case "lua" -> eventos.iniciar(w, EventosMundo.Evento.LUA_DE_SANGUE);
                        case "estrelas" -> eventos.iniciar(w, EventosMundo.Evento.CHUVA_DE_ESTRELAS);
                        case "parar" -> eventos.terminar(w);
                        default -> { s.sendMessage(Component.text("Uso: /mundo evento <lua|estrelas|parar>", NamedTextColor.RED)); return; }
                    }
                    s.sendMessage(Component.text("Evento: " + eventos.evento(w), NamedTextColor.GREEN));
                }
                default -> ajuda(s, adm);
            }
        }

        @Override
        public Collection<String> suggest(CommandSourceStack src, String[] a) {
            List<String> op = new ArrayList<>();
            if (a.length <= 1) op.addAll(List.of("ajuda", "guia", "creditos", "mana", "pack", "spawn", "verificar", "dar", "itens", "invocar", "evento"));
            else if (a.length == 2 && a[0].equals("dar")) op.addAll(catalogo.itens.keySet());
            else if (a.length == 2 && a[0].equals("itens")) op.addAll(List.of("1", "2", "blocos", "moveis"));
            else if (a.length == 2 && a[0].equals("invocar")) op.addAll(catalogo.criaturas.keySet());
            else if (a.length == 2 && a[0].equals("spawn")) op.addAll(List.of("info", "reconstruir", "aqui"));
            else if (a.length == 2 && a[0].equals("evento")) op.addAll(List.of("lua", "estrelas", "parar"));
            String ult = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
            return op.stream().filter(x -> x.startsWith(ult)).toList();
        }

        @Override
        public boolean canUse(CommandSender s) { return true; }
    }

    private static void negar(CommandSender s) { s.sendMessage(Component.text("Só administradores.", NamedTextColor.RED)); }

    private void ajuda(CommandSender s, boolean adm) {
        s.sendMessage(Component.text("REINOS Mundo", NamedTextColor.GOLD));
        s.sendMessage(Component.text("/mundo guia · o que existe e onde achar  ·  /spawn  ·  /mundo spawn  ·  /mundo mana  ·  /mundo pack  ·  /mundo creditos", NamedTextColor.YELLOW));
        if (adm) s.sendMessage(Component.text("/mundo dar|itens|invocar|evento|verificar", NamedTextColor.GRAY));
    }

    private void guia(CommandSender s) {
        s.sendMessage(Component.text("— Biomas das raças —", NamedTextColor.GOLD));
        for (JsonObject b : catalogo.biomas.values())
            s.sendMessage(Component.text("• " + Catalogo.txt(b, "nome", "") + " (" + Catalogo.txt(b, "raca", "") + ")", NamedTextColor.YELLOW));
        s.sendMessage(Component.text("— Criaturas —", NamedTextColor.GOLD));
        s.sendMessage(Component.text(catalogo.criaturas.values().stream().map(c -> Catalogo.txt(c, "nome", "")).collect(Collectors.joining(", ")), NamedTextColor.YELLOW));
        s.sendMessage(Component.text("Montarias: Javali (cenoura), Grifo (bacalhau), Lobo Gigante (osso). Ofereça até domar e clique para montar.", NamedTextColor.GRAY));
        s.sendMessage(Component.text("Magia gasta mana (barra azul). Varinhas, cajados e grimórios têm receita no livro de receitas.", NamedTextColor.GRAY));
        s.sendMessage(Component.text("Sementes de tomate, milho e uva saem do mato. Plante em terra arada e clique para colher.", NamedTextColor.GRAY));
        s.sendMessage(Component.text("Rei Lich: 4 Fragmentos de Filactério em terra das almas, à noite, nas Terras das Criptas.", NamedTextColor.GRAY));
    }

    private void creditos(CommandSender s) {
        s.sendMessage(Component.text("REINOS Mundo — créditos", NamedTextColor.GOLD));
        if (catalogo.creditos.isEmpty()) s.sendMessage(Component.text("Todos os modelos atuais foram feitos para o REINOS Mundo.", NamedTextColor.GRAY));
        for (JsonObject c : catalogo.creditos)
            s.sendMessage(Component.text("• " + Catalogo.txt(c, "nome", "") + " — " + Catalogo.txt(c, "autor", "") + " (" + Catalogo.txt(c, "licenca", "") + ")", NamedTextColor.YELLOW)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(Catalogo.txt(c, "url", "https://sketchfab.com"))));
    }

    private void verificar(CommandSender s) {
        int ok = 0, total = 0;
        List<String> falhas = new ArrayList<>();
        for (String b : catalogo.biomas.keySet()) { total++; if (Gerador.bioma(NS + ":" + b) != null) ok++; else falhas.add("bioma " + b); }
        total++; if (itens.totalReceitas() == catalogo.receitas.size()) ok++; else falhas.add("receitas " + itens.totalReceitas() + "/" + catalogo.receitas.size());
        total++; if (pack.sha1() != null && !pack.sha1().isBlank()) ok++; else falhas.add("pack");
        for (String it : catalogo.itens.keySet()) { total++; try { if (it.equals(itens.id(itens.criar(it, 1)))) ok++; else falhas.add("item " + it); } catch (RuntimeException e) { falhas.add("item " + it + ": " + e.getMessage()); } }
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL)
            s.sendMessage(Component.text("Mundo " + w.getName() + ": gerador " + (w.getGenerator() instanceof Gerador ? "REINOS Mundo" : "vanilla (biomas de raça não aparecem)"), NamedTextColor.GRAY));
        s.sendMessage(Component.text("Pack: " + pack.modo() + " · " + pack.tamanhoKb() + " KB · SHA-1 " + pack.sha1(), NamedTextColor.GRAY));
        s.sendMessage(Component.text("Blocos novos: " + blocos.total() + " (" + blocos.registrados() + " colocados) · criaturas com ossos: " + catalogo.criaturas.values().stream().filter(c -> c.has("ossos")).count(), NamedTextColor.GRAY));
        s.sendMessage(Component.text("Spawn: " + (spawn.construido() ? "praça construída" : "sem praça") + " · protegido " + spawn.raioProtecao() + " · reinos a " + spawn.raioSemReino() + "+", NamedTextColor.GRAY));
        s.sendMessage(Component.text("Criaturas ativas: " + criaturas.vivos() + " · plantações carregadas: " + moveis.plantacoes(), NamedTextColor.GRAY));
        s.sendMessage(Component.text("REINOS Mundo verificar: " + ok + "/" + total + (falhas.isEmpty() ? "" : " · falhas: " + falhas), falhas.isEmpty() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }
}
