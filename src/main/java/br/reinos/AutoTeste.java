/*
 * Decompiled with CFR 0.152.
 */
package br.reinos;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Intriga;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Intrigas;
import br.reinos.servico.Reinos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;

public final class AutoTeste {
    private final ReinosPlugin p;
    private int ok;
    private int falhas;
    private CommandSender s;

    public AutoTeste(ReinosPlugin p) {
        this.p = p;
    }

    private void checar(String nome, boolean cond) {
        if (cond) {
            ++this.ok;
            this.s.sendMessage("  [OK] " + nome);
        } else {
            ++this.falhas;
            this.s.sendMessage("  [FALHOU] " + nome);
        }
    }

    /** Simula somente o estado da obra; a navegação real exige testevida/testerotina no servidor descartável. */
    private boolean simularAmpliacao(Reinos reinos,Dados.Reino reino) {
        reinos.recolherParaEstoque(reino);
        if(!br.reinos.regras.Ampliacao.iniciar(reino))return false;
        br.reinos.regras.Ampliacao.trabalhar(reino,br.reinos.regras.Ampliacao.trabalhoNecessario(reino.nivel+1));
        return reinos.evoluir(reino).ok();
    }

    private void avancar(double dias) {
        this.p.armazem.deslocamento += (long)(dias * 8.64E7);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void rodar(CommandSender s) {
        this.s = s;
        long deslocOriginal = this.p.armazem.deslocamento;
        HashMap<UUID, Dados.Jogador> jogOrig = new HashMap<UUID, Dados.Jogador>(this.p.armazem.jogadores);
        LinkedHashMap<String, Dados.Reino> reiOrig = new LinkedHashMap<String, Dados.Reino>(this.p.armazem.reinos);
        ArrayList<Dados.Casamento> casOrig = new ArrayList<Dados.Casamento>(this.p.armazem.casamentos);
        HashMap<String, Dados.Tratado> traOrig = new HashMap<String, Dados.Tratado>(this.p.armazem.tratados);
        ArrayList<Dados.Espiao> espOrig = new ArrayList<Dados.Espiao>(this.p.armazem.espioes);
        s.sendMessage("=== REINOS autoteste ===");
        try {
            this.cenario();
        }
        catch (Exception e) {
            ++this.falhas;
            s.sendMessage("  [ERRO] " + String.valueOf(e));
            this.p.getLogger().log(Level.SEVERE, "autoteste", e);
        }
        finally {
            this.p.intrigas.capitaoAtivo = true;
            this.p.armazem.deslocamento = deslocOriginal;
            this.p.armazem.jogadores.clear();
            this.p.armazem.jogadores.putAll(jogOrig);
            this.p.armazem.reinos.clear();
            this.p.armazem.reinos.putAll(reiOrig);
            this.p.armazem.casamentos.clear();
            this.p.armazem.casamentos.addAll(casOrig);
            this.p.armazem.tratados.clear();
            this.p.armazem.tratados.putAll(traOrig);
            this.p.armazem.espioes.clear();
            this.p.armazem.espioes.addAll(espOrig);
        }
        s.sendMessage("=== Resultado: " + this.ok + " ok, " + this.falhas + " falhas ===");
    }

    private void cenario() {
        Reinos rs = this.p.reinos;
        UUID ana = UUID.randomUUID();
        UUID bia = UUID.randomUUID();
        UUID caio = UUID.randomUUID();
        Dados.Jogador ja = this.p.armazem.jogador(ana, "Ana");
        ja.raca = Raca.ANAO;
        ja.sexo = (char)70;
        ja.classe = Classe.ENGENHEIRO;
        Dados.Jogador jb = this.p.armazem.jogador(bia, "Bia");
        jb.raca = Raca.ELFO;
        jb.sexo = (char)70;
        jb.classe = Classe.ARQUEIRO;
        Dados.Jogador jc = this.p.armazem.jogador(caio, "Caio");
        jc.raca = Raca.ORC;
        jc.classe = Classe.GUERREIRO;
        this.s.sendMessage("Reinos:");
        this.checar("Ana funda Pedraforte", rs.fundar(ana, "Ana", "Pedraforte", "teste", 0, 64, 0).ok());
        this.checar("Bia funda Folhaverde longe dali", rs.fundar(bia, "Bia", "Folhaverde", "teste", 1000, 64, 0).ok());
        this.checar("Caio n\u00e3o pode fundar colado em Pedraforte", !rs.fundar(caio, "Caio", "Colado", "teste", 10, 64, 10).ok());
        Dados.Reino pf = this.p.armazem.reinos.get("pedraforte");
        Dados.Reino fv = this.p.armazem.reinos.get("folhaverde");
        this.checar("Acampamento come\u00e7a com 3 cidad\u00e3os", pf.cidadaos() == 3);
        this.checar("Materiais e calendário não pulam a obra dos cidadãos", !rs.evoluir(pf).ok());
        this.avancar(3.0);
        rs.recolherParaEstoque(pf);
        this.checar("Cidad\u00e3os produziram madeira offline (\u2265128)", pf.estoque.getOrDefault("madeira", 0) >= 128);
        this.checar("Pedraforte vira Vila com obra simulada", simularAmpliacao(rs,pf) && pf.nivel == 2);
        this.checar("Vila tem 6 cidad\u00e3os", pf.cidadaos() == 6);
        this.s.sendMessage("Recupera\u00e7\u00e3o de quem ficou pra tr\u00e1s:");
        rs.depositar(pf, "pedra", 1000);
        rs.depositar(pf, "ferro", 200);
        this.avancar(5.0);
        this.checar("Pedraforte vira Cidade", simularAmpliacao(rs,pf) && pf.nivel == 3);
        this.avancar(7.0);
        this.checar("Pedraforte vira Fortaleza", simularAmpliacao(rs,pf) && pf.nivel == 4);
        rs.recolherParaEstoque(fv);
        this.checar("Folhaverde vira Vila", simularAmpliacao(rs,fv));
        rs.depositar(fv, "pedra", 300);
        rs.depositar(fv, "ferro", 40);
        this.avancar(2.6);
        this.checar("Folhaverde vira Cidade com obra simulada", simularAmpliacao(rs,fv) && fv.nivel == 3);
        this.s.sendMessage("Casamento entre jogadores:");
        this.checar("Ana pede Bia em casamento", rs.pedir(ana, bia).ok());
        this.checar("Bia aceita", rs.aceitar(bia).ok());
        this.checar("Pedraforte e Folhaverde viram aliados", rs.aliados(pf, fv));
        this.checar("Caio n\u00e3o pode pedir uma pessoa casada", !rs.pedir(caio, ana).ok());
        this.checar("Sem herdeiro no mesmo dia", !rs.herdeiro(ana).ok());
        this.avancar(2.0);
        this.checar("Herdeiro nasce ap\u00f3s 2 dias de casamento", rs.herdeiro(ana).ok());
        Dados.Casamento c = this.p.armazem.casamentoDe(ana);
        Dados.Herdeiro h = c.herdeiros.get(0);
        this.checar("Herdeiro tem ra\u00e7a de um dos pais (" + String.valueOf((Object)h.raca()) + ")", h.raca() == Raca.ANAO || h.raca() == Raca.ELFO);
        this.checar("Segundo herdeiro tem espera de 7 dias", !rs.herdeiro(bia).ok());
        this.avancar(14.0);
        this.checar("Herdeiro vira adulto em 14 dias", Regras.faseVida(h.nascido(), this.p.armazem.agora()) == Regras.FaseVida.ADULTO);
        ja.ultimoLogin = this.p.armazem.agora() - 950400000L;
        this.checar("Com Ana ausente h\u00e1 11 dias, o herdeiro vira regente", h.nome().equals(rs.regente(pf)));
        this.s.sendMessage("Div\u00f3rcio e casamento arranjado:");
        this.checar("Div\u00f3rcio", rs.divorciar(bia).ok());
        this.checar("Alian\u00e7a acaba no div\u00f3rcio", !rs.aliados(pf, fv));
        this.checar("Espera de 3 dias para casar de novo", !rs.casarComNobre(ana).ok());
        this.avancar(3.0);
        this.checar("Casamento arranjado com nobre NPC (reino Cidade+)", rs.casarComNobre(ana).ok());
        this.checar("Caio sem reino n\u00e3o pode casamento arranjado", !rs.casarComNobre(caio).ok());
        this.economiaEDiplomacia(pf, fv, ana, bia);
        this.intrigas(pf, fv, ana, bia);
        this.s.sendMessage("Persist\u00eancia:");
        this.p.armazem.salvar();
        int antes = this.p.armazem.reinos.size();
        this.p.armazem.carregar();
        this.checar("Salvar e recarregar mant\u00e9m os reinos (" + antes + ")", this.p.armazem.reinos.size() == antes && this.p.armazem.reinos.get((Object)"pedraforte").nivel == 4);
        this.checar("Casamento com nobre persiste", this.p.armazem.casamentoDe(ana) != null && this.p.armazem.casamentoDe((UUID)ana).nobreNpc != null);
        this.checar("Reputa\u00e7\u00e3o, tesouro e tratados persistem", this.p.armazem.reinos.get("t_mercadores") != null && this.p.armazem.reinos.get((Object)"t_mercadores").reputacao.containsKey("pedraforte") && this.p.armazem.relacao("pedraforte", "t_mercadores") == Mundo.Relacao.ALIANCA);
    }

    private void intrigas(Dados.Reino pf, Dados.Reino fv, UUID ana, UUID bia) {
        Intrigas it = this.p.intrigas;
        Class<Intriga> I = Intriga.class;
        this.s.sendMessage("Povo e lealdade:");
        pf.estoque.put("comida", 1000);
        pf.taxa = 1.0;
        pf.lealdade = 70;
        pf.festaAte = 0L;
        pf.raidPerdidaEm = 0L;
        pf.raidVencidaEm = 0L;
        pf.ultimaLealdade = this.p.armazem.agora();
        pf.ultimoConsumo = this.p.armazem.agora();
        this.p.reinos.produzir(pf);
        pf.producao.put("comida", 0.0);
        double colhe = Regras.producao(pf.nivel, pf.cidadaos(), 0L, 86400000L).getOrDefault("comida", 0.0);
        this.avancar(1.0);
        it.povo(pf);
        double sobrou = pf.producao.getOrDefault("comida", 0.0);
        this.checar("Cidad\u00e3os comem 1 por dia, primeiro da colheita n\u00e3o recolhida (colheram " + Math.round(colhe) + ", sobrou " + Math.round(sobrou) + ", " + pf.cidadaos() + " cidad\u00e3os; estoque intacto)", Math.abs(colhe - sobrou - (double)pf.cidadaos()) < 1.01 && pf.estoque.get("comida") == 1000);
        pf.producao.put("comida", 0.0);
        pf.ultimoConsumo = this.p.armazem.agora();
        pf.ultimaProducao = this.p.armazem.agora() + 2592000000L;
        pf.estoque.put("comida", 1000);
        this.avancar(10.0);
        it.povo(pf);
        this.checar("Ausente por 10 dias: o povo s\u00f3 come 2 dias do estoque (" + (1000 - pf.estoque.get("comida")) + "; mesmo teto offline da produ\u00e7\u00e3o)", 1000 - pf.estoque.get("comida") == 2 * pf.cidadaos());
        pf.ultimaProducao = this.p.armazem.agora();
        this.checar("Impostos 2,0x: o povo tende a ficar revoltado (" + it.taxa(pf, 2.0).msg() + ")", it.alvoLealdade(pf) < 40);
        this.avancar(3.0);
        it.povo(pf);
        this.checar("Tr\u00eas dias de imposto alto derrubam a lealdade (" + pf.lealdade + ")", pf.lealdade < 45);
        it.taxa(pf, 0.5);
        pf.tesouro += 500.0;
        int antesFesta = pf.lealdade;
        this.checar("Festa custa comida e coroas", it.festa(pf).ok());
        this.avancar(3.0);
        it.povo(pf);
        this.checar("Imposto baixo + festa: lealdade sobe 10/dia (" + antesFesta + " \u2192 " + pf.lealdade + ")", pf.lealdade >= antesFesta + 29);
        pf.estoque.put("comida", 0);
        pf.producao.put("comida", 0.0);
        this.checar("Sem comida o povo fica revoltado (tende a " + it.alvoLealdade(pf) + ")", it.alvoLealdade(pf) < 60);
        pf.estoque.put("comida", 2000);
        pf.taxa = 1.0;
        this.s.sendMessage("Espi\u00f5es:");
        this.p.armazem.espioes.clear();
        Dados.Jogador jb = this.p.armazem.jogadores.get(bia);
        jb.coroas = 10.0;
        this.checar("Espi\u00e3o custa coroas (Bia sem dinheiro n\u00e3o manda)", !it.enviarEspiao(bia, fv, pf, jb.classe).ok());
        jb.coroas = 500.0;
        jb.classe = Classe.LADINO;
        double antes = jb.coroas;
        this.checar("Bia (Ladina) manda um espi\u00e3o para Pedraforte pela metade do pre\u00e7o", it.enviarEspiao(bia, fv, pf, jb.classe).ok() && antes - jb.coroas == 50.0);
        this.checar("No come\u00e7o o espi\u00e3o ainda est\u00e1 a caminho", it.ativos(pf) == 0L);
        pf.protecaoEspioesAte = 0L;
        it.capitaoAtivo = false;
        Runnable soFolha = () -> this.p.armazem.espioes.removeIf(x -> x.alvo.equals(pf.id) && !x.origem.equals(fv.id));
        this.avancar(1.1);
        it.tique();
        soFolha.run();
        this.checar("Depois de 1 dia ele chega disfar\u00e7ado", it.ativos(pf) == 1L);
        HashMap<String, Integer> estoqueAntes = new HashMap<String, Integer>(pf.estoque);
        int lealAntes = pf.lealdade;
        int rumoresAntes = pf.rumores.size();
        this.avancar(2.1);
        List<Intrigas.Aviso> av = it.tique();
        soFolha.run();
        Dados.Espiao e = this.p.armazem.espioesEm(pf.id).get(0);
        this.checar("Depois do disfarce (2 dias) ele age: " + av.stream().filter(x -> pf.id.equals(x.reino()) || fv.id.equals(x.reino())).map(x -> x.texto()).findFirst().orElse("-"), e.acoes == 1);
        this.checar("A a\u00e7\u00e3o teve efeito (estoque, lealdade ou relat\u00f3rio para Folhaverde)", !estoqueAntes.equals(pf.estoque) || pf.lealdade < lealAntes || !fv.rumores.isEmpty());
        this.checar("Pistas e rumores aparecem para Pedraforte", pf.rumores.size() > rumoresAntes);
        this.checar("Depois de uma trai\u00e7\u00e3o o reino fica 3 dias protegido", pf.protecaoEspioesAte > this.p.armazem.agora() + 172800000L);
        this.avancar(1.0);
        it.tique();
        soFolha.run();
        this.checar("Na prote\u00e7\u00e3o o espi\u00e3o n\u00e3o age de novo", e.acoes == 1);
        String achado = it.encontrar(ana, pf);
        this.checar("Investiga\u00e7\u00e3o acha o espi\u00e3o de Folhaverde", achado != null && achado.equals(e.id));
        this.checar("Soberana decide: agente duplo", it.decidir(ana, pf, "duplo").ok());
        Dados.Espiao duplo = this.p.armazem.espioes.stream().filter(x -> x.duplo).findFirst().orElse(null);
        this.checar("Agora h\u00e1 um agente duplo de Pedraforte dentro de Folhaverde", duplo != null && duplo.origem.equals(pf.id) && duplo.alvo.equals(fv.id));
        this.checar("Folhaverde recebeu informa\u00e7\u00e3o falsa", fv.rumores.stream().anyMatch(x -> x.texto().contains("tesouro vazio")));
        this.checar("Pedraforte n\u00e3o tem mais espi\u00e3o inimigo", this.p.armazem.espioesEm(pf.id).isEmpty());
        it.capitaoAtivo = true;
        Dados.Reino grande = pf;
        Dados.Reino pequeno = new Dados.Reino("t_pequeno", "Pequeno");
        pequeno.nivel = 1;
        this.p.armazem.reinos.put(pequeno.id, pequeno);
        this.p.armazem.jogador((UUID)ana, (String)"Ana").coroas = 500.0;
        this.checar("Reino grande (" + Regras.nomeNivel(grande.nivel) + ") n\u00e3o pode espionar um Acampamento", !it.enviarEspiao(ana, grande, pequeno, null).ok());
        this.p.armazem.reinos.remove(pequeno.id);
        this.s.sendMessage("Traidores e espi\u00f5es NPC:");
        this.p.armazem.espioes.clear();
        Dados.Reino orcs = this.p.armazem.reinos.get("t_conquista");
        this.p.armazem.tratados.put(Dados.chave(orcs.id, pf.id), new Dados.Tratado());
        this.p.armazem.tratado((String)orcs.id, (String)pf.id).relacao = Mundo.Relacao.GUERRA;
        pf.lealdade = 0;
        pf.taxa = 2.0;
        pf.estoque.put("comida", 0);
        pf.producao.put("comida", 0.0);
        pf.ultimaProducao = this.p.armazem.agora() + 8640000000L;
        pf.ultimaIntriga = this.p.armazem.agora();
        pf.protecaoEspioesAte = 0L;
        this.avancar(20.0);
        it.tique();
        boolean traiu = this.p.armazem.espioesEm(pf.id).stream().anyMatch(x -> this.p.armazem.relacao(x.origem, pf.id) == Mundo.Relacao.GUERRA);
        this.checar("Em guerra e com o povo revoltado, surgem espi\u00f5es/traidores dos inimigos em Pedraforte (" + this.p.armazem.espioesEm(pf.id).size() + ")", traiu);
        pf.estoque.put("comida", 2000);
        pf.taxa = 1.0;
        pf.lealdade = 70;
        this.p.armazem.espioes.clear();
        this.s.sendMessage("Casos secretos e bastardos:");
        Dados.Casamento c = this.p.armazem.casamentoDe(ana);
        Dados.Reino merc = this.p.armazem.reinos.get("t_mercadores");
        this.checar("Sem ligar as intrigas, n\u00e3o h\u00e1 caso", !it.iniciarCaso(ana, merc).ok());
        c.intrigasA = true;
        int repAntes = this.p.diplomacia.rep(merc, pf);
        this.checar("Com intrigas ligadas, Ana come\u00e7a um caso com nobre dos Mercadores", it.iniciarCaso(ana, merc).ok() && c.casoDe != null);
        this.checar("S\u00f3 um caso por vez", !it.iniciarCaso(ana, merc).ok());
        this.avancar(2.0);
        List<Intrigas.Aviso> avs0 = it.tique();
        this.checar("O caso melhora a reputa\u00e7\u00e3o com o reino do amante (" + repAntes + " \u2192 " + this.p.diplomacia.rep(merc, pf) + ")", this.p.diplomacia.rep(merc, pf) > repAntes || c.casoDe == null);
        int lealCaso = pf.lealdade;
        boolean escandalo = avs0.stream().anyMatch(x -> x.texto().contains("ESC\u00c2NDALO"));
        boolean bastardo = false;
        for (int k = 0; k < 30 && c.casoDe != null; ++k) {
            this.avancar(2.0);
            List<Intrigas.Aviso> avs = it.tique();
            if (!avs.stream().anyMatch(x -> x.texto().contains("ESC\u00c2NDALO"))) continue;
            escandalo = true;
        }
        bastardo = c.herdeiros.stream().anyMatch(h -> h.bastardo());
        this.checar("Com o tempo o caso termina em esc\u00e2ndalo (p\u00fablico) ou continua com bastardo nascido", escandalo || bastardo);
        if (!bastardo) {
            c.herdeiros.add(new Dados.Herdeiro("Bastian Teste", Raca.ANAO, "teste", this.p.armazem.agora(), 'M', true, merc.id));
        }
        Dados.Herdeiro b = c.herdeiros.stream().filter(Dados.Herdeiro::bastardo).findFirst().get();
        pf.tesouro += 1000.0;
        this.checar("Legitimar o bastardo custa 300 coroas e ele entra na sucess\u00e3o", it.legitimar(ana, b.nome()).ok() && c.herdeiros.stream().noneMatch(h -> h.nome().equals(b.nome()) && h.bastardo()));
        c.herdeiros.add(new Dados.Herdeiro("Brisa Pretendente", Raca.ANAO, "teste", this.p.armazem.agora() - 1728000000L, 'F', true, merc.id));
        merc.reputacao.put(pf.id, -30);
        this.p.armazem.tratados.remove(Dados.chave(merc.id, pf.id));
        List<Intrigas.Aviso> avc = it.tique();
        this.checar("Bastarda adulta n\u00e3o legitimada: os Mercadores declaram guerra em nome dela", this.p.armazem.relacao(merc.id, pf.id) == Mundo.Relacao.GUERRA && avc.stream().anyMatch(x -> x.texto().contains("reivindica o trono")));
        this.p.armazem.tratados.remove(Dados.chave(merc.id, pf.id));
        this.p.armazem.tratado((String)merc.id, (String)pf.id).relacao = Mundo.Relacao.ALIANCA;
        c.casoDe = null;
    }

    private void economiaEDiplomacia(Dados.Reino pf, Dados.Reino fv, UUID ana, UUID bia) {
        Diplomacia d = this.p.diplomacia;
        Class<Mundo.Personalidade> P = Mundo.Personalidade.class;
        this.s.sendMessage("Economia:");
        double t0 = pf.tesouro;
        this.p.reinos.produzir(pf);
        double t1 = pf.tesouro;
        this.avancar(1.0);
        this.p.reinos.produzir(pf);
        this.checar("Impostos dos cidad\u00e3os caem no tesouro com o tempo (+" + Diplomacia.fmt(pf.tesouro - t1) + " em 1 dia)", pf.tesouro > t1);
        Dados.Reino merc = d.criarNpc("T_Mercadores", Raca.ANAO, Mundo.Personalidade.MERCADOR, "teste", 5000, 64, 0);
        Dados.Reino exp = d.criarNpc("T_Conquista", Raca.ORC, Mundo.Personalidade.EXPANSIONISTA, "teste", -5000, 64, 0);
        Dados.Reino bar = d.criarNpc("T_Barbaros", Raca.GOBLIN, Mundo.Personalidade.BARBARO, "teste", 0, 64, 5000);
        this.checar("B\u00e1rbaros j\u00e1 nascem em guerra com todo mundo", d.relacao(bar, pf) == Mundo.Relacao.GUERRA);
        this.checar("An\u00f5es mercadores gostam de um reino an\u00e3o (reputa\u00e7\u00e3o inicial " + d.rep(merc, pf) + ")", d.rep(merc, pf) == 30);
        this.checar("Orcs desconfiam de um reino \u00e9lfico (reputa\u00e7\u00e3o inicial " + d.rep(exp, fv) + ")", d.rep(exp, fv) < 0);
        pf.estoque.put("ferro", 400);
        double tes = pf.tesouro;
        Reinos.R v1 = d.venderDoEstoque(pf, merc, "ferro", 100);
        double ganho1 = pf.tesouro - tes;
        tes = pf.tesouro;
        Reinos.R v2 = d.venderDoEstoque(pf, merc, "ferro", 100);
        double ganho2 = pf.tesouro - tes;
        this.checar("Venda de 100 ferro rende coroas (" + Diplomacia.fmt(ganho1) + ")", v1.ok() && ganho1 > 500.0);
        this.checar("Segunda venda seguida rende menos: mercado saturado (" + Diplomacia.fmt(ganho2) + ")", v2.ok() && ganho2 < ganho1);
        double cotAgora = d.cotacaoVenda(merc, pf, "ferro");
        this.avancar(2.0);
        double cotDepois = d.cotacaoVenda(merc, pf, "ferro");
        this.checar("Dois dias depois o pre\u00e7o do ferro se recuperou (" + Diplomacia.fmt(cotAgora) + " \u2192 " + Diplomacia.fmt(cotDepois) + ")", cotDepois > cotAgora * 1.5);
        this.checar("B\u00e1rbaros n\u00e3o compram nada", !d.venderDoEstoque(pf, bar, "ferro", 10).ok());
        this.checar("N\u00e3o vende mais do que tem no estoque", !d.venderDoEstoque(pf, merc, "diamante", 1).ok());
        double compra = d.custoCompra(merc, pf, "diamante", 1);
        this.checar("Comprar diamante custa mais do que vender (" + Diplomacia.fmt(compra) + " coroas)", compra > d.cotacaoVenda(merc, pf, "diamante"));
        this.checar("Compra entra no estoque e sai do tesouro", d.comprarParaEstoque(pf, merc, "diamante", 1).ok() && pf.estoque.getOrDefault("diamante", 0) >= 1);
        this.s.sendMessage("Diplomacia com NPC:");
        int r0 = d.rep(merc, pf);
        pf.tesouro += 1000.0;
        this.checar("Presente de 200 coroas sobe a reputa\u00e7\u00e3o", d.presente(pf, merc, 200).ok() && d.rep(merc, pf) > r0);
        pf.estoque.merge(merc.missaoCat, merc.missaoQtd, Integer::sum);
        int r1 = d.rep(merc, pf);
        this.checar("Cumprir miss\u00e3o: +15 reputa\u00e7\u00e3o e recompensa", d.cumprirMissao(pf, merc).ok() && d.rep(merc, pf) == Math.min(100, r1 + 15));
        while (d.rep(merc, pf) < 60) {
            d.presente(pf, merc, 400);
        }
        this.checar("Com reputa\u00e7\u00e3o 60+, os mercadores aceitam alian\u00e7a", d.pedirAliancaNpc(pf, merc).ok());
        this.checar("Alian\u00e7a com NPC conta como aliados", this.p.reinos.aliados(pf, merc));
        this.checar("B\u00e1rbaros recusam alian\u00e7a sempre", !d.pedirAliancaNpc(pf, bar).ok());
        this.checar("Paz com b\u00e1rbaros sem tributo \u00e9 recusada", !d.pedirPazNpc(pf, bar, false).ok());
        this.checar("Paz com b\u00e1rbaros pagando tributo", d.pedirPazNpc(pf, bar, true).ok() && d.relacao(pf, bar) == Mundo.Relacao.TREGUA);
        this.checar("Durante a tr\u00e9gua n\u00e3o d\u00e1 para declarar guerra", !d.declararGuerra(pf, bar).ok());
        this.s.sendMessage("IA dos reinos NPC:");
        exp.reputacao.put(fv.id, -40);
        exp.fundadoEm = this.p.armazem.agora() - 1728000000L;
        List<Diplomacia.Evento> ev = d.tique(Set.of());
        this.checar("Reinos NPC crescem sozinhos com o tempo (orcs n\u00edvel " + exp.nivel + ")", exp.nivel >= 3);
        this.checar("Expansionista forte declara guerra a quem n\u00e3o gosta", d.relacao(exp, fv) == Mundo.Relacao.GUERRA && ev.stream().anyMatch(e -> e.texto().contains("declarou guerra a " + fv.nome)));
        this.checar("Sem defensor online, ningu\u00e9m sofre raid", ev.stream().noneMatch(e -> e.raidNpc() != null));
        this.avancar(3.1);
        List<Diplomacia.Evento> ev2 = d.tique(Set.of(fv.id, pf.id));
        this.checar("Tr\u00e9gua com os b\u00e1rbaros venceu e eles voltaram \u00e0 guerra", d.relacao(pf, bar) == Mundo.Relacao.GUERRA);
        this.checar("Com defensores online e dias de guerra, raids s\u00e3o marcadas", ev2.stream().anyMatch(e -> e.raidNpc() != null));
        int antesMerc = d.rep(merc, pf);
        pf.nivel = 6;
        Dados.Reino terceiro = new Dados.Reino("t_terceiro", "Terceiro");
        terceiro.nivel = 2;
        this.p.armazem.reinos.put(terceiro.id, terceiro);
        this.avancar(5.0);
        d.tique(Set.of());
        this.checar("Quem dispara na frente perde reputa\u00e7\u00e3o com os NPC (" + antesMerc + " \u2192 " + d.rep(merc, pf) + ")", d.rep(merc, pf) < antesMerc - 10);
        pf.nivel = 4;
        this.p.armazem.reinos.remove(terceiro.id);
        this.s.sendMessage("Diplomacia entre jogadores:");
        this.checar("Folhaverde prop\u00f5e alian\u00e7a a Pedraforte", d.propor(fv, pf, "alianca").ok());
        this.checar("Pedraforte aceita: aliados por tratado", d.aceitar(pf, fv).ok() && this.p.reinos.aliados(pf, fv));
        this.checar("Romper alian\u00e7a", d.romperAlianca(pf, fv).ok() && !this.p.reinos.aliados(pf, fv));
        this.checar("Pedraforte declara guerra a Folhaverde", d.declararGuerra(pf, fv).ok() && d.relacao(pf, fv) == Mundo.Relacao.GUERRA);
        this.checar("Pedido de paz + aceite = tr\u00e9gua", d.propor(fv, pf, "paz").ok() && d.aceitar(pf, fv).ok() && d.relacao(pf, fv) == Mundo.Relacao.TREGUA);
        double antes = fv.tesouro;
        pf.tesouro += 50.0;
        this.checar("Tributo entre reinos de jogadores", d.pagar(pf, fv, 50).ok() && fv.tesouro == antes + 50.0);
    }
}

