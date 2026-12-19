/*
 * Decompiled with CFR 0.152.
 */
package br.reinos;

import br.reinos.Comandos;
import br.reinos.dados.Armazem;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Construtor;
import br.reinos.servico.Fronteiras;
import br.reinos.servico.Salao;
import br.reinos.servico.Corpos;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Habilidades;
import br.reinos.servico.Intrigas;
import br.reinos.servico.Provador;
import br.reinos.servico.Racas;
import br.reinos.servico.Reinos;
import br.reinos.servico.ServidorPack;
import br.reinos.servico.Skins;
import br.reinos.servico.Trabalho;
import br.reinos.servico.Vida;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Container;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class ReinosPlugin
        extends JavaPlugin
        implements Listener {
    public Armazem armazem;
    public Reinos reinos;
    public br.reinos.servico.Painel painel;
    public br.reinos.servico.Casa casa;
    public br.reinos.servico.BordaReino borda;
    public br.reinos.servico.Perfil perfil;
    public Racas racas;
    public Skins skins;
    public Habilidades habilidades;
    public Menus menus;
    public Diplomacia diplomacia;
    public Vida vida;
    public Intrigas intrigas;
    public ServidorPack servidorPack;
    public Corpos corpos;
    public Provador provador;
    public Construtor construtor;
    public br.reinos.servico.PreviaBase previaBase;
    public Trabalho trabalho;
    public Salao salao;
    public br.reinos.servico.Aventura aventura;
    public br.reinos.servico.ArvoreService arvore;
    public br.reinos.servico.Poderes poderes;
    public br.reinos.servico.Combate combate;
    public br.reinos.servico.Duelos duelos;
    public br.reinos.servico.MateriaisObras materiais;
    public br.reinos.servico.ArmasRaciais armas;
    public br.reinos.servico.PassivasArmas passivasArmas;
    public br.reinos.servico.TritaoBlocos tritaoBlocos;
    public br.reinos.servico.FormaMorcego morcego;
    public br.reinos.servico.ItensSistemas itensSistemas;
    public br.reinos.servico.Sangue sangue;
    public br.reinos.servico.RiosSangue riosSangue;
    public br.reinos.servico.Defesas defesas;
    public br.reinos.servico.Invocacoes invocacoes;
    public br.reinos.servico.VooFada vooFada;

    public br.reinos.servico.Eventos eventos;
    public br.reinos.servico.Rotina rotina;
    public br.reinos.servico.MercadorVila mercadorVila;
    public br.reinos.servico.FazendaCidadao fazendas;
    public br.reinos.servico.ClimaLocal climaLocal;
    public br.reinos.servico.DiplomaciaGui diplomaciaGui;
    public br.reinos.servico.EstoqueBau estoqueBau;
    public br.reinos.servico.GuardasVila guardas;
    public br.reinos.servico.Estacoes estacoes;
    public br.reinos.servico.PostosAvancados postos;
    public br.reinos.servico.Monumentos monumentos;
    public br.reinos.servico.ChefesMundiais chefes;
    public br.reinos.servico.Runas runas;
    public br.reinos.servico.ContratosTorneio contratos;
    public br.reinos.servico.Masmorras masmorras;
    public br.reinos.servico.Reliquias reliquias;
    public br.reinos.servico.MaestriaForja maestriaForja;
    public br.reinos.servico.Bestiario bestiario;
    public br.reinos.servico.EventosMundo eventosMundo;
    public br.reinos.servico.CasamentoBuffs casamentoBuffs;
    public br.reinos.servico.Pets pets;
    public br.reinos.servico.CacaTesouro cacaTesouro;
    public br.reinos.servico.LojaBau lojaBau;
    public br.reinos.servico.Senado senado;
    public br.reinos.servico.Cerco cerco;
    public br.reinos.servico.TorneioPesca torneioPesca;
    public br.reinos.servico.Lockpick lockpick;
    public br.reinos.servico.MadeiraSubmersa madeiraSubmersa;
    public br.reinos.servico.NecessidadesVila necessidades;
    public br.reinos.servico.PortasRaciais portasRaciais;
    public br.reinos.servico.Evolucao evolucao;
    public br.reinos.servico.Exposicao exposicao;
    public br.reinos.servico.PixQr pixQr;
    public br.reinos.servico.Utilidades utilidades;
    public final Set<UUID> aguardandoPack = ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        try {
            br.reinos.dados.Migracao.preparar(this.getDataFolder());
            br.reinos.dados.Migracao.prepararCultivosCidadaos(this.getDataFolder());
            br.reinos.dados.Migracao.prepararSangueDefesas(this.getDataFolder());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Backup da migração falhou; os dados não serão alterados.", e);
        }
        this.saveDefaultConfig();
        if (this.getConfig().getString("versao-config", "").isBlank()) {
            this.getConfig().set("origem.fases-liberadas", java.util.List.of(1, 2));
        }
        this.getConfig().set("versao-config", "0.5.0");
        this.getConfig().options().copyDefaults(true);
        this.saveConfig();
        this.armazem = new Armazem(this.getDataFolder(), this.getLogger());
        this.armazem.coroasIniciais = Math.max(0.0, this.getConfig().getDouble("economia.coroas-iniciais", 300.0));
        this.armazem.carregar();
        int bonus = this.armazem.concederCoroasIniciaisPendentes();
        if (bonus > 0) {
            this.getLogger().info("REINOS: +" + (long) this.armazem.coroasIniciais + " coroas iniciais concedidas para "
                    + bonus + " jogador(es) existentes.");
        }
        this.reinos = new Reinos(this.armazem);
        this.reinos.umaRacaPorReino = this.getConfig().getBoolean("reinos.uma-raca-por-reino", true);
        this.diplomacia = new Diplomacia(this.armazem, new Random());
        this.diplomacia.protecaoNovatoDias = this.getConfig().getDouble("diplomacia.protecao-novato-dias", 3.0);
        this.vida = new Vida(this);
        this.intrigas = new Intrigas(this.armazem, this.diplomacia, new Random());
        this.intrigas.pr = this.reinos;
        this.corpos = new Corpos(this);
        this.provador = new Provador(this);
        this.servidorPack = new ServidorPack(this);
        this.servidorPack.iniciar();
        this.construtor = new Construtor(this);
        this.materiais = new br.reinos.servico.MateriaisObras(this);
        this.evolucao = new br.reinos.servico.Evolucao(this);
        Bukkit.getScheduler().runTaskTimer(this, this.materiais::tique, 100L, 100L);
        this.trabalho = new Trabalho(this);
        this.previaBase = new br.reinos.servico.PreviaBase(this);
        this.racas = new Racas(this);
        this.exposicao = new br.reinos.servico.Exposicao(this);
        this.skins = new Skins(this);
        this.habilidades = new Habilidades(this);
        this.menus = new Menus(this);
        this.salao = new Salao(this);
        this.combate = new br.reinos.servico.Combate(this);
        Bukkit.getPluginManager().registerEvents(new br.reinos.servico.RegrasPvp(this), this);
        Bukkit.getPluginManager().registerEvents(new br.reinos.servico.ProtecaoTerritorio(this), this);
        this.aventura = new br.reinos.servico.Aventura(this);
        this.arvore = new br.reinos.servico.ArvoreService(this);
        this.arvore.iniciar();
        this.poderes = new br.reinos.servico.Poderes(this);
        this.itensSistemas = new br.reinos.servico.ItensSistemas(this);
        this.sangue = new br.reinos.servico.Sangue(this);
        this.riosSangue = new br.reinos.servico.RiosSangue(this);
        this.defesas = new br.reinos.servico.Defesas(this);
        this.invocacoes = new br.reinos.servico.Invocacoes(this);
        for(org.bukkit.event.Listener listener:java.util.List.of(itensSistemas,sangue,riosSangue,defesas,invocacoes))Bukkit.getPluginManager().registerEvents(listener,this);
        Bukkit.getScheduler().runTaskTimer(this,sangue::tique,20L,20L);
        Bukkit.getScheduler().runTaskTimer(this,riosSangue::tique,5L,5L);
        Bukkit.getScheduler().runTaskTimer(this,defesas::tique,10L,10L);
        Bukkit.getScheduler().runTaskTimer(this,invocacoes::tique,2L,2L);
        this.morcego = new br.reinos.servico.FormaMorcego(this);
        Bukkit.getPluginManager().registerEvents(this.morcego, this);
        Bukkit.getScheduler().runTaskTimer(this, this.morcego::tique, 2L, 2L);
        this.vooFada = new br.reinos.servico.VooFada(this);
        Bukkit.getPluginManager().registerEvents(this.vooFada, this);
        Bukkit.getScheduler().runTaskTimer(this, this.vooFada::tique, 2L, 2L);
        this.armas = new br.reinos.servico.ArmasRaciais(this);
        Bukkit.getPluginManager().registerEvents(this.armas, this);
        this.getCommand("arma").setExecutor(this.armas);
        this.passivasArmas = new br.reinos.servico.PassivasArmas(this);
        Bukkit.getPluginManager().registerEvents(this.passivasArmas, this);
        this.tritaoBlocos = new br.reinos.servico.TritaoBlocos(this);
        Bukkit.getPluginManager().registerEvents(this.tritaoBlocos, this);
        Bukkit.getPluginManager().registerEvents(this.aventura, this);
        Bukkit.getPluginManager().registerEvents(this.poderes, this);
        for (String nome : new String[] { "missoes", "nivel", "talentos" }) {
            this.getCommand(nome).setExecutor(this.aventura);
            this.getCommand(nome).setTabCompleter(this.aventura);
        }
        this.getCommand("poder").setExecutor(this.poderes);
        br.reinos.servico.ChatReino chatReino = new br.reinos.servico.ChatReino(this);
        this.getCommand("rc").setExecutor(chatReino);
        this.getCommand("ac").setExecutor(chatReino);
        Bukkit.getPluginManager().registerEvents(chatReino, this);
        this.painel = new br.reinos.servico.Painel(this);
        Bukkit.getPluginManager().registerEvents(this.painel, this);
        Bukkit.getPluginManager().registerEvents(new br.reinos.servico.Discord(this), this);
        this.casa = new br.reinos.servico.Casa(this);
        // aviso ao cruzar território (título + relação) e /reino borda
        Bukkit.getPluginManager().registerEvents(new Fronteiras(this), this);
        this.borda = new br.reinos.servico.BordaReino(this);
        Bukkit.getPluginManager().registerEvents(this.borda, this);
        Bukkit.getScheduler().runTaskTimer(this, this.borda::tique, 20L, 10L);
        this.perfil = new br.reinos.servico.Perfil(this);
        this.getCommand("perfil").setExecutor(this.perfil);
        this.getCommand("recompensa").setExecutor(this.perfil);
        Bukkit.getPluginManager().registerEvents(this.perfil, this);
        this.duelos = new br.reinos.servico.Duelos(this);
        this.getCommand("duelo").setExecutor(this.duelos);
        Bukkit.getPluginManager().registerEvents(this.duelos, this);
        br.reinos.servico.Correio correio = new br.reinos.servico.Correio(this);
        this.getCommand("carta").setExecutor(correio);
        this.getCommand("cartas").setExecutor(correio);
        Bukkit.getPluginManager().registerEvents(correio, this);
        br.reinos.servico.Mercado mercado = new br.reinos.servico.Mercado(this);
        this.getCommand("mercado").setExecutor(mercado);
        Bukkit.getPluginManager().registerEvents(mercado, this);
        Bukkit.getPluginManager().registerEvents(this.casa, this);
        Bukkit.getScheduler().runTaskTimer(this, this.aventura::tique, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, this.aventura::salvar, 600L, 600L);
        Bukkit.getScheduler().runTaskTimer(this, this.poderes::tique, 10L, 10L);

        this.eventos = new br.reinos.servico.Eventos(this);
        this.eventos.iniciar();
        this.mercadorVila = new br.reinos.servico.MercadorVila(this);
        Bukkit.getPluginManager().registerEvents(this.mercadorVila, this);
        this.fazendas = new br.reinos.servico.FazendaCidadao(this);
        this.fazendas.iniciar();
        this.climaLocal = new br.reinos.servico.ClimaLocal(this);
        this.climaLocal.iniciar();
        this.diplomaciaGui = new br.reinos.servico.DiplomaciaGui(this);
        Bukkit.getPluginManager().registerEvents(this.diplomaciaGui, this);
        this.estoqueBau = new br.reinos.servico.EstoqueBau(this);
        this.estoqueBau.iniciar();
        this.intrigas.estoqueBau = this.estoqueBau;
        this.guardas = new br.reinos.servico.GuardasVila(this);
        this.guardas.iniciar();
        this.runas = new br.reinos.servico.Runas(this);
        this.runas.iniciar();
        this.monumentos = new br.reinos.servico.Monumentos(this);
        this.monumentos.iniciar();
        this.estacoes = new br.reinos.servico.Estacoes(this);
        this.estacoes.iniciar();
        this.postos = new br.reinos.servico.PostosAvancados(this);
        this.postos.iniciar();
        this.chefes = new br.reinos.servico.ChefesMundiais(this);
        this.chefes.iniciar();
        this.contratos = new br.reinos.servico.ContratosTorneio(this);
        this.contratos.iniciar();
        this.masmorras = new br.reinos.servico.Masmorras(this);
        this.masmorras.iniciar();
        this.reliquias = new br.reinos.servico.Reliquias(this);
        this.reliquias.iniciar();
        this.maestriaForja = new br.reinos.servico.MaestriaForja(this);
        this.maestriaForja.iniciar();
        this.bestiario = new br.reinos.servico.Bestiario(this);
        this.bestiario.iniciar();
        this.eventosMundo = new br.reinos.servico.EventosMundo(this);
        this.eventosMundo.iniciar();
        this.casamentoBuffs = new br.reinos.servico.CasamentoBuffs(this);
        this.casamentoBuffs.iniciar();
        this.pets = new br.reinos.servico.Pets(this);
        this.pets.iniciar();
        this.cacaTesouro = new br.reinos.servico.CacaTesouro(this);
        this.cacaTesouro.iniciar();
        this.lojaBau = new br.reinos.servico.LojaBau(this);
        this.lojaBau.iniciar();
        this.senado = new br.reinos.servico.Senado(this);
        this.senado.iniciar();
        this.cerco = new br.reinos.servico.Cerco(this);
        this.cerco.iniciar();
        this.torneioPesca = new br.reinos.servico.TorneioPesca(this);
        this.torneioPesca.iniciar();
        this.lockpick = new br.reinos.servico.Lockpick(this);
        this.lockpick.iniciar();
        this.madeiraSubmersa = new br.reinos.servico.MadeiraSubmersa(this);
        this.madeiraSubmersa.iniciar();
        this.necessidades = new br.reinos.servico.NecessidadesVila(this);
        this.necessidades.iniciar();
        this.portasRaciais = new br.reinos.servico.PortasRaciais(this);
        this.portasRaciais.iniciar();
        // Ao ligar o servidor, reune automaticamente trabalhadores de reinos Tritão no centro da vila
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (Dados.Reino r : this.armazem.reinos.values()) {
                if (!r.npc && this.vida.racaDo(r) == br.reinos.modelo.Raca.TRITAO) {
                    int n = this.vida.reunirNoCentro(r);
                    this.getLogger().info("REINOS: Trabalhadores do reino Tritão " + r.nome + " reunidos no centro (" + n + " moradores).");
                }
            }
        }, 80L);
        if (this.getCommand("estacao") != null) { this.getCommand("estacao").setExecutor(this.estacoes); this.getCommand("estacao").setTabCompleter(this.estacoes); }
        if (this.getCommand("posto") != null) { this.getCommand("posto").setExecutor(this.postos); this.getCommand("posto").setTabCompleter(this.postos); }
        if (this.getCommand("monumentos") != null) { this.getCommand("monumentos").setExecutor(this.monumentos); }
        if (this.getCommand("chefe") != null) { this.getCommand("chefe").setExecutor(this.chefes); this.getCommand("chefe").setTabCompleter(this.chefes); }
        if (this.getCommand("runas") != null) { this.getCommand("runas").setExecutor(this.runas); this.getCommand("runas").setTabCompleter(this.runas); }
        if (this.getCommand("contrato") != null) { this.getCommand("contrato").setExecutor(this.contratos); this.getCommand("contrato").setTabCompleter(this.contratos); }
        if (this.getCommand("torneio") != null) { this.getCommand("torneio").setExecutor(this.contratos); this.getCommand("torneio").setTabCompleter(this.contratos); }
        if (this.getCommand("masmorra") != null) { this.getCommand("masmorra").setExecutor(this.masmorras); this.getCommand("masmorra").setTabCompleter(this.masmorras); }
        if (this.getCommand("reliquias") != null) { this.getCommand("reliquias").setExecutor(this.reliquias); this.getCommand("reliquias").setTabCompleter(this.reliquias); }
        if (this.getCommand("profissoes") != null) { this.getCommand("profissoes").setExecutor(this.maestriaForja); }
        if (this.getCommand("bestiario") != null) { this.getCommand("bestiario").setExecutor(this.bestiario); }
        if (this.getCommand("feira") != null) { this.getCommand("feira").setExecutor(this.eventosMundo); this.getCommand("feira").setTabCompleter(this.eventosMundo); }
        if (this.getCommand("festival") != null) { this.getCommand("festival").setExecutor(this.eventosMundo); }
        if (this.getCommand("eventos") != null) { this.getCommand("eventos").setExecutor(this.eventosMundo); this.getCommand("eventos").setTabCompleter(this.eventosMundo); }
        if (this.getCommand("pet") != null) { this.getCommand("pet").setExecutor(this.pets); this.getCommand("pet").setTabCompleter(this.pets); }
        if (this.getCommand("tesouro") != null) { this.getCommand("tesouro").setExecutor(this.cacaTesouro); this.getCommand("tesouro").setTabCompleter(this.cacaTesouro); }
        if (this.getCommand("lojabau") != null) { this.getCommand("lojabau").setExecutor(this.lojaBau); this.getCommand("lojabau").setTabCompleter(this.lojaBau); }
        if (this.getCommand("senado") != null) { this.getCommand("senado").setExecutor(this.senado); this.getCommand("senado").setTabCompleter(this.senado); }
        if (this.getCommand("cerco") != null) { this.getCommand("cerco").setExecutor(this.cerco); this.getCommand("cerco").setTabCompleter(this.cerco); }
        if (this.getCommand("pesca") != null) { this.getCommand("pesca").setExecutor(this.torneioPesca); this.getCommand("pesca").setTabCompleter(this.torneioPesca); }
        if (this.getCommand("necessidades") != null) { this.getCommand("necessidades").setExecutor(this.necessidades); }
        if (this.getCommand("portas") != null) { this.getCommand("portas").setExecutor(this.portasRaciais); }
        this.rotina = new br.reinos.servico.Rotina(this);
        this.rotina.iniciar();
        Bukkit.getPluginManager().registerEvents(this.salao, this);
        Bukkit.getScheduler().runTaskLater(this, this.salao::iniciar, 2L);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(this.habilidades, this);
        Bukkit.getPluginManager().registerEvents(this.menus, this);
        Bukkit.getPluginManager().registerEvents(this.vida, this);
        Bukkit.getPluginManager().registerEvents(this.trabalho, this);
        Bukkit.getPluginManager().registerEvents(this.corpos, this);
        Bukkit.getPluginManager().registerEvents(this.provador, this);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, this.corpos::tique, 1L, 1L);
        this.pixQr = new br.reinos.servico.PixQr(this);
        Bukkit.getPluginManager().registerEvents(this.pixQr, this);
        this.utilidades = new br.reinos.servico.Utilidades(this);
        Bukkit.getPluginManager().registerEvents(this.utilidades, this);
        for (String nome : new String[] { "tpa", "tpaccept", "tpdeny", "echest", "escavar" }) {
            PluginCommand pc = this.getCommand(nome);
            if (pc == null)
                continue;
            pc.setExecutor(this.utilidades);
            pc.setTabCompleter(this.utilidades);
        }
        Comandos cmds = new Comandos(this);
        for (String c : new String[] { "reino", "casar", "origem", "habilidades", "reinos", "coroas", "diplomacia",
                "espiao", "titulo", "pix" }) {
            PluginCommand pc = this.getCommand(c);
            if (pc == null)
                continue;
            pc.setExecutor(cmds);
            pc.setTabCompleter(cmds);
        }
        Bukkit.getScheduler().runTaskTimer((Plugin) this, () -> Bukkit.getOnlinePlayers().forEach(this.racas::tique),
                40L, 40L);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, () -> {
            this.armazem.reinos.values().forEach(this.reinos::produzir);
            this.armazem.salvar();
        }, 6000L, 6000L);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, this.vida::sincronizar, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, this.vida::passear, 120L, 120L);
        if (this.getConfig().getBoolean("cidadaos.trabalho-real", true)) {
            Bukkit.getScheduler().runTaskTimer((Plugin) this, this.trabalho::tique, 30L, 20L);
        }
        Bukkit.getScheduler().runTaskTimer((Plugin) this, () -> {
            for (Dados.Reino r : this.armazem.reinos.values()) {
                if (!r.npc || !this.construtor.precisaConstruir(r))
                    continue;
                this.construtor.construir(r, null);
            }
        }, 400L, 1200L);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, this.vida::conferirRaids, 40L, 40L);
        Bukkit.getScheduler().runTaskTimer((Plugin) this, this::tiqueMundo, 6000L, 6000L);
        if (this.getConfig().getBoolean("npc.gerar-automatico", true)) {
            Bukkit.getScheduler().runTaskLater((Plugin) this, () -> {
                World w = Bukkit.getWorlds().get(0);
                this.vida.garantirNpcs(w, null);
            }, 100L);
        }
        Bukkit.getOnlinePlayers().forEach(this.racas::aplicar);
        this.getLogger().info("REINOS ativo: " + this.armazem.reinos.size() + " reinos.");
    }

    @Override
    public void onDisable() {
        if(this.riosSangue!=null)this.riosSangue.desligar();
        if(this.defesas!=null)this.defesas.desligar();
        if(this.invocacoes!=null)this.invocacoes.limpar();
        if (this.perfil != null)
            this.perfil.encerrar();
        if (this.aventura != null)
            this.aventura.fechar();
        if (this.poderes != null)
            this.poderes.limpar();
        if (this.morcego != null)
            this.morcego.limpar();
        if (this.vooFada != null)
            this.vooFada.limpar();
        if (this.servidorPack != null) {
            this.servidorPack.parar();
        }
        if (this.salao != null)
            this.salao.fechar();
        if (this.eventos != null)
            this.eventos.desligar();
        if (this.fazendas != null)
            this.fazendas.salvar();
        if (this.climaLocal != null)
            this.climaLocal.desligar();
        if (this.evolucao != null)
            this.evolucao.pararTudo();
        if (this.rotina != null)
            this.rotina.desligar();
        if (this.previaBase != null)
            this.previaBase.fecharTodos();
        if (this.construtor != null)
            this.construtor.salvar();
        if (this.corpos != null) {
            this.corpos.removerTodos();
        }
        if (this.provador != null) {
            this.provador.fecharTodos();
        }
        if (this.habilidades != null) {
            this.habilidades.limpar();
        }
        if (this.vida != null) {
            this.vida.limpar();
        }
        if (this.armazem != null) {
            this.armazem.salvar();
        }
    }

    public List<Diplomacia.Evento> tiqueMundo() {
        List<Diplomacia.Evento> ev = this.diplomacia.tique(this.vida.reinosComDefensores());
        for (Intrigas.Aviso aviso : this.intrigas.tique()) {
            this.avisar(aviso);
        }
        for (Diplomacia.Evento e : ev) {
            Bukkit.broadcast(Component.text("\u00bb " + e.texto(),
                    (TextColor) (e.raidNpc() != null ? NamedTextColor.RED : NamedTextColor.GOLD)));
            if (e.raidNpc() == null)
                continue;
            this.vida.iniciarRaid(this.armazem.reinos.get(e.raidNpc()), this.armazem.reinos.get(e.raidAlvo()));
        }
        this.armazem.salvar();
        return ev;
    }

    public void avisar(Intrigas.Aviso a) {
        TextComponent msg = Component.text("\u00bb " + a.texto(),
                (TextColor) (a.reino() == null ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.YELLOW));
        if (a.reino() == null) {
            Bukkit.broadcast(msg);
            return;
        }
        Dados.Reino r = this.armazem.reinos.get(a.reino());
        if (r == null) {
            return;
        }
        for (UUID u : r.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null)
                continue;
            pl.sendMessage(msg);
        }
        this.getLogger().info("[" + r.nome + "] " + a.texto());
    }

    public void concluirOrigem(Player pl, boolean primeiraVez) {
        Dados.Jogador j = this.armazem.jogadores.get(pl.getUniqueId());
        boolean mudouRaca = !j.raca.name().equals(pl.getPersistentDataContainer().get(this.racas.chave,
                org.bukkit.persistence.PersistentDataType.STRING));
        this.racas.aplicar(pl);
        this.skins.aplicar(pl);
        if (this.salao != null)
            this.salao.sair(pl);
        this.armas.entregar(pl);
        if (mudouRaca)
            this.racas.darAcessorio(pl, j.raca);
        if (primeiraVez) {
            this.racas.anunciar(pl, j);
            pl.sendMessage(Component.text(
                    "Bem-vindo(a)! Funde seu reino com /reino fundar <nome>. Suas habilidades: /habilidades",
                    (TextColor) NamedTextColor.GOLD));
            String spawn = this.getConfig().getString("origem.mundo-apos-escolha");
            if (spawn != null && Bukkit.getWorld(spawn) != null) {
                pl.teleport(Bukkit.getWorld(spawn).getSpawnLocation());
            }
        } else {
            pl.sendMessage(
                    Component.text("Classe trocada para " + j.classe.nome + ". Sua apar\u00eancia n\u00e3o muda.",
                            (TextColor) NamedTextColor.GOLD));
        }
        this.armazem.salvar();
    }

    @EventHandler
    public void entrou(PlayerJoinEvent e) {
        boolean mandouPack;
        Player pl = e.getPlayer();
        boolean novo = !this.armazem.jogadores.containsKey(pl.getUniqueId());
        Dados.Jogador j = this.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (novo && this.armazem.coroasIniciais > 0.0) {
            pl.sendMessage(Component.text(
                    "✦ Você começou com " + br.reinos.servico.Diplomacia.fmt(j.coroas) + " coroas iniciais!",
                    NamedTextColor.GOLD));
            this.armazem.salvar();
        }
        j.nome = pl.getName();
        pl.sendMessage(Component.text(
                "Missões: /missoes · Nível: /nivel · Talentos: /talentos · Poder racial: /poder (ou agache + clique esquerdo no ar)",
                NamedTextColor.GOLD));
        j.ultimoLogin = this.armazem.agora();
        this.racas.aplicar(pl);
        this.racas.entregarAcessorioNovo(pl, j);
        String url = this.servidorPack.url(pl);
        boolean bl = mandouPack = !url.isBlank();
        if (mandouPack) {
            this.aguardandoPack.add(pl.getUniqueId());
            pl.setResourcePack(url, this.servidorPack.sha1(), this.getConfig().getBoolean("pack.obrigatorio", true),
                    Component.text("O REINOS usa um pacote de texturas pr\u00f3prio (acess\u00f3rios e menus).",
                            (TextColor) NamedTextColor.GOLD));
        }
        if (!j.escolheuOrigem()) {
            this.salao.entrar(pl);
            String salao = this.getConfig().getString("origem.mundo-do-salao");
            if (salao != null && Bukkit.getWorld(salao) != null) {
                pl.teleport(Bukkit.getWorld(salao).getSpawnLocation());
            }
            if (!mandouPack) {
                Bukkit.getScheduler().runTaskLater((Plugin) this, () -> {
                    if (pl.isOnline()) {
                        this.menus.abrirRacas(pl);
                    }
                }, 40L);
            } else {
                Bukkit.getScheduler().runTaskLater((Plugin) this, () -> {
                    if (pl.isOnline() && this.aguardandoPack.remove(pl.getUniqueId())) {
                        this.menus.abrirRacas(pl);
                    }
                }, 2400L);
            }
        } else {
            this.salao.sair(pl);
            this.skins.aplicar(pl);
            Dados.Reino r = this.armazem.reinoDe(pl.getUniqueId());
            if (r != null) {
                this.reinos.produzir(r);
                pl.sendMessage(
                        Component.text("Seus cidad\u00e3os trabalharam enquanto voc\u00ea estava fora. /reino info",
                                (TextColor) NamedTextColor.GOLD));
            }
        }
    }

    @EventHandler
    public void statusPack(PlayerResourcePackStatusEvent e) {
        Dados.Jogador j;
        boolean fim;
        Player pl = e.getPlayer();
        PlayerResourcePackStatusEvent.Status st = e.getStatus();
        this.getLogger().info("Pack de " + pl.getName() + ": " + String.valueOf((Object) st));
        fim = switch (st) {
            case SUCCESSFULLY_LOADED, DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> true;
            default -> false;
        };
        if (!fim || !this.aguardandoPack.remove(pl.getUniqueId())) {
            return;
        }
        if (st != PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            pl.sendMessage(Component.text("O pacote de texturas n\u00e3o carregou (" + String.valueOf((Object) st)
                    + "). Os menus e acess\u00f3rios v\u00e3o aparecer sem arte. Use /reinos pack para tentar de novo.",
                    (TextColor) NamedTextColor.RED));
        }
        if ((j = this.armazem.jogadores.get(pl.getUniqueId())) != null && !j.escolheuOrigem()) {
            Bukkit.getScheduler().runTaskLater((Plugin) this, () -> {
                if (pl.isOnline()) {
                    this.menus.abrirRacas(pl);
                }
            }, 10L);
        }
    }

    @EventHandler
    public void saiu(PlayerQuitEvent e) {
        this.aguardandoPack.remove(e.getPlayer().getUniqueId());
        Dados.Jogador j = this.armazem.jogadores.get(e.getPlayer().getUniqueId());
        if (j != null) {
            j.ultimoLogin = this.armazem.agora();
        }
        this.armazem.salvar();
    }

    @EventHandler
    public void renasceu(PlayerRespawnEvent e) {
        Bukkit.getScheduler().runTask((Plugin) this, () -> this.racas.aplicar(e.getPlayer()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void chat(AsyncChatEvent e) {
        Dados.Jogador j = this.armazem.jogadores.get(e.getPlayer().getUniqueId());
        if (j == null) {
            return;
        }
        Dados.Reino r = this.armazem.reinoDe(j.id);
        String esc = this.eventos == null ? null : this.eventos.tituloEscolhido(j);
        String t = j.titulo(r) + (j.traidor ? "[Traidor] " : "") + (esc == null ? "" : "«" + esc + "» ");
        if (t.isEmpty()) {
            return;
        }
        TextComponent prefixo = Component.text(t, TextColor.color(14725194));
        e.renderer((fonte, nome, mensagem, viewer) -> Component.textOfChildren(prefixo,
                nome.colorIfAbsent(NamedTextColor.WHITE), Component.text(": ", (TextColor) NamedTextColor.GRAY),
                mensagem.colorIfAbsent(NamedTextColor.WHITE)));
    }

    public int raioSpawnProtegido() {
        return Math.max(0, this.getConfig().getInt("protecao.raio-spawn", 300));
    }

    public boolean noSpawnProtegido(Location l) {
        int raio = this.raioSpawnProtegido();
        if (raio <= 0 || l == null || l.getWorld() == null)
            return false;
        World w = l.getWorld();
        if (w.getEnvironment() != World.Environment.NORMAL || w.getName().equals(Salao.MUNDO))
            return false;
        Location sp = w.getSpawnLocation();
        return Math.hypot(l.getBlockX() - sp.getBlockX(), l.getBlockZ() - sp.getBlockZ()) < raio;
    }

    public boolean bloqueadoNoSpawn(Player pl, Location l) {
        if (pl != null && pl.hasPermission("reinos.admin.territorio"))
            return false;
        return this.noSpawnProtegido(l);
    }

    public int distanciaDoSpawn(Location l) {
        if (l == null || l.getWorld() == null)
            return 0;
        Location sp = l.getWorld().getSpawnLocation();
        return (int) Math.floor(Math.hypot(l.getBlockX() - sp.getBlockX(), l.getBlockZ() - sp.getBlockZ()));
    }

    private boolean podeMexer(Player pl, Location l) {
        if (pl.hasPermission("reinos.admin.territorio")) {
            return true;
        }
        if (this.noSpawnProtegido(l)) {
            return false;
        }
        Dados.Reino dono = this.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ());
        return this.reinos.temAcesso(pl.getUniqueId(), dono);
    }

    @EventHandler(ignoreCancelled = true)
    public void quebrar(BlockBreakEvent e) {
        Location l = e.getBlock().getLocation();
        if (this.bloqueadoNoSpawn(e.getPlayer(), l)) {
            e.setCancelled(true);
            e.getPlayer()
                    .sendActionBar(Component.text(
                            "Área do Spawn protegida! Afaste-se " + this.raioSpawnProtegido()
                                    + " blocos para construir (atual: " + this.distanciaDoSpawn(l) + ").",
                            (TextColor) NamedTextColor.RED));
            return;
        }
        if (!this.podeMexer(e.getPlayer(), l)) {
            e.setCancelled(true);
            e.getPlayer()
                    .sendActionBar(Component.text("Territ\u00f3rio de outro reino.", (TextColor) NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void colocar(BlockPlaceEvent e) {
        Location l = e.getBlock().getLocation();
        if (this.bloqueadoNoSpawn(e.getPlayer(), l)) {
            e.setCancelled(true);
            e.getPlayer()
                    .sendActionBar(Component.text(
                            "Área do Spawn protegida! Afaste-se " + this.raioSpawnProtegido()
                                    + " blocos para construir (atual: " + this.distanciaDoSpawn(l) + ").",
                            (TextColor) NamedTextColor.RED));
            return;
        }
        if (!this.podeMexer(e.getPlayer(), l)) {
            e.setCancelled(true);
            e.getPlayer()
                    .sendActionBar(Component.text("Territ\u00f3rio de outro reino.", (TextColor) NamedTextColor.RED));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void abrir(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || !(e.getClickedBlock().getState() instanceof Container)) {
            return;
        }
        if (this.habilidades.arrombando.contains(e.getPlayer().getUniqueId())) {
            return;
        }
        if (!this.podeMexer(e.getPlayer(), e.getClickedBlock().getLocation())) {
            if (this.lockpick != null) {
                this.lockpick.tentarAbrir(e);
            } else {
                e.setCancelled(true);
                e.getPlayer().sendActionBar(Component.text("Ba\u00fa de outro reino. S\u00f3 um Ladino consegue arrombar.",
                        (TextColor) NamedTextColor.RED));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void fogoAmigo(EntityDamageByEntityEvent e) {
        Entity entity = e.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player v = (Player) entity;
        Player atk = e.getDamager() instanceof Player player ? player
                : e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player
                        ? player
                        : null;
        if (atk == null || atk.equals(v)) {
            return;
        }
        if (this.duelos != null && this.duelos.duelando(atk, v)) {
            return; // duelo combinado: vale sem guerra e até entre aliados
        }
        Dados.Reino ra = this.armazem.reinoDe(atk.getUniqueId());
        Dados.Reino rv = this.armazem.reinoDe(v.getUniqueId());
        if (this.reinos.mesmoLado(atk.getUniqueId(), v.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (this.getConfig().getBoolean("guerra.pvp-so-em-guerra", true)
                && (ra == null || rv == null || this.armazem.relacao(ra.id, rv.id) != Mundo.Relacao.GUERRA)) {
            e.setCancelled(true);
            atk.sendActionBar(
                    Component.text("Seus reinos n\u00e3o est\u00e3o em guerra.", (TextColor) NamedTextColor.RED));
            return;
        }
        if (ra != null && rv != null && ra.nivel - rv.nivel >= 2
                && this.getConfig().getBoolean("guerra.proteger-pequenos", true)) {
            e.setCancelled(true);
            atk.sendActionBar(Component.text(
                    rv.nome + " \u00e9 pequeno demais para ser atacado por " + Regras.nomeNivel(ra.nivel) + ".",
                    (TextColor) NamedTextColor.RED));
        }
    }
}
