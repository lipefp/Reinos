/*
 * Decompiled with CFR 0.152.
 */
package br.reinos;

import br.reinos.AutoTeste;
import br.reinos.ReinosPlugin;
import br.reinos.TesteVida;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.regras.Intriga;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Reinos;
import br.reinos.servico.ServidorPack;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Comandos
implements CommandExecutor,
TabCompleter {
    private final ReinosPlugin p;

    public Comandos(ReinosPlugin p) {
        this.p = p;
    }

    private static void msg(CommandSender s, Reinos.R r) {
        s.sendMessage(Component.text(r.msg(), (TextColor)(r.ok() ? NamedTextColor.GREEN : NamedTextColor.RED)));
    }

    private static void info(CommandSender s, String t) {
        s.sendMessage(Component.text(t, (TextColor)NamedTextColor.GOLD));
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String c = cmd.getName().toLowerCase(Locale.ROOT);
        if (c.equals("reinos")) {
            return this.admin(s, a);
        }
        if (!(s instanceof Player)) {
            s.sendMessage("Use este comando dentro do jogo.");
            return true;
        }
        Player pl = (Player)s;
        if (!c.equals("origem") && !c.equals("pix") && this.p.salao.dentro(pl)) { pl.sendMessage("Conclua sua origem ou use /origem sair antes de jogar."); return true; }
        switch (c) {
            case "origem": {
                Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
                if (a.length > 0 && a[0].equalsIgnoreCase("sair")) { if (!j.escolheuOrigem() && !pl.hasPermission("reinos.admin")) { pl.sendMessage("Escolha sua raça e classe para sair do Salão."); break; } this.p.provador.fechar(pl); this.p.salao.sair(pl); break; }
                if (a.length > 0 && a[0].equalsIgnoreCase("salao")) { this.p.salao.entrar(pl); break; }
                if (a.length > 1 && a[0].equalsIgnoreCase("skin") && j.raca != null) {
                    boolean propria = a[1].equalsIgnoreCase("propria") || a[1].equalsIgnoreCase("pr\u00f3pria");
                    this.p.skins.usarPropria(pl, propria);
                    Comandos.info(pl, propria ? "Voltou para a sua skin da conta." : "Voc\u00ea est\u00e1 com a skin da sua ra\u00e7a.");
                    break;
                }
                if (a.length > 0 && a[0].equalsIgnoreCase("classe") && j.raca != null) {
                    this.p.menus.abrirClasses(pl);
                    break;
                }
                if (!j.escolheuOrigem() || pl.hasPermission("reinos.admin")) {
                    this.p.menus.abrirRacas(pl);
                    break;
                }
                Comandos.info(pl, "Sua ra\u00e7a \u00e9 definitiva. Para trocar de classe use /origem classe.");
                break;
            }
            case "habilidades": {
                this.habilidades(pl);
                break;
            }
            case "titulo": {
                this.p.eventos.comandoTitulo(pl, a);
                break;
            }
            case "pix": {
                this.p.pixQr.mostrarNoChat(pl);
                break;
            }
            case "reino": {
                if (a.length > 0 && (a[0].equalsIgnoreCase("cronica") || a[0].equalsIgnoreCase("crônica"))) { this.p.eventos.comandoCronica(pl, a); break; }
                if (a.length > 0 && a[0].equalsIgnoreCase("pedidos")) { this.p.eventos.comandoPedidos(pl); break; }
                this.reino(pl, a);
                break;
            }
            case "casar": {
                this.casar(pl, a);
                break;
            }
            case "coroas": {
                this.coroas(pl, a);
                break;
            }
            case "diplomacia": {
                this.diplomacia(pl, a);
                break;
            }
            case "espiao": {
                this.espiao(pl, a);
            }
        }
        this.p.armazem.salvar();
        return true;
    }

    private void habilidades(Player pl) {
        Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
        if (j == null || j.classe == null) {
            Comandos.info(pl, "Voc\u00ea ainda n\u00e3o escolheu uma classe (/origem).");
            return;
        }
        Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
        int nivel = r == null ? 1 : r.nivel;
        Comandos.info(pl,"Poder racial: /poder ou agache + clique esquerdo no ar · Missões: /missoes · Melhorias: /talentos");
        Comandos.info(pl, "\u2014 " + j.classe.nome + " (" + j.classe.papel + ") \u2014");
        for (int k = 1; k <= 3; ++k) {
            boolean ok = Regras.habilidadeLiberada(k, nivel, j.aventura.nivel());
            pl.sendMessage(Component.text(k + ". " + j.classe.habilidades[k - 1] + " \u2014 " + Classe.COMANDOS[k - 1] + (ok ? "" : "  (libera com " + Regras.requisitoHabilidade(k) + ")"), (TextColor)(ok ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY)));
        }
    }

    private void reino(Player pl, String[] a) {
        String sub = a.length == 0 ? "info" : a[0].toLowerCase(Locale.ROOT);
        Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
        switch (sub) {
            case "painel": { this.p.painel.alternar(pl); break; }
            case "ranking": { this.p.painel.ranking(pl, a); break; }
            case "casa": { this.p.casa.voltar(pl); break; }
            case "borda": case "fronteira": { this.p.borda.comando(pl, a); break; }
            case "mapa": { this.p.borda.mapa(pl); break; }
            case "projeto":
            case "obras": { Comandos.info(pl, r == null ? "Você não tem reino." : "Obras de "+r.nome+": "+this.p.materiais.estado(r)); break; }
            case "requisitos":
            case "obra":
            case "molde":
            case "ajudantes": {
                this.p.evolucao.comando(pl, r, a[0].toLowerCase(java.util.Locale.ROOT), a);
                break;
            }
            case "construir": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) { Comandos.info(pl,"Só o soberano pode iniciar a aldeia automática."); break; }
                if (!this.p.materiais.automatica(r)) { Comandos.info(pl,"Neste servidor os jogadores constroem o reino. Os trabalhadores ajudam: /reino obra, /reino molde, /reino ajudantes. O que falta: /reino requisitos"); break; }
                this.p.materiais.solicitar(r,false);
                Comandos.info(pl,this.p.materiais.estado(r));break;
            }
            case "base": {
                this.p.previaBase.comando(pl,a.length>1?a[1]:"ajuda");break;
            }
            case "fundar": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /reino fundar <nome>");
                    return;
                }
                Location l = pl.getLocation();
                int raioSpawn = this.p.raioSpawnProtegido();
                if (raioSpawn > 0 && !pl.hasPermission("reinos.admin.territorio") && l.getWorld().getEnvironment() == org.bukkit.World.Environment.NORMAL && !l.getWorld().getName().equals(br.reinos.servico.Salao.MUNDO)) {
                    int distSpawn = this.p.distanciaDoSpawn(l);
                    if (distSpawn < raioSpawn) {
                        Comandos.msg(pl, new Reinos.R(false, "Muito perto do Spawn! Afaste-se pelo menos " + raioSpawn + " blocos do Spawn para fundar um reino (você está a " + distSpawn + ")."));
                        break;
                    }
                }
                Reinos.R fundacao = this.p.reinos.fundar(pl.getUniqueId(), pl.getName(), String.join(" ", Arrays.copyOfRange(a, 1, a.length)), l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
                Comandos.msg(pl, fundacao);
                if (fundacao.ok()) {
                    Dados.Reino novo = this.p.armazem.reinoDe(pl.getUniqueId());
                    Comandos.info(pl, "Reino fundado! Nada foi construído automaticamente — agora construa no seu território:");
                    if (novo != null && this.p.evolucao != null) {
                        this.p.evolucao.comando(pl, novo, "requisitos", new String[]{"requisitos"});
                    }
                    Comandos.info(pl, "Dica: consulte a qualquer hora com /reino requisitos (e use /reino obra, /reino molde ou /reino ajudantes).");
                }
                break;
            }
            case "info": {
                String reg;
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino. /reino fundar <nome> ou aceite um convite com /reino entrar <reino>.");
                    return;
                }
                this.p.reinos.produzir(r);
                Comandos.info(pl, "\u2014 " + r.nome + " \u00b7 " + Regras.nomeNivel(r.nivel) + " \u2014");
                pl.sendMessage(Component.text("Cidad\u00e3os: " + r.cidadaos() + " \u00b7 Territ\u00f3rio: " + r.raio() + " blocos" + (r.raioExtra > 0 ? " (+" + r.raioExtra + " manual)" : "") + " \u00b7 Membros: " + r.membros.size(), (TextColor)NamedTextColor.YELLOW));
                if (this.p.estoqueBau != null && r.bauEstoque != null) {
                    Map<String, Integer> noBau = this.p.estoqueBau.conteudoBau(r);
                    pl.sendMessage(Component.text("Ba\u00fa de Estoque (" + r.bauEstoque + "): " + noBau + (r.estoque.isEmpty() ? "" : " \u00b7 pendente: " + r.estoque), (TextColor)NamedTextColor.GRAY));
                } else {
                    pl.sendMessage(Component.text("Estoque (use /reino estoque mirando num ba\u00fa!): " + String.valueOf(r.estoque), (TextColor)NamedTextColor.GRAY));
                }
                LinkedHashMap pronta = new LinkedHashMap();
                r.producao.forEach((k, v) -> {
                    if (v >= 1.0) {
                        pronta.put(k, (int)Math.floor(v));
                    }
                });
                pl.sendMessage(Component.text("Produ\u00e7\u00e3o pronta (use /reino recolher): " + String.valueOf(pronta), (TextColor)NamedTextColor.GRAY));
                pl.sendMessage(Component.text("Próximo nível (" + Regras.nomeNivel(r.nivel + 1) + "): " + p.materiais.estado(r), NamedTextColor.AQUA));
                this.p.intrigas.povo(r);
                double impEf = br.reinos.regras.EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
                pl.sendMessage(Component.text("Povo: felicidade " + r.lealdade + "% (" + Intriga.humor(r.lealdade) + ", tende a " + this.p.intrigas.alvoLealdade(r) + "%) \u00b7 cota " + r.cotaVila + "% vila/" + (100 - r.cotaVila) + "% cidad\u00e3o \u00b7 impostos " + r.taxa + "x (" + Diplomacia.fmt(impEf) + " coroas/h)", (TextColor)NamedTextColor.LIGHT_PURPLE));
                if (this.p.fazendas != null) {
                    int[] hc = this.p.fazendas.contarEstruturas(r);
                    pl.sendMessage(Component.text("Casas dos cidad\u00e3os: " + hc[0] + " horta(s), " + hc[1] + " curral(is) \u00b7 reserva pessoal: " + (r.reservaCidadaos.isEmpty() ? "{}" : r.reservaCidadaos.toString()), (TextColor)NamedTextColor.GRAY));
                }
                Map<String, Integer> feito = this.p.trabalho.feito.get(r.id);
                if (feito != null && !feito.isEmpty()) {
                    pl.sendMessage(Component.text("Trabalho dos cidad\u00e3os desde que o servidor ligou: " + String.valueOf(feito), (TextColor)NamedTextColor.GRAY));
                }
                if ((reg = this.p.reinos.regente(r)) == null) break;
                pl.sendMessage(Component.text("Regente: " + reg + " governa enquanto o soberano est\u00e1 ausente.", (TextColor)NamedTextColor.LIGHT_PURPLE));
                break;
            }
            case "cidadaos": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                LinkedHashMap<String, Integer> cont = new LinkedHashMap<String, Integer>();
                for (int i = 0; i < r.cidadaos(); ++i) {
                    cont.merge(Regras.profissaoDoCidadao(i, r.nivel).nome(), 1, Integer::sum);
                }
                Comandos.info(pl, "Cidad\u00e3os de " + r.nome + ": " + String.valueOf(cont));
                break;
            }
            case "estoque": {
                if (this.p.estoqueBau != null) this.p.estoqueBau.comando(pl, r, a);
                break;
            }
            case "monumentos":
            case "monumento": {
                if (this.p.monumentos != null) this.p.monumentos.abrir(pl);
                break;
            }
            case "festival":
            case "banquete": {
                if (this.p.eventosMundo != null) this.p.eventosMundo.iniciarFestival(pl);
                break;
            }
            case "necessidades":
            case "povo": {
                if (this.p.necessidades != null) this.p.necessidades.abrir(pl);
                break;
            }
            case "reunir": {
                if (!pl.getUniqueId().equals(r.dono) && !pl.hasPermission("reinos.admin")) {
                    pl.sendMessage(Component.text("Só o soberano ou um admin pode reunir os trabalhadores no centro da vila.", NamedTextColor.RED));
                    return;
                }
                int qtd = this.p.vida.reunirNoCentro(r);
                Comandos.info(pl, "✔ Todos os trabalhadores e guardas de " + r.nome + " foram desespawnados e respawnados no centro da vila (" + qtd + " moradores)!");
                break;
            }
            case "diplomacia":
            case "guerra":
            case "aliados": {
                if (this.p.diplomaciaGui != null) this.p.diplomaciaGui.abrirLista(pl);
                break;
            }
            case "recolher": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                Map<String, Integer> entrou = this.p.reinos.recolherParaEstoque(r);
                int noBau = this.p.estoqueBau != null && r.bauEstoque != null ? this.p.estoqueBau.despejarPendentes(r) : 0;
                Comandos.msg(pl, new Reinos.R(true, (r.bauEstoque != null
                        ? "Produ\u00e7\u00e3o enviada ao Ba\u00fa de Estoque (" + noBau + " itens): " + entrou
                        : "Entrou no estoque do reino: " + entrou + " (mire num ba\u00fa e use /reino estoque)")));
                break;
            }
            case "depositar": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                LinkedHashMap<String, Integer> entrou = new LinkedHashMap<String, Integer>();
                for (ItemStack it : pl.getInventory().getStorageContents()) {
                    String cat;
                    if (it == null || (cat = Regras.categoria(it.getType().name())) == null) continue;
                    if (this.p.estoqueBau != null && r.bauEstoque != null) {
                        this.p.estoqueBau.depositar(r, cat, it.getAmount());
                    } else {
                        this.p.reinos.depositar(r, cat, it.getAmount());
                    }
                    entrou.merge(cat, it.getAmount(), Integer::sum);
                    it.setAmount(0);
                }
                Comandos.msg(pl, new Reinos.R(!entrou.isEmpty(), (String)(entrou.isEmpty() ? "Nada no invent\u00e1rio serve ao reino (madeira, pedra, comida, ferro, ouro...)." : "Depositado" + (r.bauEstoque != null ? " no Ba\u00fa de Estoque: " : ": ") + String.valueOf(entrou))));
                break;
            }
            case "retirar": {
                if (r == null || a.length < 3) {
                    Comandos.info(pl, "Use /reino retirar <categoria> <quantidade>");
                    return;
                }
                String cat = a[1].toLowerCase(Locale.ROOT);
                String mat = Regras.ITEM_DA_CATEGORIA.get(cat);
                if (mat == null) {
                    Comandos.info(pl, "Categorias: " + String.valueOf(Regras.ITEM_DA_CATEGORIA.keySet()));
                    return;
                }
                int pedidoQtd = Math.max(0, Integer.parseInt(a[2]));
                int qtd = this.p.estoqueBau != null && r.bauEstoque != null
                        ? this.p.estoqueBau.retirar(r, cat, pedidoQtd)
                        : this.p.reinos.retirar(r, cat, pedidoQtd);
                if (qtd > 0) {
                    pl.getInventory().addItem(new ItemStack(Material.valueOf(mat), qtd)).values().forEach(sobra -> pl.getWorld().dropItem(pl.getLocation(), (ItemStack)sobra));
                }
                Comandos.msg(pl, new Reinos.R(qtd > 0, "Retirou " + qtd + " de " + cat + "."));
                break;
            }
            case "tesouro": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                this.p.reinos.produzir(r);
                Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
                if (a.length >= 3) {
                    double v2;
                    try {
                        v2 = Double.parseDouble(a[2].replace(',', '.'));
                    }
                    catch (NumberFormatException e) {
                        Comandos.info(pl, "Valor inv\u00e1lido.");
                        return;
                    }
                    if (!Double.isFinite(v2) || v2 <= 0.0) {
                        return;
                    }
                    if (a[1].equalsIgnoreCase("depositar")) {
                        if (j.coroas < v2) {
                            Comandos.info(pl, "Voc\u00ea s\u00f3 tem " + Diplomacia.fmt(j.coroas) + " coroas.");
                            return;
                        }
                        j.coroas -= v2;
                        r.tesouro += v2;
                    } else if (a[1].equalsIgnoreCase("retirar")) {
                        if (!pl.getUniqueId().equals(r.dono)) {
                            Comandos.info(pl, "S\u00f3 o soberano retira do tesouro.");
                            return;
                        }
                        if (r.tesouro < v2) {
                            Comandos.info(pl, "O tesouro s\u00f3 tem " + Diplomacia.fmt(r.tesouro) + ".");
                            return;
                        }
                        r.tesouro -= v2;
                        j.coroas += v2;
                    }
                }
                double impHora = br.reinos.regras.EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
                Comandos.info(pl, "Tesouro de " + r.nome + ": " + Diplomacia.fmt(r.tesouro) + " coroas (impostos: " + Diplomacia.fmt(impHora) + "/hora com taxa " + r.taxa + "x). Suas: " + Diplomacia.fmt(j.coroas));
                break;
            }
            case "vender": 
            case "comprar": {
                if (r == null || a.length < 4) {
                    Comandos.info(pl, "Use /reino " + sub + " <reino NPC> <categoria> <quantidade>");
                    return;
                }
                if (!pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano negocia o estoque do reino.");
                    return;
                }
                Dados.Reino npc = this.achar(a[1]);
                if (npc == null || !npc.npc) {
                    Comandos.info(pl, "Reino NPC n\u00e3o encontrado (/diplomacia lista).");
                    return;
                }
                int q = Integer.parseInt(a[3]);
                Reinos.R troca=sub.equals("vender") ? this.p.diplomacia.venderDoEstoque(r, npc, a[2].toLowerCase(Locale.ROOT), q) : this.p.diplomacia.comprarParaEstoque(r, npc, a[2].toLowerCase(Locale.ROOT), q);
                Comandos.msg(pl,troca);if(troca.ok())this.p.aventura.evento(pl,"mercado");
                break;
            }
            case "festa": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano d\u00e1 festas.");
                    return;
                }
                Reinos.R res = this.p.intrigas.festa(r);
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Bukkit.broadcast(Component.text("\u00bb " + res.msg(), (TextColor)NamedTextColor.GOLD));
                break;
            }
            case "impostos": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano ajusta os impostos (/reino impostos [0,5 a 2,0]).");
                    return;
                }
                if (a.length < 2) {
                    if (this.p.mercadorVila != null) this.p.mercadorVila.abrirGestao(pl, r);
                    return;
                }
                try {
                    Comandos.msg(pl, this.p.intrigas.taxa(r, Double.parseDouble(a[1].replace(',', '.'))));
                }
                catch (NumberFormatException e) {
                    Comandos.info(pl, "Valor inv\u00e1lido. Use /reino impostos <0,5 a 2,0> ou /reino impostos para abrir o painel.");
                }
                break;
            }
            case "cota": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano ajusta a cota de recursos da vila (/reino cota [0 a 100]).");
                    return;
                }
                if (a.length < 2) {
                    if (this.p.mercadorVila != null) this.p.mercadorVila.abrirGestao(pl, r);
                    return;
                }
                try {
                    int pct = Integer.parseInt(a[1].replace("%", "").trim());
                    Comandos.msg(pl, this.p.intrigas.cota(r, pct));
                }
                catch (NumberFormatException e) {
                    Comandos.info(pl, "Informe um n\u00famero de 0 a 100 (ex.: /reino cota 40) ou /reino cota para abrir o painel.");
                }
                break;
            }
            case "mercador": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                if (!pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "Procure o Mercador de " + r.nome + " na vila (s\u00f3 o soberano pode reposicion\u00e1-lo com /reino mercador).");
                    return;
                }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
                    Comandos.info(pl, "Fique dentro do territ\u00f3rio de " + r.nome + " para posicionar o Mercador da Vila.");
                    return;
                }
                this.p.vida.posicionarMercador(r, l);
                Comandos.info(pl, "Mercador de " + r.nome + " posicionado aqui! Clique direito nele para negociar ou ajustar cota/impostos.");
                break;
            }
            case "investigar": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                Reinos.R pesquisa=this.p.intrigas.investigar(pl.getUniqueId(),r,this.p.armazem.jogador(pl.getUniqueId(),pl.getName()).classe);
                Comandos.msg(pl,pesquisa);if(pesquisa.ok())this.p.aventura.evento(pl,"investigar");
                break;
            }
            case "espiao": {
                if (r == null || a.length < 2) {
                    Comandos.info(pl, "Use /reino espiao <prender|expulsar|executar|duplo>");
                    return;
                }
                Reinos.R res = this.p.intrigas.decidir(pl.getUniqueId(), r, a[1].toLowerCase(Locale.ROOT));
                Comandos.msg(pl, res);
                if (!res.ok() || !a[1].equalsIgnoreCase("executar")) break;
                Bukkit.broadcast(Component.text("\u00bb " + res.msg(), (TextColor)NamedTextColor.DARK_RED));
                break;
            }
            case "rumores": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                Comandos.info(pl, "Rumores e relat\u00f3rios de " + r.nome + ":");
                if (r.rumores.isEmpty()) {
                    pl.sendMessage(Component.text("Nada de estranho por enquanto.", (TextColor)NamedTextColor.GRAY));
                }
                for (Dados.Rumor x : r.rumores) {
                    pl.sendMessage(Component.text("\u2022 h\u00e1 " + Regras.duracao(this.p.armazem.agora() - x.quando()) + ": " + x.texto(), (TextColor)NamedTextColor.GRAY));
                }
                break;
            }
            case "defesas":
            case "camuflagem": {
                this.p.defesas.comando(pl,sub,a.length>1?a[1]:"");break;
            }
            case "eclipse": {
                if (this.p.climaLocal != null) this.p.climaLocal.comando(pl, a);
                break;
            }
            case "bairro": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano delimita o bairro dos cidad\u00e3os (/reino bairro [raio|limpar]).");
                    return;
                }
                if (a.length > 1 && a[1].equalsIgnoreCase("limpar")) {
                    r.bairroCidadaos = null;
                    this.p.armazem.salvar();
                    if (this.p.evolucao != null) this.p.evolucao.invalidarExame(r);
                    Comandos.info(pl, "Restri\u00e7\u00e3o de bairro removida: os cidad\u00e3os podem morar em qualquer casa do territ\u00f3rio (exceto casas privadas).");
                    break;
                }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
                    Comandos.info(pl, "Fique dentro do territ\u00f3rio de " + r.nome + " para marcar o bairro dos cidad\u00e3os.");
                    return;
                }
                int raioBairro = 20;
                if (a.length > 1) {
                    try { raioBairro = Math.max(6, Math.min(80, Integer.parseInt(a[1]))); }
                    catch (NumberFormatException ex) { Comandos.info(pl, "Use /reino bairro <6 a 80> ou /reino bairro limpar."); return; }
                }
                r.bairroCidadaos = l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ() + "," + raioBairro;
                this.p.armazem.salvar();
                if (this.p.evolucao != null) this.p.evolucao.invalidarExame(r);
                // Mostra contorno com partículas
                for (int ang = 0; ang < 36; ang++) {
                    double rad = ang * (Math.PI * 2.0 / 36.0);
                    Location pt = new Location(l.getWorld(), l.getX() + Math.cos(rad) * raioBairro, l.getY() + 1.2, l.getZ() + Math.sin(rad) * raioBairro);
                    pl.spawnParticle(org.bukkit.Particle.HAPPY_VILLAGER, pt, 2, 0.1, 0.2, 0.1);
                }
                Comandos.info(pl, "Bairro dos cidad\u00e3os marcado aqui com raio de " + raioBairro + " blocos! Os villagers s\u00f3 v\u00e3o morar em casas dentro desta \u00e1rea. (/reino bairro limpar para desfazer)");
                break;
            }
            case "roca":
            case "fazendacomunitaria": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano marca a ro\u00e7a comunit\u00e1ria (/reino roca [raio|realocar|limpar]).");
                    return;
                }
                String op = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                if (op.equals("limpar")) {
                    r.rocaComunitaria = null;
                    this.p.armazem.salvar();
                    Comandos.info(pl, "Ro\u00e7a comunit\u00e1ria desmarcada: as hortas e currais novos voltam a nascer perto de cada casa.");
                    break;
                }
                if (op.equals("realocar")) {
                    if (r.rocaComunitaria == null) { Comandos.info(pl, "Marque a ro\u00e7a primeiro com /reino roca [raio]."); return; }
                    int n = this.p.fazendas == null ? 0 : this.p.fazendas.esquecerFazendas(r);
                    Comandos.info(pl, "Os cidad\u00e3os v\u00e3o montar " + (n == 0 ? "as hortas e currais" : "de novo " + n + " hortas/currais") + " na ro\u00e7a, um de cada vez. Os antigos ficam no lugar: quebre se quiser (os animais tamb\u00e9m s\u00e3o seus).");
                    break;
                }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
                    Comandos.info(pl, "Fique dentro do territ\u00f3rio de " + r.nome + " para marcar a ro\u00e7a.");
                    return;
                }
                int raioRoca = 12;
                if (!op.isEmpty()) {
                    try { raioRoca = Math.max(5, Math.min(30, Integer.parseInt(op))); }
                    catch (NumberFormatException ex) { Comandos.info(pl, "Use /reino roca <5 a 30>, /reino roca realocar ou /reino roca limpar."); return; }
                }
                r.rocaComunitaria = l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ() + "," + raioRoca;
                this.p.armazem.salvar();
                for (int ang = 0; ang < 36; ang++) {
                    double rad = ang * (Math.PI * 2.0 / 36.0);
                    Location pt = new Location(l.getWorld(), l.getX() + Math.cos(rad) * raioRoca, l.getY() + 1.2, l.getZ() + Math.sin(rad) * raioRoca);
                    pl.spawnParticle(org.bukkit.Particle.COMPOSTER, pt, 3, 0.1, 0.2, 0.1);
                }
                Comandos.info(pl, "Ro\u00e7a comunit\u00e1ria marcada aqui (raio " + raioRoca + ")! Hortas e currais novos dos cidad\u00e3os s\u00f3 nascem dentro dela, em ch\u00e3o de grama plano. Para mudar as que j\u00e1 existem: /reino roca realocar.");
                break;
            }
            case "casaprivada":
            case "minhacasa": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                if (a.length > 1 && a[1].equalsIgnoreCase("limpar")) {
                    if (!pl.getUniqueId().equals(r.dono)) {
                        Comandos.info(pl, "S\u00f3 o soberano pode limpar todas as casas privadas.");
                        return;
                    }
                    r.casasPrivadas.clear();
                    this.p.armazem.salvar();
                    if (this.p.evolucao != null) this.p.evolucao.invalidarExame(r);
                    Comandos.info(pl, "Todas as zonas de casa privada de " + r.nome + " foram limpas.");
                    break;
                }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
                    Comandos.info(pl, "Fique dentro da sua casa no territ\u00f3rio de " + r.nome + ".");
                    return;
                }
                int raioCasa = 10;
                if (a.length > 1) {
                    try { raioCasa = Math.max(4, Math.min(30, Integer.parseInt(a[1]))); }
                    catch (NumberFormatException ex) { Comandos.info(pl, "Use /reino casaprivada <4 a 30> ou /reino casaprivada limpar."); return; }
                }
                if (r.casasPrivadas.size() >= 12) {
                    Comandos.info(pl, "Limite de 12 casas privadas por reino. Use /reino casaprivada limpar.");
                    return;
                }
                r.casasPrivadas.add(l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ() + "," + raioCasa);
                this.p.armazem.salvar();
                if (this.p.evolucao != null) this.p.evolucao.invalidarExame(r);
                for (int ang = 0; ang < 24; ang++) {
                    double rad = ang * (Math.PI * 2.0 / 24.0);
                    Location pt = new Location(l.getWorld(), l.getX() + Math.cos(rad) * raioCasa, l.getY() + 1.2, l.getZ() + Math.sin(rad) * raioCasa);
                    pl.spawnParticle(org.bukkit.Particle.END_ROD, pt, 1, 0.05, 0.1, 0.05, 0.0);
                }
                Comandos.info(pl, "Casa privada marcada (raio " + raioCasa + " blocos)! Nenhum cidad\u00e3o vai morar, dormir nem fazer horta/curral aqui dentro.");
                break;
            }
            case "cultivo": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) { Comandos.info(pl, "Só o soberano marca o cultivo marinho."); return; }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r || !br.reinos.servico.HabitatCidadao.submerso(l)) {
                    Comandos.info(pl, "Marque o cultivo dentro da água e do seu território."); return;
                }
                r.cultivoMarinho = l.getBlockX()+","+l.getBlockY()+","+l.getBlockZ();
                p.armazem.salvar();
                Comandos.info(pl, "Cultivo marinho marcado: 9×9, até 6 blocos acima/abaixo. Plante algas; fazendeiros e coletores Tritões colhem o topo e preservam a base.");
                break;
            }
            case "pedreira": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano marca a pedreira.");
                    return;
                }
                Location l = pl.getLocation();
                if (this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ()) != r) {
                    Comandos.info(pl, "A pedreira precisa ficar dentro do seu territ\u00f3rio.");
                    return;
                }
                r.pedreira = l.getBlockX() - 3 + "," + (l.getBlockY() - 1) + "," + (l.getBlockZ() - 3);
                r.pedreiraFundo = l.getBlockY() - 13;
                Comandos.msg(pl, new Reinos.R(true, "Pedreira marcada: 7x7 centrada aqui, at\u00e9 12 blocos de profundidade. Os mineradores v\u00e3o cavar s\u00f3 dentro dela."));
                break;
            }
            case "expandir": {
                if (r == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
                    return;
                }
                double custoPorBloco = this.p.getConfig().getDouble("reinos.expansao-custo-por-bloco", 10.0)
                        * (this.p.senado != null ? this.p.senado.multCustoExpansao() : 1.0);
                int raioMax = this.p.getConfig().getInt("reinos.raio-maximo", 250);
                if (a.length < 2) {
                    Comandos.info(pl, "Raio atual de " + r.nome + ": " + r.raio() + " blocos (base " + r.raioBase() + " + " + r.raioExtra + " manual · m\u00e1x. " + raioMax + ").");
                    pl.sendMessage(Component.text("Use /reino expandir <blocos> (" + Diplomacia.fmt(custoPorBloco) + " coroas por bloco de raio; ex.: /reino expandir 10).", NamedTextColor.YELLOW));
                    return;
                }
                int blocos;
                try {
                    blocos = Integer.parseInt(a[1]);
                } catch (NumberFormatException e) {
                    Comandos.info(pl, "Informe um n\u00famero inteiro de blocos. Ex.: /reino expandir 10");
                    return;
                }
                boolean gratis = a.length >= 3 && a[2].equalsIgnoreCase("gratis") && pl.hasPermission("reinos.admin");
                int raioSpawn = this.p.raioSpawnProtegido();
                org.bukkit.World wr = Bukkit.getWorld(r.mundo);
                if (raioSpawn > 0 && !gratis && !pl.hasPermission("reinos.admin.territorio") && wr != null && wr.getEnvironment() == org.bukkit.World.Environment.NORMAL) {
                    Location sp = wr.getSpawnLocation();
                    double distCentro = Math.hypot(r.x - sp.getBlockX(), r.z - sp.getBlockZ());
                    if (distCentro < (double)(r.raio() + blocos + raioSpawn)) {
                        Comandos.msg(pl, new Reinos.R(false, "Essa expansão invadiria a área protegida do Spawn (" + raioSpawn + " blocos)."));
                        break;
                    }
                }
                Reinos.R res = this.p.reinos.expandir(pl.getUniqueId(), blocos, custoPorBloco, raioMax, gratis);
                Comandos.msg(pl, res);
                if (res.ok()) {
                    org.bukkit.World w = Bukkit.getWorld(r.mundo);
                    if (w != null && w.equals(pl.getWorld())) {
                        int novoRaio = r.raio();
                        int py = pl.getLocation().getBlockY();
                        for (int ang = 0; ang < 360; ang += 6) {
                            double rad = Math.toRadians(ang);
                            double px = r.x + 0.5 + Math.cos(rad) * novoRaio;
                            double pz = r.z + 0.5 + Math.sin(rad) * novoRaio;
                            if (Math.hypot(px - pl.getLocation().getX(), pz - pl.getLocation().getZ()) <= 96.0) {
                                w.spawnParticle(org.bukkit.Particle.HAPPY_VILLAGER, px, py + 1.2, pz, 2, 0.2, 0.6, 0.2, 0);
                            }
                        }
                        pl.playSound(pl.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
                    }
                }
                break;
            }
            case "evoluir": {
                if (r == null || !pl.getUniqueId().equals(r.dono)) {
                    Comandos.info(pl, "S\u00f3 o soberano pode evoluir o reino.");
                    return;
                }
                this.p.materiais.solicitar(r,true);
                if (!this.p.materiais.automatica(r)) { Comandos.info(pl,"Pedido de evolução salvo: o reino sobe para " + br.reinos.regras.Regras.nomeNivel(r.nivel + 1) + " após cumprir os requisitos e os cidadãos concluírem a obra."); this.p.evolucao.comando(pl, r, "requisitos", a); break; }
                Comandos.info(pl,this.p.materiais.estado(r)+" O pedido fica salvo e começa quando os requisitos estiverem prontos e os cidadãos concluírem o trabalho.");
                break;
            }
            case "convidar": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /reino convidar <jogador>");
                    return;
                }
                Player alvo = Bukkit.getPlayerExact(a[1]);
                if (alvo == null) {
                    Comandos.info(pl, "Jogador n\u00e3o est\u00e1 online.");
                    return;
                }
                Reinos.R res = this.p.reinos.convidar(pl.getUniqueId(), alvo.getUniqueId());
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Comandos.info(alvo, pl.getName() + " te convidou para " + r.nome + ". Use /reino entrar " + r.id);
                break;
            }
            case "entrar": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /reino entrar <reino>");
                    return;
                }
                Dados.Reino alvoR = this.p.armazem.reinos.get(a[1].toLowerCase(Locale.ROOT));
                Dados.Jogador eu = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
                br.reinos.modelo.Raca racaReino = alvoR == null || alvoR.npc ? null : this.p.vida.racaDo(alvoR);
                boolean muda = this.p.reinos.umaRacaPorReino && racaReino != null && eu.raca != racaReino && eu.reino == null && alvoR.convites.contains(pl.getUniqueId());
                if (muda && !(a.length > 2 && a[2].equalsIgnoreCase("confirmar"))) {
                    Comandos.info(pl, "Cada raça tem um só reino. Ao entrar em " + alvoR.nome + " você vira " + (eu.sexo == 'F' ? racaReino.feminino : racaReino.masculino)
                            + " (a raça do reino). Sua classe, seu nível e seus itens continuam. Para confirmar: /reino entrar " + alvoR.id + " confirmar");
                    return;
                }
                Reinos.R entrada = this.p.reinos.entrar(pl.getUniqueId(), pl.getName(), a[1].toLowerCase(Locale.ROOT));
                Comandos.msg(pl, entrada);
                if (entrada.ok() && muda) {
                    eu.raca = racaReino;
                    this.p.racas.aplicar(pl);
                    this.p.skins.aplicar(pl);
                    this.p.armazem.salvar();
                    Comandos.info(pl, "Agora você é " + (eu.sexo == 'F' ? racaReino.feminino : racaReino.masculino) + ", como o resto de " + alvoR.nome + ".");
                }
                break;
            }
            case "sair": {
                Comandos.msg(pl, this.p.reinos.sair(pl.getUniqueId()));
                break;
            }
            case "lista": {
                Comandos.info(pl, "Reinos do mundo:");
                for (Dados.Reino o : this.p.armazem.reinos.values()) {
                    pl.sendMessage(Component.text("\u2022 " + o.nome + " (" + Regras.nomeNivel(o.nivel) + ")" + (o.npc ? " [NPC]" : ""), (TextColor)NamedTextColor.YELLOW));
                }
                break;
            }
            case "traidor": {
                if (r == null || !pl.getUniqueId().equals(r.dono) || a.length < 2) {
                    Comandos.info(pl, "Use /reino traidor <membro> (s\u00f3 o soberano).");
                    return;
                }
                OfflinePlayer op = Bukkit.getOfflinePlayer(a[1]);
                Dados.Jogador t = this.p.armazem.jogadores.get(op.getUniqueId());
                if (t == null || !r.id.equals(t.reino)) {
                    Comandos.info(pl, "Esse jogador n\u00e3o \u00e9 do seu reino.");
                    return;
                }
                t.traidor = true;
                r.membros.remove(t.id);
                t.reino = null;
                Bukkit.broadcast(Component.text("\u00bb " + a[1] + " foi expulso de " + r.nome + " e marcado como [Traidor].", (TextColor)NamedTextColor.RED));
                break;
            }
            default: {
                Comandos.info(pl, "/reino fundar|info|requisitos|obra|molde|ajudantes|cidadaos|recolher|depositar|retirar|tesouro|vender|comprar|evoluir|convidar|entrar|sair|lista|traidor|festa|impostos|investigar|espiao|rumores|pedreira|borda|mapa|roca");
            }
        }
    }

    private void espiao(Player pl, String[] a) {
        String sub;
        Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
        Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
        String string = sub = a.length == 0 ? "lista" : a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("enviar")) {
            if (meu == null || a.length < 2) {
                Comandos.info(pl, "Use /espiao enviar <reino> (voc\u00ea precisa ter um reino).");
                return;
            }
            Dados.Reino alvo = this.achar(a[1]);
            if (alvo == null) {
                Comandos.info(pl, "Reino n\u00e3o encontrado.");
                return;
            }
            Comandos.msg(pl, this.p.intrigas.enviarEspiao(pl.getUniqueId(), meu, alvo, j.classe));
            return;
        }
        if (meu == null) {
            Comandos.info(pl, "Voc\u00ea n\u00e3o tem reino.");
            return;
        }
        long t = this.p.armazem.agora();
        Comandos.info(pl, "Espi\u00f5es de " + meu.nome + ":");
        for (Dados.Espiao e : this.p.armazem.espioes) {
            if (!e.origem.equals(meu.id)) continue;
            Dados.Reino alvo = this.p.armazem.reinos.get(e.alvo);
            String estado = t < e.chegou ? "a caminho (chega em " + Regras.duracao(e.chegou - t) + ")" : (t < e.chegou + 172800000L && !e.duplo ? "disfar\u00e7ado, ganhando confian\u00e7a" : "ativo (" + e.acoes + " a\u00e7\u00f5es)");
            pl.sendMessage(Component.text("\u2022 em " + (alvo == null ? "?" : alvo.nome) + (e.duplo ? " [agente duplo]" : "") + ": " + estado, (TextColor)NamedTextColor.YELLOW));
        }
        Comandos.info(pl, "Relat\u00f3rios e rumores: /reino rumores");
    }

    private void coroas(Player pl, String[] a) {
        Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (a.length >= 3 && a[0].equalsIgnoreCase("dar")) {
            if (!pl.hasPermission("reinos.admin")) {
                Comandos.info(pl, "Apenas administradores podem usar /coroas dar.");
                return;
            }
            double v;
            try {
                v = Double.parseDouble(a[2].replace(',', '.'));
            } catch (NumberFormatException e) {
                Comandos.info(pl, "Valor inválido.");
                return;
            }
            if (!Double.isFinite(v) || v <= 0.0) {
                Comandos.info(pl, "Use /coroas dar <jogador|todos> <valor>");
                return;
            }
            if (a[1].equalsIgnoreCase("todos")) {
                int qtd = 0;
                for (Dados.Jogador x : this.p.armazem.jogadores.values()) {
                    x.coroas += v;
                    qtd++;
                }
                for (Player on : Bukkit.getOnlinePlayers()) {
                    if (!this.p.armazem.jogadores.containsKey(on.getUniqueId())) {
                        this.p.armazem.jogador(on.getUniqueId(), on.getName()).coroas += v;
                        qtd++;
                    }
                    Comandos.info(on, "✦ Você recebeu +" + Diplomacia.fmt(v) + " coroas!");
                }
                Comandos.msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para todos (" + qtd + " jogadores)."));
                return;
            }
            Player alvo = Bukkit.getPlayerExact(a[1]);
            if (alvo != null) {
                this.p.armazem.jogador(alvo.getUniqueId(), alvo.getName()).coroas += v;
                Comandos.msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para " + alvo.getName() + "."));
                Comandos.info(alvo, "✦ Você recebeu +" + Diplomacia.fmt(v) + " coroas!");
                return;
            }
            for (Dados.Jogador x : this.p.armazem.jogadores.values()) {
                if (x.nome != null && x.nome.equalsIgnoreCase(a[1])) {
                    x.coroas += v;
                    Comandos.msg(pl, new Reinos.R(true, "Adicionadas +" + Diplomacia.fmt(v) + " coroas para " + x.nome + " (offline)."));
                    return;
                }
            }
            Comandos.info(pl, "Jogador não encontrado: " + a[1]);
            return;
        }
        if (a.length >= 3 && a[0].equalsIgnoreCase("pagar")) {
            double v;
            Player alvo = Bukkit.getPlayerExact(a[1]);
            try {
                v = Double.parseDouble(a[2].replace(',', '.'));
            }
            catch (NumberFormatException e) {
                Comandos.info(pl, "Valor inv\u00e1lido.");
                return;
            }
            if (alvo == null || !Double.isFinite(v) || v <= 0.0) {
                Comandos.info(pl, "Use /coroas pagar <jogador online> <valor>");
                return;
            }
            if (j.coroas < v) {
                Comandos.msg(pl, new Reinos.R(false, "Voc\u00ea s\u00f3 tem " + Diplomacia.fmt(j.coroas) + " coroas."));
                return;
            }
            j.coroas -= v;
            this.p.armazem.jogador((UUID)alvo.getUniqueId(), (String)alvo.getName()).coroas += v;
            Comandos.msg(pl, new Reinos.R(true, "Pagou " + Diplomacia.fmt(v) + " coroas a " + alvo.getName() + "."));
            Comandos.info(alvo, pl.getName() + " te pagou " + Diplomacia.fmt(v) + " coroas.");
            return;
        }
        Comandos.info(pl, "Voc\u00ea tem " + Diplomacia.fmt(j.coroas) + " coroas. (/coroas pagar <jogador> <valor>)");
    }

    private Dados.Reino achar(String nome) {
        if (nome == null) {
            return null;
        }
        Dados.Reino r = this.p.armazem.reinos.get(nome.toLowerCase(Locale.ROOT));
        if (r != null) {
            return r;
        }
        for (Dados.Reino o : this.p.armazem.reinos.values()) {
            if (!o.nome.equalsIgnoreCase(nome)) continue;
            return o;
        }
        return null;
    }

    private void diplomacia(Player pl, String[] a) {
        if (a.length == 0 || a[0].equalsIgnoreCase("menu")) {
            if (this.p.diplomaciaGui != null) {
                this.p.diplomaciaGui.abrirLista(pl);
                return;
            }
        }
        Dados.Reino alvo;
        Diplomacia d = this.p.diplomacia;
        Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
        String sub = a.length == 0 ? "lista" : a[0].toLowerCase(Locale.ROOT);
        Dados.Reino reino = alvo = a.length > 1 ? this.achar(a[1]) : null;
        if (sub.equals("lista")) {
            Comandos.info(pl, "Reinos e rela\u00e7\u00f5es" + (String)(meu == null ? "" : " com " + meu.nome) + ":");
            for (Dados.Reino o : this.p.armazem.reinos.values()) {
                if (o == meu) continue;
                String rel = meu == null ? "" : " \u00b7 " + d.relacao(meu, o).name().toLowerCase(Locale.ROOT);
                String rep = meu != null && o.npc ? " \u00b7 reputa\u00e7\u00e3o " + d.rep(o, meu) : "";
                String tipo = o.npc ? " [NPC " + o.racaNpc.masculino + ", " + o.personalidade.nome + "]" : "";
                pl.sendMessage(Component.text("\u2022 " + o.nome + " (" + Regras.nomeNivel(o.nivel) + ")" + tipo + rel + rep, (TextColor)NamedTextColor.YELLOW));
            }
            return;
        }
        if (meu == null) {
            Comandos.info(pl, "Voc\u00ea precisa de um reino para fazer diplomacia.");
            return;
        }
        boolean soberano = pl.getUniqueId().equals(meu.dono);
        if (alvo == null) {
            Comandos.info(pl, "/diplomacia lista | aliar|guerra|paz|aceitar|romper|presente|missao <reino> [valor]");
            return;
        }
        if (!soberano && !sub.equals("missao")) {
            Comandos.info(pl, "S\u00f3 o soberano conduz a diplomacia.");
            return;
        }
        Reinos.R r = switch (sub) {
            case "guerra" -> d.declararGuerra(meu, alvo);
            case "aliar" -> {
                if (alvo.npc) {
                    yield d.pedirAliancaNpc(meu, alvo);
                }
                yield d.propor(meu, alvo, "alianca");
            }
            case "paz" -> {
                if (alvo.npc) {
                    yield d.pedirPazNpc(meu, alvo, a.length > 2 && a[2].equalsIgnoreCase("pagar"));
                }
                yield d.propor(meu, alvo, "paz");
            }
            case "aceitar" -> d.aceitar(meu, alvo);
            case "romper" -> d.romperAlianca(meu, alvo);
            case "presente" -> {
                if (a.length > 2) {
                    yield d.pagar(meu, alvo, Integer.parseInt(a[2]));
                }
                yield new Reinos.R(false, "Use /diplomacia presente <reino> <coroas>");
            }
            case "missao" -> {
                if (alvo.npc) {
                    if (a.length > 2 && a[2].equalsIgnoreCase("cumprir")) {
                        yield d.cumprirMissao(meu, alvo);
                    }
                    yield new Reinos.R(true, "Miss\u00e3o de " + alvo.nome + ": entregar " + alvo.missaoQtd + " de " + alvo.missaoCat + " (recompensa " + alvo.missaoRecompensa + " coroas). /diplomacia missao " + alvo.id + " cumprir");
                }
                yield new Reinos.R(false, "S\u00f3 reinos NPC d\u00e3o miss\u00f5es.");
            }
            default -> new Reinos.R(false, "A\u00e7\u00e3o desconhecida.");
        };
        Comandos.msg(pl, r);
        if(r.ok()&&sub.equals("missao")&&a.length>2&&a[2].equalsIgnoreCase("cumprir"))this.p.aventura.evento(pl,"encomenda");
        if (r.ok() && (sub.equals("guerra") || sub.equals("aceitar") || sub.equals("romper") || sub.equals("aliar") && alvo.npc)) {
            Bukkit.broadcast(Component.text("\u00bb " + r.msg(), (TextColor)(sub.equals("guerra") ? NamedTextColor.RED : NamedTextColor.GOLD)));
        } else if (r.ok() && !alvo.npc && (sub.equals("aliar") || sub.equals("paz")) && this.p.diplomaciaGui != null) {
            this.p.diplomaciaGui.notificarProposta(meu, alvo, sub.equals("paz") ? "paz" : "alianca");
        }
        if (r.ok() && !alvo.npc && (sub.equals("aliar") || sub.equals("paz"))) {
            Player outro;
            Player player = outro = alvo.dono == null ? null : Bukkit.getPlayer(alvo.dono);
            if (outro != null) {
                Comandos.info(outro, meu.nome + " prop\u00f5e " + (sub.equals("paz") ? "paz" : "alian\u00e7a") + ". /diplomacia aceitar " + meu.id);
            }
        }
    }

    private void casar(Player pl, String[] a) {
        String sub = a.length == 0 ? "info" : a[0].toLowerCase(Locale.ROOT);
        UUID u = pl.getUniqueId();
        switch (sub) {
            case "pedir": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /casar pedir <jogador>");
                    return;
                }
                Player alvo = Bukkit.getPlayerExact(a[1]);
                if (alvo == null) {
                    Comandos.info(pl, "A pessoa precisa estar online.");
                    return;
                }
                Reinos.R res = this.p.reinos.pedir(u, alvo.getUniqueId());
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Comandos.info(alvo, pl.getName() + " pediu voc\u00ea em casamento! /casar aceitar ou /casar recusar");
                break;
            }
            case "aceitar": {
                Reinos.R res = this.p.reinos.aceitar(u);
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Dados.Casamento c = this.p.armazem.casamentoDe(u);
                Bukkit.broadcast(Component.text("\u00bb " + this.p.armazem.jogadores.get((Object)c.a).nome + " e " + pl.getName() + " se casaram! " + res.msg(), (TextColor)NamedTextColor.LIGHT_PURPLE));
                break;
            }
            case "recusar": {
                Comandos.msg(pl, this.p.reinos.recusar(u));
                break;
            }
            case "nobre": {
                Comandos.msg(pl, this.p.reinos.casarComNobre(u));
                break;
            }
            case "divorciar": {
                Reinos.R res = this.p.reinos.divorciar(u);
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Bukkit.broadcast(Component.text("\u00bb " + pl.getName() + " se divorciou.", (TextColor)NamedTextColor.GRAY));
                break;
            }
            case "herdeiro": {
                Reinos.R res = this.p.reinos.herdeiro(u);
                Comandos.msg(pl, res);
                if (!res.ok()) break;
                Bukkit.broadcast(Component.text("\u00bb Um herdeiro nasceu na fam\u00edlia de " + pl.getName() + "!", (TextColor)NamedTextColor.LIGHT_PURPLE));
                break;
            }
            case "caso": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /casar caso <reino NPC>");
                    return;
                }
                Comandos.msg(pl, this.p.intrigas.iniciarCaso(u, this.achar(a[1])));
                break;
            }
            case "terminar": {
                Comandos.msg(pl, this.p.intrigas.terminarCaso(u));
                break;
            }
            case "legitimar": {
                if (a.length < 2) {
                    Comandos.info(pl, "Use /casar legitimar <nome do bastardo>");
                    return;
                }
                Comandos.msg(pl, this.p.intrigas.legitimar(u, String.join((CharSequence)" ", Arrays.copyOfRange(a, 1, a.length))));
                break;
            }
            case "intrigas": {
                boolean nova;
                Dados.Casamento c = this.p.armazem.casamentoDe(u);
                if (c == null) {
                    Comandos.info(pl, "Voc\u00ea n\u00e3o \u00e9 casado.");
                    return;
                }
                if (c.a.equals(u)) {
                    c.intrigasA = !c.intrigasA;
                    nova = c.intrigasA;
                } else {
                    c.intrigasB = !c.intrigasB;
                    nova = c.intrigasB;
                }
                Comandos.info(pl, "Voc\u00ea " + (nova ? "ligou" : "desligou") + " as intrigas de casamento. " + (c.intrigasLigadas() ? "Est\u00e3o ativas: casos secretos com nobres NPC s\u00e3o poss\u00edveis." : "S\u00f3 ficam ativas quando os dois c\u00f4njuges ligarem."));
                break;
            }
            case "tp": {
                if (this.p.casamentoBuffs != null) this.p.casamentoBuffs.teleportarConjuge(pl);
                break;
            }
            case "alianca":
            case "alian\u00e7a": {
                if (this.p.casamentoBuffs != null) this.p.casamentoBuffs.entregarAlianca(pl);
                break;
            }
            default: {
                Dados.Casamento c = this.p.armazem.casamentoDe(u);
                if (c == null) {
                    Comandos.info(pl, "Solteiro(a). /casar pedir <jogador> ou /casar nobre");
                    return;
                }
                String conj = c.b == null ? c.nobreNpc : Objects.requireNonNullElse(this.p.armazem.jogadores.get((Object)c.outro((UUID)u)).nome, "?");
                Comandos.info(pl, "Casado(a) com " + conj + " h\u00e1 " + Regras.duracao(this.p.armazem.agora() - c.desde) + ".");
                for (Dados.Herdeiro h : c.herdeiros) {
                    pl.sendMessage(Component.text("\u2022 " + h.nome() + (h.bastardo() ? " [bastardo]" : "") + ", " + h.raca().nome(h.sexo()) + " (" + h.traco() + ") \u2014 " + Regras.faseVida(h.nascido(), this.p.armazem.agora()).name().toLowerCase(Locale.ROOT), (TextColor)NamedTextColor.YELLOW));
                }
            }
        }
    }

    private boolean admin(CommandSender s, String[] a) {
        String sub;
        if (!s.hasPermission("reinos.admin")) {
            s.sendMessage("Sem permiss\u00e3o.");
            return true;
        }
        switch (sub = a.length == 0 ? "ajuda" : a[0].toLowerCase(Locale.ROOT)) {
            case "verificar": { new Verificar(this.p, s).rodar(); break; }
            case "testerotina": { new TesteRotina(this.p).rodar(s); break; }
            case "caravana": {
                int dist = 0; int fim = a.length;
                if (a.length > 2 && a[a.length - 1].matches("\\d+")) { dist = Integer.parseInt(a[a.length - 1]); fim--; }
                Dados.Reino alvo = fim > 1 ? this.acharReinoAdmin(String.join(" ", java.util.Arrays.copyOfRange(a, 1, fim))) : (s instanceof Player x ? this.p.armazem.reinoDe(x.getUniqueId()) : null);
                if (alvo == null) { s.sendMessage("Uso: /reinos caravana <reino> [distancia]"); break; }
                String erro = this.p.eventos.enviarCaravana(alvo, null, dist);
                s.sendMessage(erro == null ? "Caravana enviada para " + alvo.nome + "." : erro);
                break;
            }
            case "pedidos": {
                Dados.Reino alvo = a.length > 1 ? this.acharReinoAdmin(String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length))) : (s instanceof Player x ? this.p.armazem.reinoDe(x.getUniqueId()) : null);
                if (alvo == null) { s.sendMessage("Uso: /reinos pedidos <reino>"); break; }
                var cid = this.p.vida.entidades(alvo, "cidadao");
                this.p.eventos.gerarPedidos(alvo, cid, Math.floorDiv(this.p.armazem.agora(), br.reinos.regras.Regras.DIA));
                s.sendMessage("Pedidos renovados em " + alvo.nome + " (" + Math.min(cid.size(), this.p.eventos.pedidosPorDia()) + ").");
                break;
            }
            case "autoteste": {
                new AutoTeste(this.p).rodar(s);
                break;
            }
            case "testevida": {
                new TesteVida(this.p).rodar(s);
                break;
            }
            case "tempo": {
                if (a.length < 2) {
                    s.sendMessage("Use /reinos tempo <dias> (avan\u00e7a o rel\u00f3gio do plugin, para testes)");
                    return true;
                }
                this.p.armazem.deslocamento += (long)(Double.parseDouble(a[1]) * 8.64E7);
                s.sendMessage("Rel\u00f3gio do REINOS avan\u00e7ado. Deslocamento total: " + Regras.duracao(this.p.armazem.deslocamento));
                break;
            }
            case "resetar": {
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
            }
            case "salvar": {
                this.p.armazem.salvar();
                s.sendMessage("Salvo.");
                break;
            }
            case "npc": {
                for (Dados.Reino o2 : this.p.diplomacia.npcs()) {
                    s.sendMessage(" - " + o2.id + " " + String.valueOf((Object)o2.racaNpc) + " " + String.valueOf((Object)o2.personalidade) + " em " + o2.x + "," + o2.y + "," + o2.z);
                }
                this.p.vida.garantirNpcs(Bukkit.getWorlds().get(0), o -> s.sendMessage(" + criado " + o.id + " " + String.valueOf((Object)o.racaNpc) + " " + String.valueOf((Object)o.personalidade)));
                break;
            }
            case "raid": {
                Dados.Reino alvo;
                Dados.Reino npc = a.length > 2 ? this.achar(a[1]) : null;
                Dados.Reino reino = alvo = a.length > 2 ? this.achar(a[2]) : null;
                if (npc == null || alvo == null) {
                    s.sendMessage("Use /reinos raid <npc> <reino>");
                    return true;
                }
                String id = this.p.vida.iniciarRaid(npc, alvo);
                s.sendMessage(id == null ? "O territ\u00f3rio de " + alvo.nome + " n\u00e3o est\u00e1 carregado." : "Raid iniciada: " + id);
                break;
            }
            case "tique": {
                List<Diplomacia.Evento> ev = this.p.tiqueMundo();
                s.sendMessage("Tique do mundo: " + ev.size() + " eventos.");
                break;
            }
            case "sincronizar": {
                this.p.vida.sincronizar();
                s.sendMessage("Cidad\u00e3os sincronizados.");
                break;
            }
            case "reconstruir": {
                if (a.length < 2) {
                    s.sendMessage("Use: /reinos reconstruir <reino NPC>");
                    return true;
                }
                String nome = String.join((CharSequence)" ", Arrays.copyOfRange(a, 1, a.length));
                Dados.Reino r = this.p.armazem.reinos.values().stream().filter(x -> x.nome.equalsIgnoreCase(nome)).findFirst().orElse(null);
                if (r == null || !r.npc) {
                    s.sendMessage("Reino NPC n\u00e3o encontrado: " + nome);
                    return true;
                }
                if (r.aldeiaReal) {
                    s.sendMessage(r.nome + " mora numa aldeia do pr\u00f3prio mundo; n\u00e3o h\u00e1 obra para refazer.");
                    return true;
                }
                r.casasConstruidas = -1;
                s.sendMessage("Reconstruindo a aldeia de " + r.nome + "...");
                this.p.construtor.reconstruir(r, () -> s.sendMessage("Aldeia de " + r.nome + " reconstru\u00edda."));
                break;
            }
            case "pack": {
                ServidorPack sp = this.p.servidorPack;
                s.sendMessage((String)(sp.externo() ? "Pack externo (config pack.url)." : (sp.ativo() ? "Pack servido pelo pr\u00f3prio plugin na porta " + sp.porta() + "." : "Servidor do pack desligado.")));
                s.sendMessage("SHA-1: " + sp.sha1());
                if (!(s instanceof Player)) break;
                Player pl = (Player)s;
                s.sendMessage("Seu link: " + sp.url(pl));
                this.p.aguardandoPack.add(pl.getUniqueId());
                pl.closeInventory();
                pl.setResourcePack(sp.url(pl), sp.sha1(), false);
                s.sendMessage("Pack reenviado para voc\u00ea.");
                break;
            }
            case "recarregar": {
                this.p.reloadConfig();
                if (this.p.pixQr != null) this.p.pixQr.recarregar();
                s.sendMessage("config.yml recarregada.");
                break;
            }
            case "pix": {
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
            }
            default: {
                s.sendMessage("/reinos autoteste | testevida | tempo <dias> | resetar <jogador> | salvar | recarregar | npc | raid <npc> <reino> | tique | sincronizar | pack | reconstruir <npc>");
            }
        }
        this.p.armazem.salvar();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        if (a.length == 2 && cmd.getName().equalsIgnoreCase("reino")) {
            if (a[0].equalsIgnoreCase("base")) {
                return List.of("anterior","proxima","confirmar","cancelar").stream().filter(x->x.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
            }
            if (a[0].equalsIgnoreCase("estoque")) {
                return List.of("definir", "remover").stream().filter(x -> x.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
            }
            if (a[0].equalsIgnoreCase("eclipse")) {
                return List.of("listar", "modo", "raio").stream().filter(x -> x.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
            }
            if (a[0].equalsIgnoreCase("bairro") || a[0].equalsIgnoreCase("casaprivada") || a[0].equalsIgnoreCase("minhacasa")) {
                return List.of("10", "20", "30", "limpar").stream().filter(x -> x.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
            }
            String ult = a[1].toLowerCase(Locale.ROOT);
            List<String> l = br.reinos.servico.Evolucao.sugestoes(a[0].toLowerCase(Locale.ROOT), 1);
            if (!l.isEmpty()) return l.stream().filter(x -> x.startsWith(ult)).toList();
        }
        if (a.length == 2 && cmd.getName().equalsIgnoreCase("reinos") && a[0].equalsIgnoreCase("pix")) {
            return List.of("colocar", "spawn", "recarregar").stream().filter(x -> x.startsWith(a[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (a.length != 1) {
            return null;
        }
        List<String> op = switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "reino" -> List.of("fundar", "info", "necessidades", "reunir", "estoque", "monumentos", "festival", "diplomacia", "guerra", "aliados", "expandir", "painel", "ranking", "casa", "requisitos", "obra", "molde", "ajudantes", "projeto", "pedidos", "cronica", "obras", "construir", "base", "cidadaos", "recolher", "depositar", "retirar", "tesouro", "vender", "comprar", "evoluir", "convidar", "entrar", "sair", "lista", "traidor", "festa", "impostos", "cota", "mercador", "bairro", "borda", "mapa", "roca", "casaprivada", "minhacasa", "eclipse", "investigar", "espiao", "rumores", "pedreira", "cultivo", "defesas", "camuflagem");
            case "espiao" -> List.of("enviar", "lista");
            case "diplomacia" -> List.of("menu", "lista", "aliar", "guerra", "paz", "aceitar", "romper", "presente", "missao");
            case "coroas" -> List.of("pagar", "dar");
            case "casar" -> List.of("pedir", "aceitar", "recusar", "nobre", "divorciar", "herdeiro", "intrigas", "caso", "terminar", "legitimar", "tp", "alianca", "info");
            case "reinos" -> List.of("verificar", "autoteste", "testevida", "tempo", "resetar", "salvar", "recarregar", "npc", "raid", "tique", "sincronizar", "pack", "reconstruir", "caravana", "pedidos", "testerotina", "pix");
            case "origem" -> List.of("classe", "skin", "salao", "sair");
            case "titulo" -> s instanceof Player x ? this.p.eventos.titulosTab(x) : List.of();
            default -> List.of();
        };
        return op.stream().filter(x -> x.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
    }

    private Dados.Reino acharReinoAdmin(String nome) {
        for (Dados.Reino r : this.p.armazem.reinos.values()) if (r.nome.equalsIgnoreCase(nome)) return r;
        return null;
    }
}
