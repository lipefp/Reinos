package br.reinos;

import io.papermc.paper.event.player.PlayerClientLoadedWorldEvent;
import br.reinos.dados.Armazem;
import br.reinos.dados.Migracao;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.AcessoriosRaciais;
import br.reinos.servico.ArmasRaciais;
import br.reinos.servico.ArvoreService;
import br.reinos.servico.Aventura;
import br.reinos.servico.Bestiario;
import br.reinos.servico.BordaReino;
import br.reinos.servico.CacaTesouro;
import br.reinos.servico.Casa;
import br.reinos.servico.CasamentoBuffs;
import br.reinos.servico.Cerco;
import br.reinos.servico.ChatReino;
import br.reinos.servico.ChefesMundiais;
import br.reinos.servico.ClimaLocal;
import br.reinos.servico.Combate;
import br.reinos.servico.Construtor;
import br.reinos.servico.ContratosTorneio;
import br.reinos.servico.Corpos;
import br.reinos.servico.Correio;
import br.reinos.servico.Defesas;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.DiplomaciaGui;
import br.reinos.servico.Discord;
import br.reinos.servico.Duelos;
import br.reinos.servico.Estacoes;
import br.reinos.servico.EfeitosPoderes;
import br.reinos.servico.EstoqueBau;
import br.reinos.servico.Eventos;
import br.reinos.servico.EventosMundo;
import br.reinos.servico.Evolucao;
import br.reinos.servico.Exposicao;
import br.reinos.servico.FazendaCidadao;
import br.reinos.servico.FormaMorcego;
import br.reinos.servico.Fronteiras;
import br.reinos.servico.GuardasVila;
import br.reinos.servico.Habilidades;
import br.reinos.servico.Intrigas;
import br.reinos.servico.Invocacoes;
import br.reinos.servico.ItensSistemas;
import br.reinos.servico.Lockpick;
import br.reinos.servico.LojaBau;
import br.reinos.servico.MadeiraSubmersa;
import br.reinos.servico.MaestriaForja;
import br.reinos.servico.Masmorras;
import br.reinos.servico.MateriaisObras;
import br.reinos.servico.Mercado;
import br.reinos.servico.MercadorVila;
import br.reinos.servico.Monumentos;
import br.reinos.servico.NecessidadesVila;
import br.reinos.servico.BarraAcao;
import br.reinos.servico.Painel;
import br.reinos.servico.PainelPoderes;
import br.reinos.servico.PassivasArmas;
import br.reinos.servico.Perfil;
import br.reinos.servico.Pets;
import br.reinos.servico.PixQr;
import br.reinos.servico.Poderes;
import br.reinos.servico.PortasRaciais;
import br.reinos.servico.PostosAvancados;
import br.reinos.servico.PreviaBase;
import br.reinos.servico.ProtecaoTerritorio;
import br.reinos.servico.Provador;
import br.reinos.servico.Racas;
import br.reinos.servico.RegrasPvp;
import br.reinos.servico.Reinos;
import br.reinos.servico.Reliquias;
import br.reinos.servico.RiosSangue;
import br.reinos.servico.Rotina;
import br.reinos.servico.Runas;
import br.reinos.servico.Salao;
import br.reinos.servico.Sangue;
import br.reinos.servico.Senado;
import br.reinos.servico.ServidorPack;
import br.reinos.servico.Skins;
import br.reinos.servico.TorneioPesca;
import br.reinos.servico.Trabalho;
import br.reinos.servico.TritaoBlocos;
import br.reinos.servico.Utilidades;
import br.reinos.servico.Vida;
import br.reinos.servico.Visuais;
import br.reinos.servico.VooFada;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.io.IOException;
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
import org.bukkit.World.Environment;
import org.bukkit.block.Container;
import org.bukkit.command.PluginCommand;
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
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ReinosPlugin extends JavaPlugin implements Listener {
   public br.reinos.colonia.HutsJogo huts;
   public br.reinos.colonia.MenuHuts menuHuts;
   public br.reinos.colonia.PainelHuts painelHuts;
   public br.reinos.colonia.SonsReino sons;
   public br.reinos.colonia.SimbolosHuts simbolosHuts;
   public Armazem armazem;
   public Reinos reinos;
   public Painel painel;
   public PainelPoderes painelPoderes;
   public Casa casa;
   public BordaReino borda;
   public Perfil perfil;
   public Racas racas;
   public Skins skins;
   public EfeitosPoderes efeitos;
   public Habilidades habilidades;
   public Menus menus;
   public Diplomacia diplomacia;
   public Vida vida;
   public Intrigas intrigas;
   public ServidorPack servidorPack;
   public Corpos corpos;
   public Provador provador;
   public Construtor construtor;
   public PreviaBase previaBase;
   public Trabalho trabalho;
   public Salao salao;
   public Aventura aventura;
   public ArvoreService arvore;
   public Poderes poderes;
   public Combate combate;
   public Duelos duelos;
   public MateriaisObras materiais;
   public ArmasRaciais armas;
   public PassivasArmas passivasArmas;
   public TritaoBlocos tritaoBlocos;
   public FormaMorcego morcego;
   public ItensSistemas itensSistemas;
   public Sangue sangue;
   public RiosSangue riosSangue;
   public Defesas defesas;
   public Invocacoes invocacoes;
   public VooFada vooFada;
   public Eventos eventos;
   public Rotina rotina;
   public MercadorVila mercadorVila;
   public FazendaCidadao fazendas;
   public ClimaLocal climaLocal;
   public DiplomaciaGui diplomaciaGui;
   public br.reinos.menu.Confirmacao confirmacao;
   public br.reinos.servico.ConfirmacaoDiplomacia confirmacaoDiplomacia;
   public EstoqueBau estoqueBau;
   public GuardasVila guardas;
   public Estacoes estacoes;
   public PostosAvancados postos;
   public Monumentos monumentos;
   public ChefesMundiais chefes;
   public Runas runas;
   public ContratosTorneio contratos;
   public Masmorras masmorras;
   public Reliquias reliquias;
   public MaestriaForja maestriaForja;
   public Bestiario bestiario;
   public EventosMundo eventosMundo;
   public CasamentoBuffs casamentoBuffs;
   public Pets pets;
   public CacaTesouro cacaTesouro;
   public LojaBau lojaBau;
   public Senado senado;
   public Cerco cerco;
   public TorneioPesca torneioPesca;
   public Lockpick lockpick;
   public MadeiraSubmersa madeiraSubmersa;
   public NecessidadesVila necessidades;
   public PortasRaciais portasRaciais;
   public Evolucao evolucao;
   public Exposicao exposicao;
   public PixQr pixQr;
   public Utilidades utilidades;
   public final Set<UUID> aguardandoPack = ConcurrentHashMap.newKeySet();
   /** Pack enviado e ainda sem nenhuma resposta do cliente. */
   private final Set<UUID> packSemResposta = ConcurrentHashMap.newKeySet();

   @Override
   public void onEnable() {
      try {
         Migracao.preparar(this.getDataFolder());
         Migracao.prepararCultivosCidadaos(this.getDataFolder());
         Migracao.prepararSangueDefesas(this.getDataFolder());
      } catch (IOException var11) {
         throw new IllegalStateException("Backup da migração falhou; os dados não serão alterados.", var11);
      }

      this.saveDefaultConfig();
      if (this.getConfig().getString("versao-config", "").isBlank()) {
         this.getConfig().set("origem.fases-liberadas", List.of(1, 2));
      }

      this.getConfig().set("versao-config", "0.5.0");
      this.getConfig().options().copyDefaults(true);
      this.saveConfig();
      this.armazem = new Armazem(this.getDataFolder(), this.getLogger());
      this.armazem.coroasIniciais = Math.max(0.0, this.getConfig().getDouble("economia.coroas-iniciais", 300.0));
      this.armazem.carregar();
      int var1 = this.armazem.concederCoroasIniciaisPendentes();
      if (var1 > 0) {
         this.getLogger().info("REINOS: +" + (long)this.armazem.coroasIniciais + " coroas iniciais concedidas para " + var1 + " jogador(es) existentes.");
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
      this.materiais = new MateriaisObras(this);
      this.evolucao = new Evolucao(this);
      Bukkit.getScheduler().runTaskTimer(this, this.materiais::tique, 100L, 100L);
      this.trabalho = new Trabalho(this);
      this.previaBase = new PreviaBase(this);
      this.racas = new Racas(this);
      this.exposicao = new Exposicao(this);
      this.skins = new Skins(this);
      this.efeitos = new EfeitosPoderes(this);
      this.habilidades = new Habilidades(this);
      this.menus = new Menus(this);
      this.salao = new Salao(this);
      this.combate = new Combate(this);
      Bukkit.getPluginManager().registerEvents(new RegrasPvp(this), this);
      Bukkit.getPluginManager().registerEvents(new ProtecaoTerritorio(this), this);
      this.aventura = new Aventura(this);
      this.arvore = new ArvoreService(this);
      this.arvore.iniciar();
      this.poderes = new Poderes(this);
      this.itensSistemas = new ItensSistemas(this);
      this.sangue = new Sangue(this);
      this.riosSangue = new RiosSangue(this);
      this.defesas = new Defesas(this);
      this.invocacoes = new Invocacoes(this);

      for (Listener var3 : List.of(this.itensSistemas, this.sangue, this.riosSangue, this.defesas, this.invocacoes)) {
         Bukkit.getPluginManager().registerEvents(var3, this);
      }

      Bukkit.getScheduler().runTaskTimer(this, this.sangue::tique, 20L, 20L);
      Bukkit.getScheduler().runTaskTimer(this, this.riosSangue::tique, 5L, 5L);
      Bukkit.getScheduler().runTaskTimer(this, this.defesas::tique, 10L, 10L);
      Bukkit.getScheduler().runTaskTimer(this, this.invocacoes::tique, 2L, 2L);
      this.morcego = new FormaMorcego(this);
      Bukkit.getPluginManager().registerEvents(this.morcego, this);
      Bukkit.getScheduler().runTaskTimer(this, this.morcego::tique, 2L, 2L);
      this.vooFada = new VooFada(this);
      Bukkit.getPluginManager().registerEvents(this.vooFada, this);
      Bukkit.getScheduler().runTaskTimer(this, this.vooFada::tique, 2L, 2L);
      this.armas = new ArmasRaciais(this);
      Bukkit.getPluginManager().registerEvents(this.armas, this);
      this.getCommand("arma").setExecutor(this.armas);
      Visuais visuais = new Visuais(this);
      Bukkit.getPluginManager().registerEvents(visuais, this);
      this.getCommand("visual").setExecutor(visuais);
      this.getCommand("visual").setTabCompleter(visuais);
      this.passivasArmas = new PassivasArmas(this);
      Bukkit.getPluginManager().registerEvents(this.passivasArmas, this);
      this.tritaoBlocos = new TritaoBlocos(this);
      Bukkit.getPluginManager().registerEvents(this.tritaoBlocos, this);
      Bukkit.getPluginManager().registerEvents(this.aventura, this);
      Bukkit.getPluginManager().registerEvents(this.poderes, this);

      for (String var5 : new String[]{"missoes", "nivel", "talentos"}) {
         this.getCommand(var5).setExecutor(this.aventura);
         this.getCommand(var5).setTabCompleter(this.aventura);
      }

      this.getCommand("poder").setExecutor(this.poderes);
      ChatReino var13 = new ChatReino(this);
      this.getCommand("rc").setExecutor(var13);
      this.getCommand("ac").setExecutor(var13);
      Bukkit.getPluginManager().registerEvents(var13, this);
      this.painel = new Painel(this);
      Bukkit.getPluginManager().registerEvents(this.painel, this);
      this.painelPoderes = new PainelPoderes(this);
      Bukkit.getPluginManager().registerEvents(this.painelPoderes, this);
      Bukkit.getPluginManager().registerEvents(new Discord(this), this);
      this.casa = new Casa(this);
      Bukkit.getPluginManager().registerEvents(new Fronteiras(this), this);
      this.borda = new BordaReino(this);
      Bukkit.getPluginManager().registerEvents(this.borda, this);
      Bukkit.getScheduler().runTaskTimer(this, this.borda::tique, 20L, 10L);
      this.perfil = new Perfil(this);
      this.getCommand("perfil").setExecutor(this.perfil);
      this.getCommand("recompensa").setExecutor(this.perfil);
      Bukkit.getPluginManager().registerEvents(this.perfil, this);
      this.duelos = new Duelos(this);
      this.getCommand("duelo").setExecutor(this.duelos);
      Bukkit.getPluginManager().registerEvents(this.duelos, this);
      Correio var15 = new Correio(this);
      this.getCommand("carta").setExecutor(var15);
      this.getCommand("cartas").setExecutor(var15);
      Bukkit.getPluginManager().registerEvents(var15, this);
      Mercado var16 = new Mercado(this);
      this.getCommand("mercado").setExecutor(var16);
      Bukkit.getPluginManager().registerEvents(var16, this);
      Bukkit.getPluginManager().registerEvents(this.casa, this);
      Bukkit.getScheduler().runTaskTimer(this, this.aventura::tique, 20L, 20L);
      Bukkit.getScheduler().runTaskTimer(this, this.aventura::salvar, 600L, 600L);
      Bukkit.getScheduler().runTaskTimer(this, this.poderes::tique, 10L, 10L);
      this.eventos = new Eventos(this);
      this.eventos.iniciar();
      this.mercadorVila = new MercadorVila(this);
      Bukkit.getPluginManager().registerEvents(this.mercadorVila, this);
      this.fazendas = new FazendaCidadao(this);
      this.fazendas.iniciar();
      this.climaLocal = new ClimaLocal(this);
      this.climaLocal.iniciar();
      this.confirmacao = new br.reinos.menu.Confirmacao(this);
      Bukkit.getPluginManager().registerEvents(this.confirmacao, this);
      this.confirmacaoDiplomacia = new br.reinos.servico.ConfirmacaoDiplomacia(this);
      this.diplomaciaGui = new DiplomaciaGui(this);
      Bukkit.getPluginManager().registerEvents(this.diplomaciaGui, this);
      this.estoqueBau = new EstoqueBau(this);
      this.estoqueBau.iniciar();
      this.intrigas.estoqueBau = this.estoqueBau;
      this.guardas = new GuardasVila(this);
      this.guardas.iniciar();
      this.runas = new Runas(this);
      this.runas.iniciar();
      this.monumentos = new Monumentos(this);
      this.monumentos.iniciar();
      this.estacoes = new Estacoes(this);
      this.estacoes.iniciar();
      this.postos = new PostosAvancados(this);
      this.postos.iniciar();
      this.chefes = new ChefesMundiais(this);
      this.chefes.iniciar();
      this.contratos = new ContratosTorneio(this);
      this.contratos.iniciar();
      this.masmorras = new Masmorras(this);
      this.masmorras.iniciar();
      this.reliquias = new Reliquias(this);
      this.reliquias.iniciar();
      this.maestriaForja = new MaestriaForja(this);
      this.maestriaForja.iniciar();
      this.bestiario = new Bestiario(this);
      this.bestiario.iniciar();
      this.eventosMundo = new EventosMundo(this);
      this.eventosMundo.iniciar();
      this.casamentoBuffs = new CasamentoBuffs(this);
      this.casamentoBuffs.iniciar();
      this.pets = new Pets(this);
      this.pets.iniciar();
      this.cacaTesouro = new CacaTesouro(this);
      this.cacaTesouro.iniciar();
      this.lojaBau = new LojaBau(this);
      this.lojaBau.iniciar();
      this.senado = new Senado(this);
      this.senado.iniciar();
      this.cerco = new Cerco(this);
      this.cerco.iniciar();
      this.torneioPesca = new TorneioPesca(this);
      this.torneioPesca.iniciar();
      this.lockpick = new Lockpick(this);
      this.lockpick.iniciar();
      this.madeiraSubmersa = new MadeiraSubmersa(this);
      this.madeiraSubmersa.iniciar();
      this.necessidades = new NecessidadesVila(this);
      this.necessidades.iniciar();
      this.portasRaciais = new PortasRaciais(this);
      this.portasRaciais.iniciar();
      if (this.getCommand("estacao") != null) {
         this.getCommand("estacao").setExecutor(this.estacoes);
         this.getCommand("estacao").setTabCompleter(this.estacoes);
      }

      if (this.getCommand("posto") != null) {
         this.getCommand("posto").setExecutor(this.postos);
         this.getCommand("posto").setTabCompleter(this.postos);
      }

      if (this.getCommand("monumentos") != null) {
         this.getCommand("monumentos").setExecutor(this.monumentos);
      }

      if (this.getCommand("chefe") != null) {
         this.getCommand("chefe").setExecutor(this.chefes);
         this.getCommand("chefe").setTabCompleter(this.chefes);
      }

      if (this.getCommand("runas") != null) {
         this.getCommand("runas").setExecutor(this.runas);
         this.getCommand("runas").setTabCompleter(this.runas);
      }

      if (this.getCommand("contrato") != null) {
         this.getCommand("contrato").setExecutor(this.contratos);
         this.getCommand("contrato").setTabCompleter(this.contratos);
      }

      if (this.getCommand("torneio") != null) {
         this.getCommand("torneio").setExecutor(this.contratos);
         this.getCommand("torneio").setTabCompleter(this.contratos);
      }

      if (this.getCommand("masmorra") != null) {
         this.getCommand("masmorra").setExecutor(this.masmorras);
         this.getCommand("masmorra").setTabCompleter(this.masmorras);
      }

      if (this.getCommand("reliquias") != null) {
         this.getCommand("reliquias").setExecutor(this.reliquias);
         this.getCommand("reliquias").setTabCompleter(this.reliquias);
      }

      if (this.getCommand("profissoes") != null) {
         this.getCommand("profissoes").setExecutor(this.maestriaForja);
      }

      if (this.getCommand("bestiario") != null) {
         this.getCommand("bestiario").setExecutor(this.bestiario);
      }

      if (this.getCommand("feira") != null) {
         this.getCommand("feira").setExecutor(this.eventosMundo);
         this.getCommand("feira").setTabCompleter(this.eventosMundo);
      }

      if (this.getCommand("festival") != null) {
         this.getCommand("festival").setExecutor(this.eventosMundo);
      }

      if (this.getCommand("eventos") != null) {
         this.getCommand("eventos").setExecutor(this.eventosMundo);
         this.getCommand("eventos").setTabCompleter(this.eventosMundo);
      }

      if (this.getCommand("pet") != null) {
         this.getCommand("pet").setExecutor(this.pets);
         this.getCommand("pet").setTabCompleter(this.pets);
      }

      if (this.getCommand("tesouro") != null) {
         this.getCommand("tesouro").setExecutor(this.cacaTesouro);
         this.getCommand("tesouro").setTabCompleter(this.cacaTesouro);
      }

      if (this.getCommand("lojabau") != null) {
         this.getCommand("lojabau").setExecutor(this.lojaBau);
         this.getCommand("lojabau").setTabCompleter(this.lojaBau);
      }

      if (this.getCommand("senado") != null) {
         this.getCommand("senado").setExecutor(this.senado);
         this.getCommand("senado").setTabCompleter(this.senado);
      }

      if (this.getCommand("cerco") != null) {
         this.getCommand("cerco").setExecutor(this.cerco);
         this.getCommand("cerco").setTabCompleter(this.cerco);
      }

      if (this.getCommand("pesca") != null) {
         this.getCommand("pesca").setExecutor(this.torneioPesca);
         this.getCommand("pesca").setTabCompleter(this.torneioPesca);
      }

      if (this.getCommand("necessidades") != null) {
         this.getCommand("necessidades").setExecutor(this.necessidades);
      }

      if (this.getCommand("portas") != null) {
         this.getCommand("portas").setExecutor(this.portasRaciais);
      }

      if (this.getCommand("acessorio") != null) {
         AcessoriosRaciais acessoriosCmd = new AcessoriosRaciais(this);
         this.getCommand("acessorio").setExecutor(acessoriosCmd);
         this.getCommand("acessorio").setTabCompleter(acessoriosCmd);
      }

      this.rotina = new Rotina(this);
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
      Bukkit.getScheduler().runTaskTimer(this, this.corpos::tique, 1L, 1L);
      this.pixQr = new PixQr(this);
      Bukkit.getPluginManager().registerEvents(this.pixQr, this);
      this.utilidades = new Utilidades(this);
      Bukkit.getPluginManager().registerEvents(this.utilidades, this);

      for (String var8 : new String[]{"tpa", "tpaccept", "tpdeny", "echest", "escavar", "veinminer"}) {
         PluginCommand var9 = this.getCommand(var8);
         if (var9 != null) {
            var9.setExecutor(this.utilidades);
            var9.setTabCompleter(this.utilidades);
         }
      }

      this.huts = new br.reinos.colonia.HutsJogo(this);
      this.sons = new br.reinos.colonia.SonsReino(this, this.huts);
      Bukkit.getScheduler().runTaskTimer(this, this.sons::tique, 60L, 40L);
      this.menuHuts = new br.reinos.colonia.MenuHuts(this, this.huts);
      new br.reinos.colonia.MarcadoresHuts().iniciar(this);
      Bukkit.getPluginManager().registerEvents(this.menuHuts, this);
      this.painelHuts = new br.reinos.colonia.PainelHuts(this, this.huts);
      Bukkit.getPluginManager().registerEvents(this.painelHuts, this);
      this.simbolosHuts = new br.reinos.colonia.SimbolosHuts(this, this.huts);
      Comandos var18 = new Comandos(this);

      for (String var22 : new String[]{"reino", "casar", "origem", "habilidades", "reinos", "coroas", "diplomacia", "espiao", "titulo", "pix", "acelerar"}) {
         PluginCommand var10 = this.getCommand(var22);
         if (var10 != null) {
            var10.setExecutor(var18);
            var10.setTabCompleter(var18);
         }
      }

      Bukkit.getScheduler().runTaskTimer(this, () -> Bukkit.getOnlinePlayers().forEach(this.racas::tique), 40L, 40L);
      Bukkit.getScheduler().runTaskTimer(this, () -> {
         this.armazem.reinos.values().forEach(this.reinos::produzir);
         this.armazem.salvar();
      }, 6000L, 6000L);
      Bukkit.getScheduler().runTaskTimer(this, this.vida::sincronizar, 100L, 100L);
      Bukkit.getScheduler().runTaskTimer(this, this.vida::passear, 120L, 120L);
      if (this.getConfig().getBoolean("cidadaos.trabalho-real", true)) {
         Bukkit.getScheduler().runTaskTimer(this, this.trabalho::tique, 30L, 20L);
         Bukkit.getScheduler().runTaskTimer(this, this.trabalho::tiqueRotasTerrestres, 30L, 1L);
      }

      Bukkit.getScheduler().runTaskTimer(this, () -> {
         for (Dados.Reino var2 : this.armazem.reinos.values()) {
            if (var2.npc && this.construtor.precisaConstruir(var2)) {
               this.construtor.construir(var2, null);
            }
         }
      }, 400L, 1200L);
      Bukkit.getScheduler().runTaskTimer(this, this.vida::conferirRaids, 40L, 40L);
      Bukkit.getScheduler().runTaskTimer(this, this::tiqueMundo, 6000L, 6000L);
      if (this.getConfig().getBoolean("npc.gerar-automatico", true)) {
         Bukkit.getScheduler().runTaskLater(this, () -> {
            World var1x = Bukkit.getWorlds().get(0);
            this.vida.garantirNpcs(var1x, null);
         }, 100L);
      }

      Bukkit.getOnlinePlayers().forEach(this.racas::aplicar);
      this.getLogger().info("REINOS ativo: " + this.armazem.reinos.size() + " reinos.");
   }

   @Override
   public void onDisable() {
      br.reinos.colonia.MarcadoresHuts.removerReceitas();
      if (this.simbolosHuts != null) {
         this.simbolosHuts.limpar();
      }
      if (this.riosSangue != null) {
         this.riosSangue.desligar();
      }

      if (this.defesas != null) {
         this.defesas.desligar();
      }

      if (this.invocacoes != null) {
         this.invocacoes.limpar();
      }

      if (this.perfil != null) {
         this.perfil.encerrar();
      }

      if (this.aventura != null) {
         this.aventura.fechar();
      }

      if (this.poderes != null) {
         this.poderes.limpar();
      }

      if (this.efeitos != null) {
         this.efeitos.limpar();
      }

      if (this.morcego != null) {
         this.morcego.limpar();
      }

      if (this.vooFada != null) {
         this.vooFada.limpar();
      }

      if (this.servidorPack != null) {
         this.servidorPack.parar();
      }

      if (this.salao != null) {
         this.salao.fechar();
      }

      if (this.eventos != null) {
         this.eventos.desligar();
      }

      if (this.fazendas != null) {
         this.fazendas.salvar();
      }

      if (this.climaLocal != null) {
         this.climaLocal.desligar();
      }

      if (this.evolucao != null) {
         this.evolucao.pararTudo();
      }

      if (this.rotina != null) {
         this.rotina.desligar();
      }

      if (this.portasRaciais != null) {
         this.portasRaciais.desligar();
      }

      if (this.previaBase != null) {
         this.previaBase.fecharTodos();
      }

      if (this.construtor != null) {
         this.construtor.salvar();
      }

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
      List<Diplomacia.Evento> var1 = this.diplomacia.tique(this.vida.reinosComDefensores());

      for (Intrigas.Aviso var3 : this.intrigas.tique()) {
         this.avisar(var3);
      }

      for (Diplomacia.Evento var5 : var1) {
         Bukkit.broadcast(Component.text("» " + var5.texto(), var5.raidNpc() != null ? NamedTextColor.RED : NamedTextColor.GOLD));
         if (var5.raidNpc() != null) {
            this.vida.iniciarRaid(this.armazem.reinos.get(var5.raidNpc()), this.armazem.reinos.get(var5.raidAlvo()));
         }
      }

      this.armazem.salvar();
      return var1;
   }

   public void avisar(Intrigas.Aviso var1) {
      TextComponent var2 = Component.text("» " + var1.texto(), var1.reino() == null ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.YELLOW);
      if (var1.reino() == null) {
         Bukkit.broadcast(var2);
      } else {
         Dados.Reino var3 = this.armazem.reinos.get(var1.reino());
         if (var3 != null) {
            for (UUID var5 : var3.membros) {
               Player var6 = Bukkit.getPlayer(var5);
               if (var6 != null) {
                  var6.sendMessage(var2);
               }
            }

            this.getLogger().info("[" + var3.nome + "] " + var1.texto());
         }
      }
   }

   public void concluirOrigem(Player var1, boolean var2) {
      Dados.Jogador var3 = this.armazem.jogadores.get(var1.getUniqueId());
      boolean var4 = !var3.raca.name().equals(var1.getPersistentDataContainer().get(this.racas.chave, PersistentDataType.STRING));
      this.racas.aplicar(var1);
      this.skins.aplicar(var1);
      if (this.salao != null) {
         this.salao.sair(var1);
      }

      this.armas.entregar(var1);
      if (var4) {
         this.racas.darAcessorio(var1, var3.raca);
      }

      if (var2) {
         this.racas.anunciar(var1, var3);
         var1.sendMessage(Component.text("Bem-vindo(a)! Funde seu reino com /reino fundar <nome>. Suas habilidades: /habilidades", NamedTextColor.GOLD));
         String var5 = this.getConfig().getString("origem.mundo-apos-escolha");
         if (var5 != null && Bukkit.getWorld(var5) != null) {
            var1.teleport(Bukkit.getWorld(var5).getSpawnLocation());
         }
      } else {
         var1.sendMessage(Component.text("Classe trocada para " + var3.classe.nome + ". Sua aparência não muda.", NamedTextColor.GOLD));
      }

      this.armazem.salvar();
   }

   @EventHandler
   public void entrou(PlayerJoinEvent var1) {
      Player var3 = var1.getPlayer();
      boolean var4 = !this.armazem.jogadores.containsKey(var3.getUniqueId());
      Dados.Jogador var5 = this.armazem.jogador(var3.getUniqueId(), var3.getName());
      if (var4 && this.armazem.coroasIniciais > 0.0) {
         var3.sendMessage(Component.text("✦ Você começou com " + Diplomacia.fmt(var5.coroas) + " coroas iniciais!", NamedTextColor.GOLD));
         this.armazem.salvar();
      }

      var5.nome = var3.getName();
      var3.sendMessage(
         Component.text(
            "Missões: /missoes · Nível: /nivel · Talentos: /talentos · Poder racial: /poder (ou agache + clique esquerdo no ar)", NamedTextColor.GOLD
         )
      );
      var5.ultimoLogin = this.armazem.agora();
      this.racas.aplicar(var3);
      this.racas.entregarAcessorioNovo(var3, var5);
      String var6 = this.servidorPack.url(var3);
      boolean var2 = !var6.isBlank();
      if (var2) {
         this.aguardandoPack.add(var3.getUniqueId());
         this.packSemResposta.add(var3.getUniqueId());
         this.pedirPack(var3, var6);
      }

      if (!var5.escolheuOrigem()) {
         this.salao.entrar(var3);
         String var8 = this.getConfig().getString("origem.mundo-do-salao");
         if (var8 != null && Bukkit.getWorld(var8) != null) {
            var3.teleport(Bukkit.getWorld(var8).getSpawnLocation());
         }

         if (!var2) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
               if (var3.isOnline()) {
                  this.menus.abrirRacas(var3);
               }
            }, 40L);
         } else {
            Bukkit.getScheduler().runTaskLater(this, () -> {
               if (var3.isOnline() && this.aguardandoPack.remove(var3.getUniqueId())) {
                  this.menus.abrirRacas(var3);
               }
            }, 2400L);
         }
      } else {
         this.salao.sair(var3);
         this.skins.aplicar(var3);
         Dados.Reino var9 = this.armazem.reinoDe(var3.getUniqueId());
         if (var9 != null) {
            this.reinos.produzir(var9);
            var3.sendMessage(Component.text("Seus cidadãos trabalharam enquanto você estava fora. /reino info", NamedTextColor.GOLD));
         }
      }
   }

   /** Aviso acima da barra de itens. O REINOS Mundo chama por reflexão para não apagar o painel de poderes. */
   public void avisar(Player pl, Component aviso) {
      BarraAcao.enviar(pl, aviso);
   }

   private void pedirPack(Player pl, String url) {
      pl.setResourcePack(
         url,
         this.servidorPack.sha1(),
         this.getConfig().getBoolean("pack.obrigatorio", true),
         Component.text("O REINOS usa um pacote de texturas próprio (acessórios e menus).", NamedTextColor.GOLD)
      );
   }

   /**
    * Na primeira entrada, o cliente 26.3 abre a confirmação do pack junto com a tela de carregamento e a descarta quando o mundo aparece.
    * Sem resposta até aqui, a janela se perdeu: pede de novo.
    */
   @EventHandler
   public void mundoCarregado(PlayerClientLoadedWorldEvent evento) {
      Player pl = evento.getPlayer();
      if (this.packSemResposta.contains(pl.getUniqueId())) {
         String url = this.servidorPack.url(pl);
         if (!url.isBlank()) {
            this.pedirPack(pl, url);
         }
      }
   }

   @EventHandler
   public void statusPack(PlayerResourcePackStatusEvent var1) {
      Player var4 = var1.getPlayer();
      this.packSemResposta.remove(var4.getUniqueId());
      Status var5 = var1.getStatus();
      this.getLogger().info("Pack de " + var4.getName() + ": " + var5);

      boolean var3 = switch (var5) {
         case SUCCESSFULLY_LOADED, DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> true;
         default -> false;
      };
      if (var3 && this.aguardandoPack.remove(var4.getUniqueId())) {
         if (var5 != Status.SUCCESSFULLY_LOADED) {
            var4.sendMessage(
               Component.text(
                  "O pacote de texturas não carregou (" + var5 + "). Os menus e acessórios vão aparecer sem arte. Use /reinos pack para tentar de novo.",
                  NamedTextColor.RED
               )
            );
         }

         Dados.Jogador var2;
         if ((var2 = this.armazem.jogadores.get(var4.getUniqueId())) != null && !var2.escolheuOrigem()) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
               if (var4.isOnline()) {
                  this.menus.abrirRacas(var4);
               }
            }, 10L);
         }
      }
   }

   @EventHandler
   public void saiu(PlayerQuitEvent var1) {
      this.aguardandoPack.remove(var1.getPlayer().getUniqueId());
      this.packSemResposta.remove(var1.getPlayer().getUniqueId());
      Dados.Jogador var2 = this.armazem.jogadores.get(var1.getPlayer().getUniqueId());
      if (var2 != null) {
         var2.ultimoLogin = this.armazem.agora();
      }

      this.armazem.salvar();
   }

   @EventHandler
   public void renasceu(PlayerRespawnEvent var1) {
      Bukkit.getScheduler().runTask(this, () -> this.racas.aplicar(var1.getPlayer()));
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void chat(AsyncChatEvent var1) {
      Dados.Jogador var2 = this.armazem.jogadores.get(var1.getPlayer().getUniqueId());
      if (var2 != null) {
         Dados.Reino var3 = this.armazem.reinoDe(var2.id);
         String var4 = this.eventos == null ? null : this.eventos.tituloEscolhido(var2);
         String var5 = var2.titulo(var3) + (var2.traidor ? "[Traidor] " : "") + (var4 == null ? "" : "«" + var4 + "» ");
         if (!var5.isEmpty()) {
            TextComponent var6 = Component.text(var5, TextColor.color(14725194));
            var1.renderer(
               (var1x, var2x, var3x, var4x) -> Component.textOfChildren(
                  var6, var2x.colorIfAbsent(NamedTextColor.WHITE), Component.text(": ", NamedTextColor.GRAY), var3x.colorIfAbsent(NamedTextColor.WHITE)
               )
            );
         }
      }
   }

   public int raioSpawnProtegido() {
      return Math.max(0, this.getConfig().getInt("protecao.raio-spawn", 300));
   }

   public boolean noSpawnProtegido(Location var1) {
      int var2 = this.raioSpawnProtegido();
      if (var2 > 0 && var1 != null && var1.getWorld() != null) {
         World var3 = var1.getWorld();
         if (var3.getEnvironment() == Environment.NORMAL && !var3.getName().equals("reinos_origens")) {
            Location var4 = var3.getSpawnLocation();
            return Math.hypot(var1.getBlockX() - var4.getBlockX(), var1.getBlockZ() - var4.getBlockZ()) < var2;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean bloqueadoNoSpawn(Player var1, Location var2) {
      return var1 != null && var1.hasPermission("reinos.admin.territorio") ? false : this.noSpawnProtegido(var2);
   }

   public int distanciaDoSpawn(Location var1) {
      if (var1 != null && var1.getWorld() != null) {
         Location var2 = var1.getWorld().getSpawnLocation();
         return (int)Math.floor(Math.hypot(var1.getBlockX() - var2.getBlockX(), var1.getBlockZ() - var2.getBlockZ()));
      } else {
         return 0;
      }
   }

   private boolean podeMexer(Player var1, Location var2) {
      if (var1.hasPermission("reinos.admin.territorio")) {
         return true;
      } else if (this.noSpawnProtegido(var2)) {
         return false;
      } else {
         Dados.Reino var3 = this.reinos.reinoEm(var2.getWorld().getName(), var2.getBlockX(), var2.getBlockZ());
         return this.reinos.temAcesso(var1.getUniqueId(), var3);
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void quebrar(BlockBreakEvent var1) {
      Location var2 = var1.getBlock().getLocation();
      if (this.bloqueadoNoSpawn(var1.getPlayer(), var2)) {
         var1.setCancelled(true);
         BarraAcao.enviar(var1.getPlayer(), Component.text(
                  "Área do Spawn protegida! Afaste-se " + this.raioSpawnProtegido() + " blocos para construir (atual: " + this.distanciaDoSpawn(var2) + ").",
                  NamedTextColor.RED
               )
            );
      } else {
         if (!this.podeMexer(var1.getPlayer(), var2)) {
            var1.setCancelled(true);
            BarraAcao.enviar(var1.getPlayer(), Component.text("Território de outro reino.", NamedTextColor.RED));
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void colocar(BlockPlaceEvent var1) {
      Location var2 = var1.getBlock().getLocation();
      if (this.bloqueadoNoSpawn(var1.getPlayer(), var2)) {
         var1.setCancelled(true);
         BarraAcao.enviar(var1.getPlayer(), Component.text(
                  "Área do Spawn protegida! Afaste-se " + this.raioSpawnProtegido() + " blocos para construir (atual: " + this.distanciaDoSpawn(var2) + ").",
                  NamedTextColor.RED
               )
            );
      } else {
         if (!this.podeMexer(var1.getPlayer(), var2)) {
            var1.setCancelled(true);
            BarraAcao.enviar(var1.getPlayer(), Component.text("Território de outro reino.", NamedTextColor.RED));
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void abrir(PlayerInteractEvent var1) {
      if (var1.getClickedBlock() != null && var1.getClickedBlock().getState() instanceof Container) {
         if (!this.habilidades.arrombando.contains(var1.getPlayer().getUniqueId())) {
            if (!this.podeMexer(var1.getPlayer(), var1.getClickedBlock().getLocation())) {
               if (this.lockpick != null) {
                  this.lockpick.tentarAbrir(var1);
               } else {
                  var1.setCancelled(true);
                  BarraAcao.enviar(var1.getPlayer(), Component.text("Baú de outro reino. Só um Ladino consegue arrombar.", NamedTextColor.RED));
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void fogoAmigo(EntityDamageByEntityEvent var1) {
      if (var1.getEntity() instanceof Player var3) {
         Player var4 = var1.getDamager() instanceof Player var7
            ? var7
            : (var1.getDamager() instanceof Projectile var6 && var6.getShooter() instanceof Player var5 ? var5 : null);
         if (var4 != null && !var4.equals(var3)) {
            if (this.duelos == null || !this.duelos.duelando(var4, var3)) {
               Dados.Reino var9 = this.armazem.reinoDe(var4.getUniqueId());
               Dados.Reino var10 = this.armazem.reinoDe(var3.getUniqueId());
               if (this.reinos.mesmoLado(var4.getUniqueId(), var3.getUniqueId())) {
                  var1.setCancelled(true);
               } else if (!this.getConfig().getBoolean("guerra.pvp-so-em-guerra", true)
                  || var9 != null && var10 != null && this.armazem.relacao(var9.id, var10.id) == Mundo.Relacao.GUERRA) {
                  if (var9 != null && var10 != null && var9.nivel - var10.nivel >= 2 && this.getConfig().getBoolean("guerra.proteger-pequenos", true)) {
                     var1.setCancelled(true);
                     BarraAcao.enviar(var4, Component.text(var10.nome + " é pequeno demais para ser atacado por " + Regras.nomeNivel(var9.nivel) + ".", NamedTextColor.RED)
                     );
                  }
               } else {
                  var1.setCancelled(true);
                  BarraAcao.enviar(var4, Component.text("Seus reinos não estão em guerra.", NamedTextColor.RED));
               }
            }
         }
      }
   }
}
