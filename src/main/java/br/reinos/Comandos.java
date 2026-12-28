package br.reinos;

import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.EconomiaVila;
import br.reinos.regras.Intriga;
import br.reinos.regras.Regras;
import br.reinos.servico.Construtor;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Evolucao;
import br.reinos.servico.HabitatCidadao;
import br.reinos.servico.Reinos;
import br.reinos.servico.ServidorPack;
import br.reinos.servico.Trabalho;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public final class Comandos implements CommandExecutor, TabCompleter {
   private final ReinosPlugin p;

   public Comandos(ReinosPlugin p) {
      this.p = p;
   }

   private static void msg(CommandSender s, Reinos.R r) {
      s.sendMessage(Component.text(r.msg(), r.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
   }

   private static void info(CommandSender s, String t) {
      s.sendMessage(Component.text(t, NamedTextColor.GOLD));
   }

   @Override
   public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
      String c = cmd.getName().toLowerCase(Locale.ROOT);
      if (c.equals("reinos")) {
         return this.admin(s, a);
      } else if (!(s instanceof Player pl)) {
         s.sendMessage("Use este comando dentro do jogo.");
         return true;
      } else if (!c.equals("origem") && !c.equals("pix") && this.p.salao.dentro(pl)) {
         pl.sendMessage("Conclua sua origem ou use /origem sair antes de jogar.");
         return true;
      } else {
         switch (c) {
            case "origem":
               Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
               if (a.length > 0 && a[0].equalsIgnoreCase("sair")) {
                  if (!j.escolheuOrigem() && !pl.hasPermission("reinos.admin")) {
                     pl.sendMessage("Escolha sua raça e classe para sair do Salão.");
                  } else {
                     this.p.provador.fechar(pl);
                     this.p.salao.sair(pl);
                  }
               } else if (a.length > 0 && a[0].equalsIgnoreCase("salao")) {
                  this.p.salao.entrar(pl);
               } else if (a.length > 1 && a[0].equalsIgnoreCase("skin") && j.raca != null) {
                  boolean propria = a[1].equalsIgnoreCase("propria") || a[1].equalsIgnoreCase("própria");
                  this.p.skins.usarPropria(pl, propria);
                  info(pl, propria ? "Voltou para a sua skin da conta." : "Você está com a skin da sua raça.");
               } else if (a.length > 0 && a[0].equalsIgnoreCase("classe") && j.raca != null) {
                  this.p.menus.abrirClasses(pl);
               } else if (j.escolheuOrigem() && !pl.hasPermission("reinos.admin")) {
                  info(pl, "Sua raça é definitiva. Para trocar de classe use /origem classe.");
               } else {
                  this.p.menus.abrirRacas(pl);
               }
               break;
            case "habilidades":
               this.habilidades(pl);
               break;
            case "titulo":
               this.p.eventos.comandoTitulo(pl, a);
               break;
            case "pix":
               this.p.pixQr.mostrarNoChat(pl);
               break;
            case "acelerar":
               this.acelerarObra(pl, a, 0);
               break;
            case "reino":
               if (a.length <= 0 || !a[0].equalsIgnoreCase("cronica") && !a[0].equalsIgnoreCase("crônica")) {
                  if (a.length > 0 && a[0].equalsIgnoreCase("pedidos")) {
                     this.p.eventos.comandoPedidos(pl);
                  } else {
                     this.reino(pl, a);
                  }
               } else {
                  this.p.eventos.comandoCronica(pl, a);
               }
               break;
            case "casar":
               this.casar(pl, a);
               break;
            case "coroas":
               this.coroas(pl, a);
               break;
            case "diplomacia":
               this.diplomacia(pl, a);
               break;
            case "espiao":
               this.espiao(pl, a);
         }

         this.p.armazem.salvar();
         return true;
      }
   }

   private void habilidades(Player pl) {
      Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
      if (j != null && j.classe != null) {
         Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
         int nivel = r == null ? 1 : r.nivel;
         info(pl, "Poder racial: /poder ou agache + clique esquerdo no ar · Missões: /missoes · Melhorias: /talentos");
         info(pl, "— " + j.classe.nome + " (" + j.classe.papel + ") —");

         for (int k = 1; k <= 3; k++) {
            boolean ok = Regras.habilidadeLiberada(k, nivel, j.aventura.nivel());
            pl.sendMessage(
               Component.text(
                  k + ". " + j.classe.habilidades[k - 1] + " — " + Classe.COMANDOS[k - 1] + (ok ? "" : "  (libera com " + Regras.requisitoHabilidade(k) + ")"),
                  ok ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY
               )
            );
         }
      } else {
         info(pl, "Você ainda não escolheu uma classe (/origem).");
      }
   }

   private void reino(Player pl, String[] a) {
      String sub = a.length == 0 ? "info" : a[0].toLowerCase(Locale.ROOT);
      Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
      switch (sub) {
         case "painel":
            this.p.painel.alternar(pl);
            break;
         case "poderes":
            this.p.painelPoderes.alternar(pl);
            break;
         case "ranking":
            this.p.painel.ranking(pl, a);
            break;
         case "casa":
            this.p.casa.voltar(pl);
            break;
         case "borda":
         case "fronteira":
            this.p.borda.comando(pl, a);
            break;
         case "mapa":
            this.p.borda.mapa(pl);
            break;
         case "hunt":
            info(pl, "Para cadastrar ou administrar uma construção, clique no atril com a mão vazia ou use /reino hut.");
            break;
         case "huts":
         case "hut":
            this.p.huts.comando(pl, a);
            break;
         case "projeto":
         case "obras":
            info(pl, r == null ? "Você não tem reino." : "Obras de " + r.nome + ": " + this.p.materiais.estado(r));
            break;
         case "requisitos":
         case "obra":
         case "molde":
         case "ajudantes":
            this.p.evolucao.comando(pl, r, a[0].toLowerCase(Locale.ROOT), a);
            break;
         case "construir":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano pode iniciar a aldeia automática.");
            } else if (!this.p.materiais.automatica(r)) {
               info(
                  pl,
                  "Neste servidor os jogadores constroem o reino. Os trabalhadores ajudam: /reino obra, /reino molde, /reino ajudantes. O que falta: /reino requisitos"
               );
            } else {
               this.p.materiais.solicitar(r, false);
               info(pl, this.p.materiais.estado(r));
            }
            break;
         case "base":
            this.p.previaBase.comando(pl, a.length > 1 ? a[1] : "ajuda");
            break;
         case "moradia":
            info(pl, r == null ? "Funde um reino para vistoriar uma moradia." : this.p.evolucao.diagnosticoMoradias(r));
            break;
         case "fundar":
            String nomeFundacao = a.length < 2 ? "Vila de " + pl.getName()
               : String.join(" ", Arrays.copyOfRange(a, 1, a.length));

            Location lx = pl.getLocation();
            int raioSpawnx = this.p.raioSpawnProtegido();
            if (raioSpawnx > 0
               && !pl.hasPermission("reinos.admin.territorio")
               && lx.getWorld().getEnvironment() == Environment.NORMAL
               && !lx.getWorld().getName().equals("reinos_origens")) {
               int distSpawn = this.p.distanciaDoSpawn(lx);
               if (distSpawn < raioSpawnx) {
                  msg(
                     pl,
                     new Reinos.R(
                        false,
                        "Muito perto do Spawn! Afaste-se pelo menos " + raioSpawnx + " blocos do Spawn para fundar um reino (você está a " + distSpawn + ")."
                     )
                  );
                  break;
               }
            }

            Reinos.R fundacao = this.p
               .reinos
               .fundar(
                  pl.getUniqueId(),
                  pl.getName(),
                  nomeFundacao,
                  lx.getWorld().getName(),
                  lx.getBlockX(),
                  lx.getBlockY(),
                  lx.getBlockZ()
               );
            msg(pl, fundacao);
            if (fundacao.ok()) {
               Dados.Reino novo = this.p.armazem.reinoDe(pl.getUniqueId());
               info(pl, "Reino fundado! Nada foi construído automaticamente — agora construa no seu território:");
               if (novo != null && this.p.evolucao != null) {
                  this.p.evolucao.comando(pl, novo, "requisitos", new String[]{"requisitos"});
               }

               if (novo != null) this.p.evolucao.examinar(novo, e -> info(pl, this.p.evolucao.diagnosticoMoradias(novo)));
               info(pl, "Comece por uma cama em um cômodo com teto, piso e porta. Consulte /reino moradia.");
            }
            break;
         case "info":
            if (r == null) {
               info(pl, "Você não tem reino. /reino fundar <nome> ou aceite um convite com /reino entrar <reino>.");
               return;
            }

            this.p.reinos.produzir(r);
            info(pl, "— " + r.nome + " · " + Regras.nomeNivel(r.nivel) + " —");
            pl.sendMessage(
               Component.text(
                  "Cidadãos: "
                     + r.cidadaos()
                     + " · Território: "
                     + r.raio()
                     + " blocos"
                     + (r.raioExtra > 0 ? " (+" + r.raioExtra + " manual)" : "")
                     + " · Membros: "
                     + r.membros.size(),
                  NamedTextColor.YELLOW
               )
            );
            if (this.p.estoqueBau != null && this.p.estoqueBau.temBau(r)) {
               Map<String, Integer> noBau = this.p.estoqueBau.conteudoBau(r);
               pl.sendMessage(
                  Component.text(
                     "Estoque físico: " + noBau + (r.estoque.isEmpty() ? "" : " · pendente: " + r.estoque), NamedTextColor.GRAY
                  )
               );
            } else {
               pl.sendMessage(Component.text("Estoque (use /reino estoque mirando num baú!): " + r.estoque, NamedTextColor.GRAY));
            }

            LinkedHashMap pronta = new LinkedHashMap();
            r.producao.forEach((k, v) -> {
               if (v >= 1.0) {
                  pronta.put(k, (int)Math.floor(v));
               }
            });
            pl.sendMessage(Component.text("Produção pronta (use /reino recolher): " + pronta, NamedTextColor.GRAY));
            pl.sendMessage(Component.text("Próximo nível (" + Regras.nomeNivel(r.nivel + 1) + "): " + this.p.materiais.estado(r), NamedTextColor.AQUA));
            this.p.intrigas.povo(r);
            double impEf = EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
            pl.sendMessage(
               Component.text(
                  "Povo: felicidade "
                     + r.lealdade
                     + "% ("
                     + Intriga.humor(r.lealdade)
                     + ", tende a "
                     + this.p.intrigas.alvoLealdade(r)
                     + "%) · cota "
                     + r.cotaVila
                     + "% vila/"
                     + (100 - r.cotaVila)
                     + "% cidadão · impostos "
                     + r.taxa
                     + "x ("
                     + Diplomacia.fmt(impEf)
                     + " coroas/h)",
                  NamedTextColor.LIGHT_PURPLE
               )
            );
            if (this.p.fazendas != null) {
               int[] hc = this.p.fazendas.contarEstruturas(r);
               pl.sendMessage(
                  Component.text(
                     "Casas dos cidadãos: "
                        + hc[0]
                        + " horta(s), "
                        + hc[1]
                        + " curral(is) · reserva pessoal: "
                        + (r.reservaCidadaos.isEmpty() ? "{}" : r.reservaCidadaos.toString()),
                     NamedTextColor.GRAY
                  )
               );
            }

            Map<String, Integer> feito = this.p.trabalho.feito.get(r.id);
            if (feito != null && !feito.isEmpty()) {
               pl.sendMessage(Component.text("Trabalho dos cidadãos desde que o servidor ligou: " + feito, NamedTextColor.GRAY));
            }

            String reg;
            if ((reg = this.p.reinos.regente(r)) != null) {
               pl.sendMessage(Component.text("Regente: " + reg + " governa enquanto o soberano está ausente.", NamedTextColor.LIGHT_PURPLE));
            }
            break;
         case "cidadaos":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            LinkedHashMap<String, Integer> cont = new LinkedHashMap<>();

            for (int i = 0; i < r.cidadaos(); i++) {
               cont.merge(Regras.profissaoDoCidadao(i, r.nivel).nome(), 1, Integer::sum);
            }

            info(pl, "Cidadãos de " + r.nome + ": " + cont);
            if (!r.npc && this.p.evolucao != null && this.p.getConfig().getBoolean("cidadaos.exigir-casa", true)) {
               int casasCid = this.p.evolucao.casasParaCidadaos(r);
               int fisicos = this.p.vida.cidadaosFisicos(r);
               pl.sendMessage(
                  Component.text(
                     "Moradias válidas para cidadãos (porta vanilla ou racial + cama + teto): "
                        + casasCid
                        + " · cidadãos ativos na vila: "
                        + fisicos
                        + "/"
                        + r.cidadaos(),
                     casasCid >= r.cidadaos() ? NamedTextColor.GREEN : NamedTextColor.YELLOW
                  )
               );
            }
            break;
         case "estoque":
            if (this.p.estoqueBau != null) {
               this.p.estoqueBau.comando(pl, r, a);
            }
            break;
         case "monumentos":
         case "monumento":
            if (this.p.monumentos != null) {
               this.p.monumentos.abrir(pl);
            }
            break;
         case "festival":
         case "banquete":
            if (this.p.eventosMundo != null) {
               this.p.eventosMundo.iniciarFestival(pl);
            }
            break;
         case "necessidades":
         case "povo":
            if (this.p.necessidades != null) {
               this.p.necessidades.abrir(pl);
            }
            break;
         case "reunir":
            if (!pl.getUniqueId().equals(r.dono) && !pl.hasPermission("reinos.admin")) {
               pl.sendMessage(Component.text("Só o soberano ou um admin pode reunir os trabalhadores no centro da vila.", NamedTextColor.RED));
               return;
            }

            int qtd = this.p.vida.reunirNoCentro(r);
            info(pl, "✔ Todos os trabalhadores e guardas de " + r.nome + " foram desespawnados e respawnados no centro da vila (" + qtd + " moradores)!");
            break;
         case "diplomacia":
         case "guerra":
         case "aliados":
            if (this.p.diplomaciaGui != null) {
               this.p.diplomaciaGui.abrirLista(pl);
            }
            break;
         case "recolher":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            Map<String, Integer> entrou = this.p.reinos.recolherParaEstoque(r);
            int noBau = this.p.estoqueBau != null && this.p.estoqueBau.temBau(r) ? this.p.estoqueBau.despejarPendentes(r) : 0;
            msg(
               pl,
               new Reinos.R(
                  true,
                  r.bauEstoque != null
                     ? "Produção enviada ao Baú de Estoque (" + noBau + " itens): " + entrou
                     : "Entrou no estoque do reino: " + entrou + " (mire num baú e use /reino estoque)"
               )
            );
            break;
         case "depositar":
            if (a.length != 1) {
               info(pl, "Use /reino depositar sem argumentos.");
               return;
            }
            if (r == null || this.p.estoqueBau == null) {
               info(pl, r == null ? "Você não tem reino." : "O estoque está indisponível.");
               return;
            }
            msg(pl, this.p.estoqueBau.depositarDoJogador(pl, r));
            break;
         case "retirar":
            if (r == null || this.p.estoqueBau == null || a.length != 3) {
               info(pl, "Use /reino retirar <categoria> <quantidade> em um reino com estoque disponível.");
               return;
            }
            String cat = a[1].toLowerCase(Locale.ROOT);
            if (!Regras.ITEM_DA_CATEGORIA.containsKey(cat)) {
               info(pl, "Categorias: " + Regras.ITEM_DA_CATEGORIA.keySet());
               return;
            }
            int pedidoQtd;
            try {
               pedidoQtd = Integer.parseInt(a[2]);
            } catch (NumberFormatException erro) {
               info(pl, "Informe uma quantidade inteira positiva.");
               return;
            }
            msg(pl, this.p.estoqueBau.retirarParaJogador(pl, r, cat, pedidoQtd));
            break;
         case "tesouro":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            this.p.reinos.produzir(r);
            Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
            if (a.length >= 3) {
               double v2;
               try {
                  v2 = Double.parseDouble(a[2].replace(',', '.'));
               } catch (NumberFormatException var31) {
                  info(pl, "Valor inválido.");
                  return;
               }

               if (!Double.isFinite(v2) || v2 <= 0.0) {
                  return;
               }

               if (a[1].equalsIgnoreCase("depositar")) {
                  if (j.coroas < v2) {
                     info(pl, "Você só tem " + Diplomacia.fmt(j.coroas) + " coroas.");
                     return;
                  }

                  j.coroas -= v2;
                  r.tesouro += v2;
               } else if (a[1].equalsIgnoreCase("retirar")) {
                  if (!pl.getUniqueId().equals(r.dono)) {
                     info(pl, "Só o soberano retira do tesouro.");
                     return;
                  }

                  if (r.tesouro < v2) {
                     info(pl, "O tesouro só tem " + Diplomacia.fmt(r.tesouro) + ".");
                     return;
                  }

                  r.tesouro -= v2;
                  j.coroas += v2;
               }
            }

            double impHora = EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
            info(
               pl,
               "Tesouro de "
                  + r.nome
                  + ": "
                  + Diplomacia.fmt(r.tesouro)
                  + " coroas (impostos: "
                  + Diplomacia.fmt(impHora)
                  + "/hora com taxa "
                  + r.taxa
                  + "x). Suas: "
                  + Diplomacia.fmt(j.coroas)
            );
            break;
         case "vender":
         case "comprar":
            if (r == null || a.length < 4) {
               info(pl, "Use /reino " + sub + " <reino NPC> <categoria> <quantidade>");
               return;
            }

            if (!pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano negocia o estoque do reino.");
               return;
            }

            Dados.Reino npc = this.achar(a[1]);
            if (npc == null || !npc.npc) {
               info(pl, "Reino NPC não encontrado (/diplomacia lista).");
               return;
            }

            int q = Integer.parseInt(a[3]);
            Reinos.R troca = sub.equals("vender")
               ? this.p.diplomacia.venderDoEstoque(r, npc, a[2].toLowerCase(Locale.ROOT), q)
               : this.p.diplomacia.comprarParaEstoque(r, npc, a[2].toLowerCase(Locale.ROOT), q);
            msg(pl, troca);
            if (troca.ok()) {
               this.p.aventura.evento(pl, "mercado");
            }
            break;
         case "festa":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano dá festas.");
               return;
            }

            Reinos.R res = this.p.intrigas.festa(r);
            msg(pl, res);
            if (res.ok()) {
               Bukkit.broadcast(Component.text("» " + res.msg(), NamedTextColor.GOLD));
            }
            break;
         case "impostos":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano ajusta os impostos (/reino impostos [0,5 a 2,0]).");
               return;
            }

            if (a.length < 2) {
               if (this.p.mercadorVila != null) {
                  this.p.mercadorVila.abrirGestao(pl, r);
               }

               return;
            }

            try {
               msg(pl, this.p.intrigas.taxa(r, Double.parseDouble(a[1].replace(',', '.'))));
            } catch (NumberFormatException var30) {
               info(pl, "Valor inválido. Use /reino impostos <0,5 a 2,0> ou /reino impostos para abrir o painel.");
            }
            break;
         case "cota":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano ajusta a cota de recursos da vila (/reino cota [0 a 100]).");
               return;
            }

            if (a.length < 2) {
               if (this.p.mercadorVila != null) {
                  this.p.mercadorVila.abrirGestao(pl, r);
               }

               return;
            }

            try {
               int pct = Integer.parseInt(a[1].replace("%", "").trim());
               msg(pl, this.p.intrigas.cota(r, pct));
            } catch (NumberFormatException var29) {
               info(pl, "Informe um número de 0 a 100 (ex.: /reino cota 40) ou /reino cota para abrir o painel.");
            }
            break;
         case "mercador":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            if (!pl.getUniqueId().equals(r.dono)) {
               info(pl, "Procure o Mercador de " + r.nome + " na vila (só o soberano pode reposicioná-lo com /reino mercador).");
               return;
            }

            Location l = pl.getLocation();
            if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
               info(pl, "Fique dentro do território de " + r.nome + " para posicionar o Mercador da Vila.");
               return;
            }

            this.p.vida.posicionarMercador(r, l);
            info(pl, "Mercador de " + r.nome + " posicionado aqui! Clique direito nele para negociar ou ajustar cota/impostos.");
            break;
         case "investigar":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            Reinos.R pesquisa = this.p.intrigas.investigar(pl.getUniqueId(), r, this.p.armazem.jogador(pl.getUniqueId(), pl.getName()).classe);
            msg(pl, pesquisa);
            if (pesquisa.ok()) {
               this.p.aventura.evento(pl, "investigar");
            }
            break;
         case "espiao":
            if (r == null || a.length < 2) {
               info(pl, "Use /reino espiao <prender|expulsar|executar|duplo>");
               return;
            }

            Reinos.R resEsp = this.p.intrigas.decidir(pl.getUniqueId(), r, a[1].toLowerCase(Locale.ROOT));
            msg(pl, resEsp);
            if (resEsp.ok() && a[1].equalsIgnoreCase("executar")) {
               Bukkit.broadcast(Component.text("» " + resEsp.msg(), NamedTextColor.DARK_RED));
            }
            break;
         case "rumores":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            info(pl, "Rumores e relatórios de " + r.nome + ":");
            if (r.rumores.isEmpty()) {
               pl.sendMessage(Component.text("Nada de estranho por enquanto.", NamedTextColor.GRAY));
            }

            for (Dados.Rumor x : r.rumores) {
               pl.sendMessage(Component.text("• há " + Regras.duracao(this.p.armazem.agora() - x.quando()) + ": " + x.texto(), NamedTextColor.GRAY));
            }
            break;
         case "defesas":
         case "camuflagem":
            this.p.defesas.comando(pl, sub, a.length > 1 ? a[1] : "");
            break;
         case "eclipse":
            if (this.p.climaLocal != null) {
               this.p.climaLocal.comando(pl, a);
            }
            break;
         case "bairro":
            if (r == null) {
               info(pl, "Você precisa fazer parte de um reino.");
               return;
            }

            r.migrarBairroLegado();
            String subBairro = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "listar";
            if (subBairro.equals("listar") || subBairro.equals("lista")) {
               Map<String, String> bairros = r.todosBairrosCidadaos();
               if (bairros.isEmpty()) {
                  info(pl, "Nenhum bairro delimitado em " + r.nome + ": os cidadãos podem morar em qualquer casa do território (exceto casas privadas).");
               } else {
                  info(pl, "— Bairros de " + r.nome + " (" + bairros.size() + ") —");
                  bairros.forEach((nomeB, zona) -> {
                     String[] pts = zona.split(",");
                     String desc = pts.length >= 4 ? pts[0] + "," + pts[1] + "," + pts[2] + " (raio " + pts[3] + ")" : zona;
                     pl.sendMessage(Component.text(" • " + nomeB + ": ", NamedTextColor.GOLD).append(Component.text(desc, NamedTextColor.GRAY)));
                  });
               }
               info(pl, "Uso: /reino bairro criar <nome> [raio] · /reino bairro remover <nome> · /reino bairro limpar");
               return;
            }

            if (!pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano cria ou remove bairros dos cidadãos (/reino bairro listar para ver).");
               return;
            }

            if (subBairro.equals("limpar")) {
               r.bairroCidadaos = null;
               r.bairrosCidadaos.clear();
               this.p.armazem.salvar();
               if (this.p.evolucao != null) {
                  this.p.evolucao.invalidarExame(r);
               }

               info(pl, "Todos os bairros foram removidos: os cidadãos podem morar em qualquer casa do território (exceto casas privadas).");
            } else if (subBairro.equals("remover") || subBairro.equals("apagar")) {
               if (a.length < 3) {
                  info(pl, "Use /reino bairro remover <nome>.");
                  return;
               }
               String nomeRem = Dados.Reino.normalizarNomeBairro(a[2]);
               if (r.bairrosCidadaos.remove(nomeRem) == null) {
                  info(pl, "Bairro \"" + a[2] + "\" não encontrado. Use /reino bairro listar.");
                  return;
               }
               this.p.armazem.salvar();
               if (this.p.evolucao != null) {
                  this.p.evolucao.invalidarExame(r);
               }
               info(
                  pl,
                  "Bairro \""
                     + nomeRem
                     + "\" removido."
                     + (r.bairrosCidadaos.isEmpty() ? " Sem bairros ativos, os cidadãos podem morar em todo o território." : " Restam " + r.bairrosCidadaos.size() + " bairro(s).")
               );
            } else {
               Location lxx = pl.getLocation();
               if (this.p.reinos.reinoEm(lxx.getWorld().getName(), lxx.getBlockX(), lxx.getBlockZ()) != r) {
                  info(pl, "Fique dentro do território de " + r.nome + " para marcar um bairro dos cidadãos.");
                  return;
               }

               String nomeBairro;
               String argRaio = null;
               if (subBairro.equals("criar") || subBairro.equals("adicionar")) {
                  if (a.length < 3) {
                     info(pl, "Use /reino bairro criar <nome> [6 a 80].");
                     return;
                  }
                  nomeBairro = Dados.Reino.normalizarNomeBairro(a[2]);
                  if (a.length > 3) {
                     argRaio = a[3];
                  }
               } else {
                  // Compatibilidade com atalho antigo: /reino bairro <raio> ou /reino bairro <nome> [raio]
                  boolean ehNumero = true;
                  try {
                     Integer.parseInt(a[1]);
                  } catch (NumberFormatException ignored) {
                     ehNumero = false;
                  }
                  if (ehNumero) {
                     nomeBairro = "principal";
                     argRaio = a[1];
                  } else {
                     nomeBairro = Dados.Reino.normalizarNomeBairro(a[1]);
                     if (a.length > 2) {
                        argRaio = a[2];
                     }
                  }
               }

               if (nomeBairro.isEmpty()) {
                  info(pl, "Nome de bairro inválido. Use letras/números (ex.: /reino bairro criar centro 25).");
                  return;
               }

               int raioBairro = 20;
               if (argRaio != null) {
                  try {
                     raioBairro = Math.max(6, Math.min(80, Integer.parseInt(argRaio)));
                  } catch (NumberFormatException var28) {
                     info(pl, "Raio inválido. Use um número de 6 a 80 (ex.: /reino bairro criar " + nomeBairro + " 20).");
                     return;
                  }
               }

               boolean atualizado = r.bairrosCidadaos.containsKey(nomeBairro);
               r.bairrosCidadaos.put(nomeBairro, lxx.getBlockX() + "," + lxx.getBlockY() + "," + lxx.getBlockZ() + "," + raioBairro);
               r.bairroCidadaos = null;
               this.p.armazem.salvar();
               if (this.p.evolucao != null) {
                  this.p.evolucao.invalidarExame(r);
               }

               for (int angx = 0; angx < 36; angx++) {
                  double rad = angx * (Math.PI / 18);
                  Location pt = new Location(lxx.getWorld(), lxx.getX() + Math.cos(rad) * raioBairro, lxx.getY() + 1.2, lxx.getZ() + Math.sin(rad) * raioBairro);
                  pl.spawnParticle(Particle.HAPPY_VILLAGER, pt, 2, 0.1, 0.2, 0.1);
               }

               info(
                  pl,
                  "Bairro \""
                     + nomeBairro
                     + "\" "
                     + (atualizado ? "atualizado" : "criado")
                     + " aqui com raio de "
                     + raioBairro
                     + " blocos! Total de bairros ativos: "
                     + r.bairrosCidadaos.size()
                     + ". Os cidadãos moram em casas dentro de qualquer bairro definido."
               );
            }
            break;
         case "roca":
         case "fazendacomunitaria":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano marca a roça comunitária (/reino roca [raio|realocar|limpar]).");
               return;
            }

            String op = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
            if (op.equals("limpar")) {
               r.rocaComunitaria = null;
               this.p.armazem.salvar();
               info(pl, "Roça comunitária desmarcada: as hortas e currais novos voltam a nascer perto de cada casa.");
            } else if (op.equals("realocar")) {
               if (r.rocaComunitaria == null) {
                  info(pl, "Marque a roça primeiro com /reino roca [raio].");
                  return;
               }

               int n = this.p.fazendas == null ? 0 : this.p.fazendas.esquecerFazendas(r);
               info(
                  pl,
                  "Os cidadãos vão montar "
                     + (n == 0 ? "as hortas e currais" : "de novo " + n + " hortas/currais")
                     + " na roça, um de cada vez. Os antigos ficam no lugar: quebre se quiser (os animais também são seus)."
               );
            } else {
               Location lxxx = pl.getLocation();
               if (this.p.reinos.reinoEm(lxxx.getWorld().getName(), lxxx.getBlockX(), lxxx.getBlockZ()) != r) {
                  info(pl, "Fique dentro do território de " + r.nome + " para marcar a roça.");
                  return;
               }

               int raioRoca = 12;
               if (!op.isEmpty()) {
                  try {
                     raioRoca = Math.max(5, Math.min(30, Integer.parseInt(op)));
                  } catch (NumberFormatException var27) {
                     info(pl, "Use /reino roca <5 a 30>, /reino roca realocar ou /reino roca limpar.");
                     return;
                  }
               }

               r.rocaComunitaria = lxxx.getBlockX() + "," + lxxx.getBlockY() + "," + lxxx.getBlockZ() + "," + raioRoca;
               this.p.armazem.salvar();

               for (int angx = 0; angx < 36; angx++) {
                  double rad = angx * (Math.PI / 18);
                  Location pt = new Location(lxxx.getWorld(), lxxx.getX() + Math.cos(rad) * raioRoca, lxxx.getY() + 1.2, lxxx.getZ() + Math.sin(rad) * raioRoca);
                  pl.spawnParticle(Particle.COMPOSTER, pt, 3, 0.1, 0.2, 0.1);
               }

               info(
                  pl,
                  "Roça comunitária marcada aqui (raio "
                     + raioRoca
                     + ")! Hortas e currais novos dos cidadãos só nascem dentro dela, em chão de grama plano. Para mudar as que já existem: /reino roca realocar."
               );
            }
            break;
         case "casaprivada":
         case "minhacasa":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            if (a.length > 1 && a[1].equalsIgnoreCase("limpar")) {
               if (!pl.getUniqueId().equals(r.dono)) {
                  info(pl, "Só o soberano pode limpar todas as casas privadas.");
                  return;
               }

               r.casasPrivadas.clear();
               this.p.armazem.salvar();
               if (this.p.evolucao != null) {
                  this.p.evolucao.invalidarExame(r);
               }

               info(pl, "Todas as zonas de casa privada de " + r.nome + " foram limpas.");
            } else {
               Location lPriv = pl.getLocation();
               if (this.p.reinos.reinoEm(lPriv.getWorld().getName(), lPriv.getBlockX(), lPriv.getBlockZ()) != r) {
                  info(pl, "Fique dentro da sua casa no território de " + r.nome + ".");
                  return;
               }

               int raioCasa = 10;
               if (a.length > 1) {
                  try {
                     raioCasa = Math.max(4, Math.min(30, Integer.parseInt(a[1])));
                  } catch (NumberFormatException var26) {
                     info(pl, "Use /reino casaprivada <4 a 30> ou /reino casaprivada limpar.");
                     return;
                  }
               }

               if (r.casasPrivadas.size() >= 12) {
                  info(pl, "Limite de 12 casas privadas por reino. Use /reino casaprivada limpar.");
                  return;
               }

               r.casasPrivadas.add(lPriv.getBlockX() + "," + lPriv.getBlockY() + "," + lPriv.getBlockZ() + "," + raioCasa);
               this.p.armazem.salvar();
               if (this.p.evolucao != null) {
                  this.p.evolucao.invalidarExame(r);
               }

               for (int angx = 0; angx < 24; angx++) {
                  double rad = angx * (Math.PI / 12);
                  Location pt = new Location(lPriv.getWorld(), lPriv.getX() + Math.cos(rad) * raioCasa, lPriv.getY() + 1.2, lPriv.getZ() + Math.sin(rad) * raioCasa);
                  pl.spawnParticle(Particle.END_ROD, pt, 1, 0.05, 0.1, 0.05, 0.0);
               }

               info(pl, "Casa privada marcada (raio " + raioCasa + " blocos)! Nenhum cidadão vai morar, dormir nem fazer horta/curral aqui dentro.");
            }
            break;
         case "cultivo":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano marca o cultivo marinho.");
               return;
            }

            Location lxxxx = pl.getLocation();
            if (this.p.reinos.reinoEm(lxxxx.getWorld().getName(), lxxxx.getBlockX(), lxxxx.getBlockZ()) != r || !HabitatCidadao.submerso(lxxxx)) {
               info(pl, "Marque o cultivo dentro da água e do seu território.");
               return;
            }

            r.cultivoMarinho = lxxxx.getBlockX() + "," + lxxxx.getBlockY() + "," + lxxxx.getBlockZ();
            this.p.armazem.salvar();
            info(pl, "Cultivo marinho marcado: 9×9, até 6 blocos acima/abaixo. Plante algas; fazendeiros e coletores Tritões colhem o topo e preservam a base.");
            break;
         case "pedreira":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano marca a pedreira.");
               return;
            }

            Location lPed = pl.getLocation();
            boolean pedreiraFora = Trabalho.apenasFora(r, "minerador");
            if (pedreiraFora) {
               Location cReino = this.p.vida.centro(r);
               int margem = this.p.trabalho != null ? this.p.trabalho.margemExterna() : Trabalho.MARGEM_EXTERNA_PADRAO;
               double distPed = cReino == null || !lPed.getWorld().equals(cReino.getWorld())
                  ? Double.MAX_VALUE
                  : Math.hypot(lPed.getX() - cReino.getX(), lPed.getZ() - cReino.getZ());
               Dados.Reino donoPed = this.p.reinos.reinoEm(lPed.getWorld().getName(), lPed.getBlockX(), lPed.getBlockZ());
               if (!Trabalho.alvoPermitidoNaZona(distPed, r.raio(), true, margem) || donoPed != null && donoPed != r || this.p.bloqueadoNoSpawn(pl, lPed)) {
                  info(pl, "Com minerador em modo fora, marque a pedreira fora do território (até " + margem + " blocos da borda, fora de outros reinos e do Spawn).");
                  return;
               }
            } else if (this.p.reinos.reinoEm(lPed.getWorld().getName(), lPed.getBlockX(), lPed.getBlockZ()) != r) {
               info(pl, "A pedreira precisa ficar dentro do seu território.");
               return;
            }

            r.pedreira = lPed.getBlockX() - 3 + "," + (lPed.getBlockY() - 1) + "," + (lPed.getBlockZ() - 3);
            r.pedreiraFundo = lPed.getBlockY() - 13;
            msg(pl, new Reinos.R(true, "Pedreira marcada: 7x7 centrada aqui, até 12 blocos de profundidade. Os mineradores vão cavar só dentro dela."));
            break;
         case "trabalho":
            this.trabalho(pl, r, a);
            break;
         case "acelerar":
            this.acelerarObra(pl, a, 1);
            break;
         case "expandir":
            if (r == null) {
               info(pl, "Você não tem reino.");
               return;
            }

            double custoPorBloco = this.p.getConfig().getDouble("reinos.expansao-custo-por-bloco", 10.0)
               * (this.p.senado != null ? this.p.senado.multCustoExpansao() : 1.0);
            int raioMax = this.p.getConfig().getInt("reinos.raio-maximo", 250);
            if (a.length < 2) {
               info(
                  pl, "Raio atual de " + r.nome + ": " + r.raio() + " blocos (base " + r.raioBase() + " + " + r.raioExtra + " manual · máx. " + raioMax + ")."
               );
               pl.sendMessage(
                  Component.text(
                     "Use /reino expandir <blocos> (" + Diplomacia.fmt(custoPorBloco) + " coroas por bloco de raio; ex.: /reino expandir 10).",
                     NamedTextColor.YELLOW
                  )
               );
               return;
            }

            int blocos;
            try {
               blocos = Integer.parseInt(a[1]);
            } catch (NumberFormatException var25) {
               info(pl, "Informe um número inteiro de blocos. Ex.: /reino expandir 10");
               return;
            }

            boolean gratis = a.length >= 3 && a[2].equalsIgnoreCase("gratis") && pl.hasPermission("reinos.admin");
            int raioSpawn = this.p.raioSpawnProtegido();
            World wr = Bukkit.getWorld(r.mundo);
            if (raioSpawn > 0 && !gratis && !pl.hasPermission("reinos.admin.territorio") && wr != null && wr.getEnvironment() == Environment.NORMAL) {
               Location sp = wr.getSpawnLocation();
               double distCentro = Math.hypot(r.x - sp.getBlockX(), r.z - sp.getBlockZ());
               if (distCentro < r.raio() + blocos + raioSpawn) {
                  msg(pl, new Reinos.R(false, "Essa expansão invadiria a área protegida do Spawn (" + raioSpawn + " blocos)."));
                  break;
               }
            }

            Reinos.R resExp = this.p.reinos.expandir(pl.getUniqueId(), blocos, custoPorBloco, raioMax, gratis);
            msg(pl, resExp);
            if (resExp.ok()) {
               World w = Bukkit.getWorld(r.mundo);
               if (w != null && w.equals(pl.getWorld())) {
                  int novoRaio = r.raio();
                  int py = pl.getLocation().getBlockY();

                  for (int ang = 0; ang < 360; ang += 6) {
                     double rad = Math.toRadians(ang);
                     double px = r.x + 0.5 + Math.cos(rad) * novoRaio;
                     double pz = r.z + 0.5 + Math.sin(rad) * novoRaio;
                     if (Math.hypot(px - pl.getLocation().getX(), pz - pl.getLocation().getZ()) <= 96.0) {
                        w.spawnParticle(Particle.HAPPY_VILLAGER, px, py + 1.2, pz, 2, 0.2, 0.6, 0.2, 0.0);
                     }
                  }

                  pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 1.2F);
               }
            }
            break;
         case "evoluir":
            if (r == null || !pl.getUniqueId().equals(r.dono)) {
               info(pl, "Só o soberano pode evoluir o reino.");
               return;
            }

            this.p.materiais.solicitar(r, true);
            if (!this.p.materiais.automatica(r)) {
               info(
                  pl,
                  "Pedido de evolução salvo: o reino sobe para "
                     + Regras.nomeNivel(r.nivel + 1)
                     + " após cumprir os requisitos e os cidadãos concluírem a obra."
               );
               this.p.evolucao.comando(pl, r, "requisitos", a);
            } else {
               info(
                  pl, this.p.materiais.estado(r) + " O pedido fica salvo e começa quando os requisitos estiverem prontos e os cidadãos concluírem o trabalho."
               );
            }
            break;
         case "convidar":
            if (a.length < 2) {
               info(pl, "Use /reino convidar <jogador>");
               return;
            }

            Player alvo = Bukkit.getPlayerExact(a[1]);
            if (alvo == null) {
               info(pl, "Jogador não está online.");
               return;
            }

            Reinos.R resConv = this.p.reinos.convidar(pl.getUniqueId(), alvo.getUniqueId());
            msg(pl, resConv);
            if (resConv.ok()) {
               info(alvo, pl.getName() + " te convidou para " + r.nome + ". Use /reino entrar " + r.id);
            }
            break;
         case "entrar":
            if (a.length < 2) {
               info(pl, "Use /reino entrar <reino>");
               return;
            }

            Dados.Reino alvoR = this.p.armazem.reinos.get(a[1].toLowerCase(Locale.ROOT));
            Dados.Jogador eu = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
            Raca racaReino = alvoR != null && !alvoR.npc ? this.p.vida.racaDo(alvoR) : null;
            boolean muda = this.p.reinos.umaRacaPorReino
               && racaReino != null
               && eu.raca != racaReino
               && eu.reino == null
               && alvoR.convites.contains(pl.getUniqueId());
            if (!muda || a.length > 2 && a[2].equalsIgnoreCase("confirmar")) {
               Reinos.R entrada = this.p.reinos.entrar(pl.getUniqueId(), pl.getName(), a[1].toLowerCase(Locale.ROOT));
               msg(pl, entrada);
               if (entrada.ok() && muda) {
                  eu.raca = racaReino;
                  this.p.racas.aplicar(pl);
                  this.p.skins.aplicar(pl);
                  this.p.armazem.salvar();
                  info(pl, "Agora você é " + (eu.sexo == 'F' ? racaReino.feminino : racaReino.masculino) + ", como o resto de " + alvoR.nome + ".");
               }
               break;
            }

            info(
               pl,
               "Cada raça tem um só reino. Ao entrar em "
                  + alvoR.nome
                  + " você vira "
                  + (eu.sexo == 'F' ? racaReino.feminino : racaReino.masculino)
                  + " (a raça do reino). Sua classe, seu nível e seus itens continuam. Para confirmar: /reino entrar "
                  + alvoR.id
                  + " confirmar"
            );
            return;
         case "sair":
            msg(pl, this.p.reinos.sair(pl.getUniqueId()));
            break;
         case "lista":
            info(pl, "Reinos do mundo:");

            for (Dados.Reino o : this.p.armazem.reinos.values()) {
               pl.sendMessage(Component.text("• " + o.nome + " (" + Regras.nomeNivel(o.nivel) + ")" + (o.npc ? " [NPC]" : ""), NamedTextColor.YELLOW));
            }
            break;
         case "traidor":
            if (r == null || !pl.getUniqueId().equals(r.dono) || a.length < 2) {
               info(pl, "Use /reino traidor <membro> (só o soberano).");
               return;
            }

            OfflinePlayer opTraidor = Bukkit.getOfflinePlayer(a[1]);
            Dados.Jogador t = this.p.armazem.jogadores.get(opTraidor.getUniqueId());
            if (t == null || !r.id.equals(t.reino)) {
               info(pl, "Esse jogador não é do seu reino.");
               return;
            }

            t.traidor = true;
            r.membros.remove(t.id);
            t.reino = null;
            Bukkit.broadcast(Component.text("» " + a[1] + " foi expulso de " + r.nome + " e marcado como [Traidor].", NamedTextColor.RED));
            break;
         default:
            info(
               pl,
               "/reino fundar|info|hut|moradia|requisitos|obra|acelerar|trabalho|molde|ajudantes|cidadaos|recolher|depositar|retirar|tesouro|vender|comprar|evoluir|convidar|entrar|sair|lista|traidor|festa|impostos|investigar|espiao|rumores|pedreira|borda|mapa|roca"
            );
      }
   }

   private void trabalho(Player pl, Dados.Reino r, String[] a) {
      if (r == null) {
         info(pl, "Você não tem reino.");
      } else if (a.length < 2) {
         pl.sendMessage(Component.text("── Trabalho dos cidadãos de " + r.nome + " ──", NamedTextColor.GOLD));
         for (String atv : Trabalho.ATIVIDADES) {
            boolean fora = Trabalho.apenasFora(r, atv);
            pl.sendMessage(
               Component.text("• " + atv + " (" + Trabalho.rotuloAtividade(atv) + "): ", NamedTextColor.YELLOW)
                  .append(Component.text(fora ? "Apenas fora do reino" : "Livre", fora ? NamedTextColor.GOLD : NamedTextColor.GREEN))
            );
         }
         pl.sendMessage(Component.text("Alterar (soberano): /reino trabalho <atividade|todas> <fora|livre>", NamedTextColor.GRAY));
      } else if (!pl.getUniqueId().equals(r.dono)) {
         msg(pl, new Reinos.R(false, "Só o soberano pode alterar as regras de trabalho dos cidadãos."));
      } else if (a.length < 3) {
         info(pl, "Use /reino trabalho <" + String.join("|", Trabalho.ATIVIDADES) + "|todas> <fora|livre>");
      } else {
         String modo = a[2].toLowerCase(Locale.ROOT);
         boolean colocarFora;
         if (modo.equals("fora")) {
            colocarFora = true;
         } else if (modo.equals("livre")) {
            colocarFora = false;
         } else {
            msg(pl, new Reinos.R(false, "Modo inválido: use 'fora' ou 'livre'."));
            return;
         }

         String alvo = a[1].toLowerCase(Locale.ROOT);
         if (alvo.equals("todas") || alvo.equals("tudo")) {
            if (colocarFora) {
               r.trabalhoFora.addAll(Trabalho.ATIVIDADES);
            } else {
               r.trabalhoFora.clear();
            }

            if (this.p.trabalho != null) {
               this.p.trabalho.reconfigurar(r);
            }

            this.p.armazem.salvar();
            msg(
               pl,
               new Reinos.R(
                  true,
                  colocarFora
                     ? "Todas as atividades dos cidadãos agora ocorrem apenas fora do território de " + r.nome + "."
                     : "Todas as atividades dos cidadãos voltaram para o modo Livre em " + r.nome + "."
               )
            );
         } else {
            String canon = Trabalho.normalizarAtividade(alvo);
            if (canon == null) {
               msg(pl, new Reinos.R(false, "Atividade desconhecida. Disponíveis: " + String.join(", ", Trabalho.ATIVIDADES) + " (ou todas)."));
               return;
            }

            if (colocarFora) {
               r.trabalhoFora.add(canon);
            } else {
               r.trabalhoFora.remove(canon);
            }

            if (this.p.trabalho != null) {
               this.p.trabalho.reconfigurar(r);
            }

            this.p.armazem.salvar();
            msg(
               pl,
               new Reinos.R(
                  true,
                  Trabalho.rotuloAtividade(canon)
                     + " definido como: "
                     + (colocarFora ? "Apenas fora do reino (margem externa de até " + (this.p.trabalho != null ? this.p.trabalho.margemExterna() : 28) + " blocos)." : "Livre (dentro do território).")
               )
            );
         }
      }
   }

   private void acelerarObra(Player pl, String[] a, int argOffset) {
      Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
      if (r == null) {
         msg(pl, new Reinos.R(false, "Você não tem reino."));
      } else {
         String arg = a.length > argOffset ? a[argOffset].toLowerCase(Locale.ROOT) : "";
         boolean instantaneo = arg.equals("instantaneo") || arg.equals("instantâneo") || arg.equals("instant");
         if (!arg.isEmpty() && !instantaneo) {
            info(pl, "Use /acelerar (ou /reino acelerar)" + (pl.hasPermission("reinos.admin") ? " [instantaneo]" : ""));
         } else if (instantaneo && !pl.hasPermission("reinos.admin")) {
            msg(pl, new Reinos.R(false, "Só administradores podem usar o modo instantâneo."));
         } else {
            boolean emConstrutor = this.p.construtor != null && this.p.construtor.emObra(r);
            boolean emEvolucao = this.p.evolucao != null && this.p.evolucao.emObra(r);
            boolean emAmpliacao = this.p.materiais != null && this.p.materiais.emAmpliacao(r);
            if (!emConstrutor && !emEvolucao && !emAmpliacao) {
               msg(pl, new Reinos.R(false, "Nenhuma obra em andamento em " + r.nome + " para acelerar."));
            } else if (instantaneo) {
               boolean jaInst = (!emConstrutor || this.p.construtor.estaInstantanea(r))
                  && (!emEvolucao || this.p.evolucao.estaInstantanea(r))
                  && (!emAmpliacao || this.p.materiais.estaInstantanea(r));
               if (jaInst) {
                  info(pl, "A obra atual de " + r.nome + " já está em modo instantâneo.");
                  return;
               }

               if (emConstrutor) {
                  this.p.construtor.acelerar(r, 1, true);
               }
               if (emEvolucao) {
                  this.p.evolucao.acelerar(r, 1, true);
               }
               if (emAmpliacao) {
                  this.p.materiais.acelerar(r, 1, true);
               }

               pl.playSound(pl.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8F, 1.4F);
               for (UUID u : r.membros) {
                  Player m = Bukkit.getPlayer(u);
                  if (m != null) {
                     m.sendMessage(Component.text("⚡ [Admin] " + pl.getName() + " ativou conclusão instantânea segura na obra de " + r.nome + "!", NamedTextColor.AQUA));
                  }
               }
            } else {
               boolean jaAcel = (!emConstrutor || this.p.construtor.estaAcelerada(r))
                  && (!emEvolucao || this.p.evolucao.estaAcelerada(r))
                  && (!emAmpliacao || this.p.materiais.estaAcelerada(r));
               if (jaAcel) {
                  info(pl, "A obra atual de " + r.nome + " já está acelerada! Nenhuma coroa extra foi cobrada.");
                  return;
               }

               double custo = Math.max(0.0, this.p.getConfig().getDouble("construcoes.aceleracao.custo-coroas", 10.0));
               int mult = Math.max(2, this.p.getConfig().getInt("construcoes.aceleracao.multiplicador", 5));
               int base = Math.max(1, this.p.getConfig().getInt("construcoes.blocos-por-etapa", 12));
               int teto = Math.max(10, Math.min(250, this.p.getConfig().getInt("construcoes.aceleracao.teto-blocos-por-tick", 60)));
               long intervalo = Math.max(1L, this.p.getConfig().getLong("construcoes.intervalo-ticks", 4L));
               int efetivo = Construtor.calcularBlocosPorEtapa(base, mult, teto);
               Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
               if (custo > 0.0 && j.coroas + 1.0E-6 < custo) {
                  msg(
                     pl,
                     new Reinos.R(
                        false,
                        "Saldo insuficiente: acelerar a obra custa "
                           + Diplomacia.fmt(custo)
                           + " coroas (seu saldo: "
                           + Diplomacia.fmt(j.coroas)
                           + " coroas)."
                     )
                  );
                  return;
               }

               boolean ativou = false;
               if (emConstrutor && this.p.construtor.acelerar(r, mult, false)) {
                  ativou = true;
               }
               if (emEvolucao && this.p.evolucao.acelerar(r, mult, false)) {
                  ativou = true;
               }
               if (emAmpliacao && this.p.materiais.acelerar(r, mult, false)) {
                  ativou = true;
               }

               if (!ativou) {
                  info(pl, "A obra atual de " + r.nome + " já está acelerada!");
                  return;
               }

               if (custo > 0.0) {
                  j.coroas = Math.max(0.0, j.coroas - custo);
               }

               pl.playSound(pl.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8F, 1.3F);
               String detalheVel = (emConstrutor || emEvolucao) ? " (" + efetivo + " blocos/" + intervalo + "t)" : "";
               String aviso = "⚡ "
                  + pl.getName()
                  + " acelerou a obra de "
                  + r.nome
                  + " em "
                  + mult
                  + "x"
                  + detalheVel
                  + (custo > 0.0 ? " (-" + Diplomacia.fmt(custo) + " coroas)." : ".");
               for (UUID u : r.membros) {
                  Player m = Bukkit.getPlayer(u);
                  if (m != null) {
                     m.sendMessage(Component.text(aviso, NamedTextColor.GREEN));
                  }
               }
            }
         }
      }
   }

   private void espiao(Player pl, String[] a) {
      Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
      Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
      String sub = a.length == 0 ? "lista" : a[0].toLowerCase(Locale.ROOT);
      if (sub.equals("enviar")) {
         if (meu != null && a.length >= 2) {
            Dados.Reino alvo = this.achar(a[1]);
            if (alvo == null) {
               info(pl, "Reino não encontrado.");
            } else {
               msg(pl, this.p.intrigas.enviarEspiao(pl.getUniqueId(), meu, alvo, j.classe));
            }
         } else {
            info(pl, "Use /espiao enviar <reino> (você precisa ter um reino).");
         }
      } else if (meu == null) {
         info(pl, "Você não tem reino.");
      } else {
         long t = this.p.armazem.agora();
         info(pl, "Espiões de " + meu.nome + ":");

         for (Dados.Espiao e : this.p.armazem.espioes) {
            if (e.origem.equals(meu.id)) {
               Dados.Reino alvo = this.p.armazem.reinos.get(e.alvo);
               String estado = t < e.chegou
                  ? "a caminho (chega em " + Regras.duracao(e.chegou - t) + ")"
                  : (t < e.chegou + 172800000L && !e.duplo ? "disfarçado, ganhando confiança" : "ativo (" + e.acoes + " ações)");
               pl.sendMessage(
                  Component.text("• em " + (alvo == null ? "?" : alvo.nome) + (e.duplo ? " [agente duplo]" : "") + ": " + estado, NamedTextColor.YELLOW)
               );
            }
         }

         info(pl, "Relatórios e rumores: /reino rumores");
      }
   }

   private void coroas(Player pl, String[] a) {
      Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
      if (a.length >= 3 && a[0].equalsIgnoreCase("dar")) {
         if (!pl.hasPermission("reinos.admin")) {
            info(pl, "Apenas administradores podem usar /coroas dar.");
         } else {
            double v;
            try {
               v = Double.parseDouble(a[2].replace(',', '.'));
            } catch (NumberFormatException var9) {
               info(pl, "Valor inválido.");
               return;
            }

            if (Double.isFinite(v) && !(v <= 0.0)) {
               if (!a[1].equalsIgnoreCase("todos")) {
                  Player alvo = Bukkit.getPlayerExact(a[1]);
                  if (alvo != null) {
                     this.p.armazem.jogador(alvo.getUniqueId(), alvo.getName()).coroas += v;
                     msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para " + alvo.getName() + "."));
                     info(alvo, "✦ Você recebeu +" + Diplomacia.fmt(v) + " coroas!");
                  } else {
                     for (Dados.Jogador x : this.p.armazem.jogadores.values()) {
                        if (x.nome != null && x.nome.equalsIgnoreCase(a[1])) {
                           x.coroas += v;
                           msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para " + x.nome + " (offline)."));
                           return;
                        }
                     }

                     info(pl, "Jogador não encontrado: " + a[1]);
                  }
               } else {
                  int qtd = 0;

                  for (Dados.Jogador xx : this.p.armazem.jogadores.values()) {
                     xx.coroas += v;
                     qtd++;
                  }

                  for (Player on : Bukkit.getOnlinePlayers()) {
                     if (!this.p.armazem.jogadores.containsKey(on.getUniqueId())) {
                        this.p.armazem.jogador(on.getUniqueId(), on.getName()).coroas += v;
                        qtd++;
                     }

                     info(on, "✦ Você recebeu +" + Diplomacia.fmt(v) + " coroas!");
                  }

                  msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para todos (" + qtd + " jogadores)."));
               }
            } else {
               info(pl, "Use /coroas dar <jogador|todos> <valor>");
            }
         }
      } else if (a.length >= 3 && a[0].equalsIgnoreCase("pagar")) {
         Player alvo = Bukkit.getPlayerExact(a[1]);

         double vx;
         try {
            vx = Double.parseDouble(a[2].replace(',', '.'));
         } catch (NumberFormatException var10) {
            info(pl, "Valor inválido.");
            return;
         }

         if (alvo == null || !Double.isFinite(vx) || vx <= 0.0) {
            info(pl, "Use /coroas pagar <jogador online> <valor>");
         } else if (j.coroas < vx) {
            msg(pl, new Reinos.R(false, "Você só tem " + Diplomacia.fmt(j.coroas) + " coroas."));
         } else {
            j.coroas -= vx;
            this.p.armazem.jogador(alvo.getUniqueId(), alvo.getName()).coroas += vx;
            msg(pl, new Reinos.R(true, "Pagou " + Diplomacia.fmt(vx) + " coroas a " + alvo.getName() + "."));
            info(alvo, pl.getName() + " te pagou " + Diplomacia.fmt(vx) + " coroas.");
         }
      } else {
         info(pl, "Você tem " + Diplomacia.fmt(j.coroas) + " coroas. (/coroas pagar <jogador> <valor>)");
      }
   }

   private Dados.Reino achar(String nome) {
      if (nome == null) {
         return null;
      } else {
         Dados.Reino r = this.p.armazem.reinos.get(nome.toLowerCase(Locale.ROOT));
         if (r != null) {
            return r;
         } else {
            for (Dados.Reino o : this.p.armazem.reinos.values()) {
               if (o.nome.equalsIgnoreCase(nome)) {
                  return o;
               }
            }

            return null;
         }
      }
   }

   private void diplomacia(Player pl, String[] a) {
      if ((a.length == 0 || a[0].equalsIgnoreCase("menu")) && this.p.diplomaciaGui != null) {
         this.p.diplomaciaGui.abrirLista(pl);
      } else {
         Diplomacia d = this.p.diplomacia;
         Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
         String sub = a.length == 0 ? "lista" : a[0].toLowerCase(Locale.ROOT);
         Dados.Reino alvo = a.length > 1 ? this.achar(a[1]) : null;
         if (sub.equals("lista")) {
            info(pl, "Reinos e relações" + (meu == null ? "" : " com " + meu.nome) + ":");

            for (Dados.Reino o : this.p.armazem.reinos.values()) {
               if (o != meu) {
                  String rel = meu == null ? "" : " · " + d.relacao(meu, o).name().toLowerCase(Locale.ROOT);
                  String rep = meu != null && o.npc ? " · reputação " + d.rep(o, meu) : "";
                  String tipo = o.npc ? " [NPC " + o.racaNpc.masculino + ", " + o.personalidade.nome + "]" : "";
                  pl.sendMessage(Component.text("• " + o.nome + " (" + Regras.nomeNivel(o.nivel) + ")" + tipo + rel + rep, NamedTextColor.YELLOW));
               }
            }
         } else if (meu == null) {
            info(pl, "Você precisa de um reino para fazer diplomacia.");
         } else {
            boolean soberano = pl.getUniqueId().equals(meu.dono);
            if (alvo == null) {
               info(pl, "/diplomacia lista | aliar|guerra|paz|aceitar|romper|presente|missao <reino> [valor]");
            } else if (!soberano && !sub.equals("missao")) {
               info(pl, "Só o soberano conduz a diplomacia.");
            } else if (sub.equals("guerra")) {
               this.p.confirmacaoDiplomacia.guerra(pl, alvo, () -> pl.closeInventory());
            } else if (sub.equals("romper")) {
               this.p.confirmacaoDiplomacia.romper(pl, alvo, () -> pl.closeInventory());
            } else {
               Reinos.R r = switch (sub) {
                  case "aliar" -> alvo.npc ? d.pedirAliancaNpc(meu, alvo) : d.propor(meu, alvo, "alianca");
                  case "paz" -> alvo.npc ? d.pedirPazNpc(meu, alvo, a.length > 2 && a[2].equalsIgnoreCase("pagar")) : d.propor(meu, alvo, "paz");
                  case "aceitar" -> d.aceitar(meu, alvo);
                  case "presente" -> a.length > 2
                     ? d.pagar(meu, alvo, Integer.parseInt(a[2]))
                     : new Reinos.R(false, "Use /diplomacia presente <reino> <coroas>");
                  case "missao" -> alvo.npc
                     ? (
                        a.length > 2 && a[2].equalsIgnoreCase("cumprir")
                           ? d.cumprirMissao(meu, alvo)
                           : new Reinos.R(
                              true,
                              "Missão de "
                                 + alvo.nome
                                 + ": entregar "
                                 + alvo.missaoQtd
                                 + " de "
                                 + alvo.missaoCat
                                 + " (recompensa "
                                 + alvo.missaoRecompensa
                                 + " coroas). /diplomacia missao "
                                 + alvo.id
                                 + " cumprir"
                           )
                     )
                     : new Reinos.R(false, "Só reinos NPC dão missões.");
                  default -> new Reinos.R(false, "Ação desconhecida.");
               };
               msg(pl, r);
               if (r.ok() && sub.equals("missao") && a.length > 2 && a[2].equalsIgnoreCase("cumprir")) {
                  this.p.aventura.evento(pl, "encomenda");
               }

               if (!r.ok() || !sub.equals("aceitar") && (!sub.equals("aliar") || !alvo.npc)) {
                  if (r.ok() && !alvo.npc && (sub.equals("aliar") || sub.equals("paz")) && this.p.diplomaciaGui != null) {
                     this.p.diplomaciaGui.notificarProposta(meu, alvo, sub.equals("paz") ? "paz" : "alianca");
                  }
               } else {
                  Bukkit.broadcast(Component.text("» " + r.msg(), NamedTextColor.GOLD));
               }

               if (r.ok() && !alvo.npc && (sub.equals("aliar") || sub.equals("paz"))) {
                  Player outro = alvo.dono == null ? null : Bukkit.getPlayer(alvo.dono);
                  if (outro != null) {
                     info(outro, meu.nome + " propõe " + (sub.equals("paz") ? "paz" : "aliança") + ". /diplomacia aceitar " + meu.id);
                  }
               }
            }
         }
      }
   }

   private void casar(Player pl, String[] a) {
      String sub = a.length == 0 ? "info" : a[0].toLowerCase(Locale.ROOT);
      UUID u = pl.getUniqueId();
      switch (sub) {
         case "pedir":
            if (a.length < 2) {
               info(pl, "Use /casar pedir <jogador>");
               return;
            }

            Player alvo = Bukkit.getPlayerExact(a[1]);
            if (alvo == null) {
               info(pl, "A pessoa precisa estar online.");
               return;
            }

            Reinos.R resxxx = this.p.reinos.pedir(u, alvo.getUniqueId());
            msg(pl, resxxx);
            if (resxxx.ok()) {
               info(alvo, pl.getName() + " pediu você em casamento! /casar aceitar ou /casar recusar");
            }
            break;
         case "aceitar":
            Reinos.R resxx = this.p.reinos.aceitar(u);
            msg(pl, resxx);
            if (resxx.ok()) {
               Dados.Casamento cx = this.p.armazem.casamentoDe(u);
               Bukkit.broadcast(
                  Component.text(
                     "» " + this.p.armazem.jogadores.get(cx.a).nome + " e " + pl.getName() + " se casaram! " + resxx.msg(), NamedTextColor.LIGHT_PURPLE
                  )
               );
            }
            break;
         case "recusar":
            msg(pl, this.p.reinos.recusar(u));
            break;
         case "nobre":
            msg(pl, this.p.reinos.casarComNobre(u));
            break;
         case "divorciar":
            Reinos.R resx = this.p.reinos.divorciar(u);
            msg(pl, resx);
            if (resx.ok()) {
               Bukkit.broadcast(Component.text("» " + pl.getName() + " se divorciou.", NamedTextColor.GRAY));
            }
            break;
         case "herdeiro":
            Reinos.R res = this.p.reinos.herdeiro(u);
            msg(pl, res);
            if (res.ok()) {
               Bukkit.broadcast(Component.text("» Um herdeiro nasceu na família de " + pl.getName() + "!", NamedTextColor.LIGHT_PURPLE));
            }
            break;
         case "caso":
            if (a.length < 2) {
               info(pl, "Use /casar caso <reino NPC>");
               return;
            }

            msg(pl, this.p.intrigas.iniciarCaso(u, this.achar(a[1])));
            break;
         case "terminar":
            msg(pl, this.p.intrigas.terminarCaso(u));
            break;
         case "legitimar":
            if (a.length < 2) {
               info(pl, "Use /casar legitimar <nome do bastardo>");
               return;
            }

            msg(pl, this.p.intrigas.legitimar(u, String.join(" ", Arrays.copyOfRange(a, 1, a.length))));
            break;
         case "intrigas":
            Dados.Casamento c = this.p.armazem.casamentoDe(u);
            if (c == null) {
               info(pl, "Você não é casado.");
               return;
            }

            boolean nova;
            if (c.a.equals(u)) {
               c.intrigasA = !c.intrigasA;
               nova = c.intrigasA;
            } else {
               c.intrigasB = !c.intrigasB;
               nova = c.intrigasB;
            }

            info(
               pl,
               "Você "
                  + (nova ? "ligou" : "desligou")
                  + " as intrigas de casamento. "
                  + (c.intrigasLigadas() ? "Estão ativas: casos secretos com nobres NPC são possíveis." : "Só ficam ativas quando os dois cônjuges ligarem.")
            );
            break;
         case "tp":
            if (this.p.casamentoBuffs != null) {
               this.p.casamentoBuffs.teleportarConjuge(pl);
            }
            break;
         case "alianca":
         case "aliança":
            if (this.p.casamentoBuffs != null) {
               this.p.casamentoBuffs.entregarAlianca(pl);
            }
            break;
         default:
            Dados.Casamento cx = this.p.armazem.casamentoDe(u);
            if (cx == null) {
               info(pl, "Solteiro(a). /casar pedir <jogador> ou /casar nobre");
               return;
            }

            String conj = cx.b == null ? cx.nobreNpc : Objects.requireNonNullElse(this.p.armazem.jogadores.get(cx.outro(u)).nome, "?");
            info(pl, "Casado(a) com " + conj + " há " + Regras.duracao(this.p.armazem.agora() - cx.desde) + ".");

            for (Dados.Herdeiro h : cx.herdeiros) {
               pl.sendMessage(
                  Component.text(
                     "• "
                        + h.nome()
                        + (h.bastardo() ? " [bastardo]" : "")
                        + ", "
                        + h.raca().nome(h.sexo())
                        + " ("
                        + h.traco()
                        + ") — "
                        + Regras.faseVida(h.nascido(), this.p.armazem.agora()).name().toLowerCase(Locale.ROOT),
                     NamedTextColor.YELLOW
                  )
               );
            }
      }
   }

   private boolean admin(CommandSender s, String[] a) {
      if (!s.hasPermission("reinos.admin")) {
         s.sendMessage("Sem permissão.");
         return true;
      } else {
         String var4 = a.length == 0 ? "ajuda" : a[0].toLowerCase(Locale.ROOT);
         switch (var4) {
            case "verificar":
               new Verificar(this.p, s).rodar();
               break;
            case "testerotina":
               new TesteRotina(this.p).rodar(s);
               break;
            case "caravana":
               int dist = 0;
               int fim = a.length;
               if (a.length > 2 && a[a.length - 1].matches("\\d+")) {
                  dist = Integer.parseInt(a[a.length - 1]);
                  fim--;
               }

               Dados.Reino alvox = fim > 1
                  ? this.acharReinoAdmin(String.join(" ", Arrays.copyOfRange(a, 1, fim)))
                  : (s instanceof Player xx ? this.p.armazem.reinoDe(xx.getUniqueId()) : null);
               if (alvox == null) {
                  s.sendMessage("Uso: /reinos caravana <reino> [distancia]");
               } else {
                  String erro = this.p.eventos.enviarCaravana(alvox, null, dist);
                  s.sendMessage(erro == null ? "Caravana enviada para " + alvox.nome + "." : erro);
               }
               break;
            case "pedidos":
               Dados.Reino alvo = a.length > 1
                  ? this.acharReinoAdmin(String.join(" ", Arrays.copyOfRange(a, 1, a.length)))
                  : (s instanceof Player x ? this.p.armazem.reinoDe(x.getUniqueId()) : null);
               if (alvo == null) {
                  s.sendMessage("Uso: /reinos pedidos <reino>");
               } else {
                  List<Entity> cid = this.p.vida.entidades(alvo, "cidadao");
                  this.p.eventos.gerarPedidos(alvo, cid, Math.floorDiv(this.p.armazem.agora(), 86400000L));
                  s.sendMessage("Pedidos renovados em " + alvo.nome + " (" + Math.min(cid.size(), this.p.eventos.pedidosPorDia()) + ").");
               }
               break;
            case "autoteste":
               new AutoTeste(this.p).rodar(s);
               break;
            case "testevida":
               new TesteVida(this.p).rodar(s);
               break;
            case "tempo":
               if (a.length < 2) {
                  s.sendMessage("Use /reinos tempo <dias> (avança o relógio do plugin, para testes)");
                  return true;
               }

               this.p.armazem.deslocamento = this.p.armazem.deslocamento + (long)(Double.parseDouble(a[1]) * 8.64E7);
               s.sendMessage("Relógio do REINOS avançado. Deslocamento total: " + Regras.duracao(this.p.armazem.deslocamento));
               break;
            case "resetar":
               if (a.length < 2) {
                  return true;
               }

               OfflinePlayer op = Bukkit.getOfflinePlayer(a[1]);
               Dados.Jogador j = this.p.armazem.jogadores.get(op.getUniqueId());
               if (j != null) {
                  j.raca = null;
                  j.classe = null;
               }

               if (op.getPlayer() != null) {
                  this.p.racas.aplicar(op.getPlayer());
                  this.p.menus.abrirRacas(op.getPlayer());
               }

               s.sendMessage("Origem de " + a[1] + " resetada.");
               break;
            case "salvar":
               this.p.armazem.salvar();
               s.sendMessage("Salvo.");
               break;
            case "npc":
               for (Dados.Reino o2 : this.p.diplomacia.npcs()) {
                  s.sendMessage(" - " + o2.id + " " + o2.racaNpc + " " + o2.personalidade + " em " + o2.x + "," + o2.y + "," + o2.z);
               }

               this.p.vida.garantirNpcs(Bukkit.getWorlds().get(0), o -> s.sendMessage(" + criado " + o.id + " " + o.racaNpc + " " + o.personalidade));
               break;
            case "raid":
               Dados.Reino npc = a.length > 2 ? this.achar(a[1]) : null;
               Dados.Reino alvoRaid = a.length > 2 ? this.achar(a[2]) : null;
               if (npc == null || alvoRaid == null) {
                  s.sendMessage("Use /reinos raid <npc> <reino>");
                  return true;
               }

               String id = this.p.vida.iniciarRaid(npc, alvoRaid);
               s.sendMessage(id == null ? "O território de " + alvoRaid.nome + " não está carregado." : "Raid iniciada: " + id);
               break;
            case "tique":
               List<Diplomacia.Evento> ev = this.p.tiqueMundo();
               s.sendMessage("Tique do mundo: " + ev.size() + " eventos.");
               break;
            case "sincronizar":
               this.p.vida.sincronizar();
               s.sendMessage("Cidadãos sincronizados.");
               break;
            case "reconstruir":
               if (a.length < 2) {
                  s.sendMessage("Use: /reinos reconstruir <reino NPC>");
                  return true;
               }

               String nome = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
               Dados.Reino r = this.p.armazem.reinos.values().stream().filter(xx -> xx.nome.equalsIgnoreCase(nome)).findFirst().orElse(null);
               if (r == null || !r.npc) {
                  s.sendMessage("Reino NPC não encontrado: " + nome);
                  return true;
               }

               if (r.aldeiaReal) {
                  s.sendMessage(r.nome + " mora numa aldeia do próprio mundo; não há obra para refazer.");
                  return true;
               }

               r.casasConstruidas = -1;
               s.sendMessage("Reconstruindo a aldeia de " + r.nome + "...");
               this.p.construtor.reconstruir(r, () -> s.sendMessage("Aldeia de " + r.nome + " reconstruída."));
               break;
            case "pack":
               ServidorPack sp = this.p.servidorPack;
               s.sendMessage(
                  sp.externo()
                     ? "Pack externo (config pack.url)."
                     : (sp.ativo() ? "Pack servido pelo próprio plugin na porta " + sp.porta() + "." : "Servidor do pack desligado.")
               );
               s.sendMessage("SHA-1: " + sp.sha1());
               if (s instanceof Player pl) {
                  s.sendMessage("Seu link: " + sp.url(pl));
                  this.p.aguardandoPack.add(pl.getUniqueId());
                  pl.closeInventory();
                  pl.setResourcePack(sp.url(pl), sp.sha1(), false);
                  s.sendMessage("Pack reenviado para você.");
               }
               break;
            case "recarregar":
               this.p.reloadConfig();
               if (this.p.pixQr != null) {
                  this.p.pixQr.recarregar();
               }

               s.sendMessage("config.yml recarregada.");
               break;
            case "pix":
               String subPix = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
               if (subPix.equals("recarregar")) {
                  this.p.reloadConfig();
                  this.p.pixQr.recarregar();
                  s.sendMessage("QR Code Pix recarregado.");
               } else if (subPix.equals("colocar") && s instanceof Player pl) {
                  s.sendMessage(this.p.pixQr.colocarOndeOlha(pl));
               } else if (subPix.equals("spawn") && s instanceof Player pl) {
                  s.sendMessage(this.p.pixQr.colocarNoSpawn(pl));
               } else {
                  s.sendMessage("Use /reinos pix <colocar|spawn|recarregar>");
               }
               break;
            default:
               s.sendMessage(
                  "/reinos autoteste | testevida | tempo <dias> | resetar <jogador> | salvar | recarregar | npc | raid <npc> <reino> | tique | sincronizar | pack | reconstruir <npc>"
               );
         }

         this.p.armazem.salvar();
         return true;
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
      if (a.length == 2 && cmd.getName().equalsIgnoreCase("reino")) {
         if (a[0].equalsIgnoreCase("trabalho")) {
            List<String> ops = new ArrayList<>(Trabalho.ATIVIDADES);
            ops.add("todas");
            return ops.stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         if (a[0].equalsIgnoreCase("acelerar")) {
            return s.hasPermission("reinos.admin")
               ? List.of("instantaneo").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList()
               : List.of();
         }

         if (a[0].equalsIgnoreCase("base")) {
            return List.of("anterior", "proxima", "confirmar", "cancelar").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         if (a[0].equalsIgnoreCase("estoque")) {
            return List.of("definir", "area", "menu", "remover").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         if (a[0].equalsIgnoreCase("eclipse")) {
            return List.of("listar", "modo", "raio").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         if (a[0].equalsIgnoreCase("bairro")) {
            return List.of("listar", "criar", "remover", "limpar").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         if (a[0].equalsIgnoreCase("casaprivada") || a[0].equalsIgnoreCase("minhacasa")) {
            return List.of("10", "20", "30", "limpar").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
         }

         String ult = a[1].toLowerCase(Locale.ROOT);
         List<String> l = Evolucao.sugestoes(a[0].toLowerCase(Locale.ROOT), 1);
         if (!l.isEmpty()) {
            return l.stream().filter(xx -> xx.startsWith(ult)).toList();
         }
      }

      if (a.length == 3 && cmd.getName().equalsIgnoreCase("reino") && a[0].equalsIgnoreCase("bairro")) {
         String subB = a[1].toLowerCase(Locale.ROOT);
         String pref = a[2].toLowerCase(Locale.ROOT);
         if (subB.equals("remover") || subB.equals("apagar")) {
            Dados.Reino rTab = s instanceof Player plTab ? this.p.armazem.reinoDe(plTab.getUniqueId()) : null;
            if (rTab != null) {
               return rTab.todosBairrosCidadaos().keySet().stream().filter(xx -> xx.startsWith(pref)).toList();
            }
            return List.of();
         }
         if (subB.equals("criar") || subB.equals("adicionar")) {
            return List.of("centro", "norte", "sul", "porto", "vila").stream().filter(xx -> xx.startsWith(pref)).toList();
         }
         return List.of("10", "20", "30", "40").stream().filter(xx -> xx.startsWith(pref)).toList();
      }

      if (a.length == 4 && cmd.getName().equalsIgnoreCase("reino") && a[0].equalsIgnoreCase("bairro")
         && (a[1].equalsIgnoreCase("criar") || a[1].equalsIgnoreCase("adicionar"))) {
         return List.of("10", "20", "30", "40").stream().filter(xx -> xx.startsWith(a[3].toLowerCase(Locale.ROOT))).toList();
      }

      if (a.length == 3 && cmd.getName().equalsIgnoreCase("reino") && a[0].equalsIgnoreCase("trabalho")) {
         return List.of("fora", "livre").stream().filter(xx -> xx.startsWith(a[2].toLowerCase(Locale.ROOT))).toList();
      }

      if (a.length == 2 && cmd.getName().equalsIgnoreCase("reinos") && a[0].equalsIgnoreCase("pix")) {
         return List.of("colocar", "spawn", "recarregar").stream().filter(xx -> xx.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
      } else if (a.length != 1) {
         return null;
      } else {
         String var10 = cmd.getName().toLowerCase(Locale.ROOT);

         List<String> op = switch (var10) {
            case "reino" -> List.of(
               "fundar",
               "info",
               "necessidades",
               "reunir",
               "estoque",
               "hut",
               "monumentos",
               "festival",
               "diplomacia",
               "guerra",
               "aliados",
               "expandir",
               "painel",
               "poderes",
               "ranking",
               "casa",
               "requisitos",
               "obra",
               "acelerar",
               "trabalho",
               "molde",
               "ajudantes",
               "projeto",
               "pedidos",
               "cronica",
               "obras",
               "construir",
               "base",
               "cidadaos",
               "recolher",
               "moradia",
               "depositar",
               "retirar",
               "tesouro",
               "vender",
               "comprar",
               "evoluir",
               "convidar",
               "entrar",
               "sair",
               "lista",
               "traidor",
               "festa",
               "impostos",
               "cota",
               "mercador",
               "bairro",
               "borda",
               "mapa",
               "roca",
               "casaprivada",
               "minhacasa",
               "eclipse",
               "investigar",
               "espiao",
               "rumores",
               "pedreira",
               "cultivo",
               "defesas",
               "camuflagem"
            );
            case "espiao" -> List.of("enviar", "lista");
            case "diplomacia" -> List.of("menu", "lista", "aliar", "guerra", "paz", "aceitar", "romper", "presente", "missao");
            case "coroas" -> List.of("pagar", "dar");
            case "casar" -> List.of(
               "pedir", "aceitar", "recusar", "nobre", "divorciar", "herdeiro", "intrigas", "caso", "terminar", "legitimar", "tp", "alianca", "info"
            );
            case "reinos" -> List.of(
               "verificar",
               "autoteste",
               "testevida",
               "tempo",
               "resetar",
               "salvar",
               "recarregar",
               "npc",
               "raid",
               "tique",
               "sincronizar",
               "pack",
               "reconstruir",
               "caravana",
               "pedidos",
               "testerotina",
               "pix"
            );
            case "origem" -> List.of("classe", "skin", "salao", "sair");
            case "acelerar" -> s.hasPermission("reinos.admin") ? List.of("instantaneo") : List.of();
            case "titulo" -> s instanceof Player x ? this.p.eventos.titulosTab(x) : List.of();
            default -> List.of();
         };
         return op.stream().filter(xx -> xx.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
      }
   }

   private Dados.Reino acharReinoAdmin(String nome) {
      for (Dados.Reino r : this.p.armazem.reinos.values()) {
         if (r.nome.equalsIgnoreCase(nome)) {
            return r;
         }
      }

      return null;
   }
}
