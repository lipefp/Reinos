/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.dados.Armazem;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.regras.Intriga;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Reinos;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class Intrigas {
    private final Armazem a;
    private final Diplomacia d;
    private final Random rnd;
    public boolean capitaoAtivo = true;
    private final Map<UUID, String> pendentes = new HashMap<UUID, String>();
    private long ultimoTique;
    public Reinos pr;
    public EstoqueBau estoqueBau;
    private static final String[] PISTAS = new String[]{"Um cidad\u00e3o foi visto perto do port\u00e3o de madrugada.", "Um imigrante recente faz perguntas demais sobre o tesouro.", "Algu\u00e9m mexeu nos ba\u00fas \u00e0 noite; as marcas na poeira n\u00e3o batem.", "Um mensageiro desconhecido saiu da vila antes do amanhecer.", "Um morador fala com sotaque de outro reino quando acha que ningu\u00e9m ouve."};

    public Intrigas(Armazem a, Diplomacia d, Random rnd) {
        this.a = a;
        this.d = d;
        this.rnd = rnd;
    }

    private boolean emGuerra(Dados.Reino r) {
        for (Dados.Reino o : this.a.reinos.values()) {
            if (o == r || this.a.relacao(r.id, o.id) != Mundo.Relacao.GUERRA) continue;
            return true;
        }
        return false;
    }

    public void povo(Dados.Reino r) {
        long t = this.a.agora();
        if (r.npc) {
            return;
        }
        if (r.ultimoConsumo <= 0L) {
            r.ultimoConsumo = t;
        }
        if (r.ultimaLealdade <= 0L) {
            r.ultimaLealdade = t;
        }
        double dias = (double)Math.min(t - r.ultimoConsumo, 172800000L) / 8.64E7;
        int come = (int)Math.floor(Intriga.consumoComidaPorDia(r.cidadaos()) * dias);
        if (come > 0) {
            if (this.pr != null) {
                this.pr.produzir(r);
            }
            double daColheita = Math.min((double)come, r.producao.getOrDefault("comida", 0.0));
            r.producao.merge("comida", -daColheita, Double::sum);
            int resto = (int)Math.ceil((double)come - daColheita);
            int tem = r.estoque.getOrDefault("comida", 0);
            r.estoque.put("comida", Math.max(0, tem - resto));
            r.ultimoConsumo = t;
        }
        double comidaPorCidadao = this.comidaDisponivel(r) / (double)Math.max(1, r.cidadaos());
        int alvo = br.reinos.regras.EconomiaVila.alvoFelicidade(comidaPorCidadao, r.taxa, r.cotaVila, t < r.festaAte, t - r.raidPerdidaEm < 259200000L, t - r.raidVencidaEm < 259200000L, this.emGuerra(r));
        double dl = (double)(t - r.ultimaLealdade) / 8.64E7;
        r.lealdade = Intriga.moverLealdade(r.lealdade, alvo, dl);
        r.ultimaLealdade = t;
    }

    private static boolean nomeUsado(Dados.Casamento c, String nome) {
        return c.herdeiros.stream().anyMatch(h -> h.nome().equals(nome));
    }

    public double comidaDisponivel(Dados.Reino r) {
        int est = this.estoqueBau != null ? this.estoqueBau.totalDisponivel(r, "comida") : r.estoque.getOrDefault("comida", 0);
        return (double)est + r.producao.getOrDefault("comida", 0.0);
    }

    public int alvoLealdade(Dados.Reino r) {
        long t = this.a.agora();
        double cpc = this.comidaDisponivel(r) / (double)Math.max(1, r.cidadaos());
        return br.reinos.regras.EconomiaVila.alvoFelicidade(cpc, r.taxa, r.cotaVila, t < r.festaAte, t - r.raidPerdidaEm < 259200000L, t - r.raidVencidaEm < 259200000L, this.emGuerra(r));
    }

    public Reinos.R festa(Dados.Reino r) {
        int comida = 2 * r.cidadaos();
        int coroas = 15 * r.nivel;
        if (this.pr != null) {
            this.pr.produzir(r);
        }
        if (this.comidaDisponivel(r) < (double)comida) {
            return Reinos.R.erro("Uma festa precisa de " + comida + " de comida (estoque ou colheita).");
        }
        if (r.tesouro < (double)coroas) {
            return Reinos.R.erro("Uma festa custa " + coroas + " coroas do tesouro.");
        }
        double daColheita = Math.min((double)comida, r.producao.getOrDefault("comida", 0.0));
        r.producao.merge("comida", -daColheita, Double::sum);
        r.estoque.merge("comida", -((int)Math.ceil((double)comida - daColheita)), Integer::sum);
        r.tesouro -= (double)coroas;
        r.festaAte = this.a.agora() + 259200000L;
        r.lealdade = Intriga.clamp(r.lealdade + 5);
        return Reinos.R.ok("Festa em " + r.nome + "! O povo comemora (lealdade sobe nos pr\u00f3ximos 3 dias).");
    }

    public Reinos.R taxa(Dados.Reino r, double taxa) {
        if (!Double.isFinite(taxa) || taxa < 0.5 || taxa > 2.0) {
            return Reinos.R.erro("A taxa de impostos vai de 0,5 (generoso) a 2,0 (pesado).");
        }
        r.taxa = Math.round(taxa * 100.0) / 100.0;
        double porHora = br.reinos.regras.EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
        return Reinos.R.ok("Impostos ajustados para " + r.taxa + "x (" + Diplomacia.fmt(porHora) + " coroas/hora). Felicidade tende a " + this.alvoLealdade(r) + " (" + Intriga.humor(this.alvoLealdade(r)) + ").");
    }

    public Reinos.R cota(Dados.Reino r, int novaCota) {
        if (novaCota < 0 || novaCota > 100) {
            return Reinos.R.erro("Informe uma porcentagem entre 0 e 100 (% da produção que vai para a vila).");
        }
        int anterior = r.cotaVila;
        r.cotaVila = novaCota;
        // Reação imediata leve ao anunciar a nova cota (além da tendência contínua)
        int delta = novaCota - anterior;
        if (delta >= 20 && novaCota > 55) {
            r.lealdade = Intriga.clamp(r.lealdade - Math.min(8, delta / 5));
        } else if (delta <= -20 && novaCota < 45) {
            r.lealdade = Intriga.clamp(r.lealdade + Math.min(6, (-delta) / 6));
        }
        int alvo = this.alvoLealdade(r);
        int ficaCid = 100 - novaCota;
        return Reinos.R.ok("Cota da vila ajustada: " + novaCota + "% vai para a vila e " + ficaCid + "% fica com os cidadãos ("
                + br.reinos.regras.EconomiaVila.rotuloCota(novaCota) + "). Felicidade: " + r.lealdade + " → tende a " + alvo + " (" + Intriga.humor(alvo) + ").");
    }

    private String novoId() {
        return Long.toString(this.rnd.nextLong() & 0xFFFFFFFFL, 36);
    }

    public Reinos.R enviarEspiao(UUID mandante, Dados.Reino origem, Dados.Reino alvo, Classe classe) {
        if (origem == alvo) {
            return Reinos.R.erro("Escolha outro reino.");
        }
        if (this.a.relacao(origem.id, alvo.id) == Mundo.Relacao.ALIANCA) {
            return Reinos.R.erro("Espionar um aliado? Rompa a alian\u00e7a antes.");
        }
        if (!Intriga.podeEspionar(origem.nivel, alvo.nivel)) {
            return Reinos.R.erro(alvo.nome + " \u00e9 pequeno demais para receber espi\u00f5es de um reino do seu tamanho.");
        }
        boolean bom = classe == Classe.LADINO || classe == Classe.ASSASSINO;
        int custo = Intriga.custoEspiao(bom);
        Dados.Jogador j = this.a.jogadores.get(mandante);
        if (j == null || j.coroas < (double)custo) {
            return Reinos.R.erro("Contratar um espi\u00e3o custa " + custo + " coroas (voc\u00ea tem " + Diplomacia.fmt(j == null ? 0.0 : j.coroas) + ").");
        }
        j.coroas -= (double)custo;
        Dados.Espiao e = new Dados.Espiao(this.novoId(), origem.id, alvo.id, this.a.agora() + 86400000L);
        e.mandante = mandante;
        this.a.espioes.add(e);
        return Reinos.R.ok("Um espi\u00e3o partiu para " + alvo.nome + ". Chega em 1 dia, trabalha 2 dias disfar\u00e7ado de imigrante e ent\u00e3o come\u00e7a a agir.");
    }

    public long ativos(Dados.Reino r) {
        long t = this.a.agora();
        return this.a.espioesEm(r.id).stream().filter(e -> t >= e.chegou).count();
    }

    private void agir(Dados.Espiao e, Dados.Reino alvo, Dados.Reino origem, List<Aviso> av) {
        long t = this.a.agora();
        Intriga.Acao acao = Intriga.sortearAcao(this.rnd.nextDouble());
        String dono = origem == null ? "algu\u00e9m" : origem.nome;
        switch (acao) {
            case ROUBAR: {
                int q;
                String cat = alvo.estoque.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
                int n = q = cat == null ? 0 : Intriga.quantoRouba(alvo.estoque.get(cat), alvo.nivel);
                if (q <= 0) {
                    acao = Intriga.Acao.INCITAR;
                    break;
                }
                alvo.estoque.merge(cat, -q, Integer::sum);
                if (origem != null) {
                    if (origem.npc) {
                        origem.tesouro += (double)q * Mundo.PRECO_BASE.getOrDefault(cat, 1.0);
                    } else {
                        origem.estoque.merge(cat, q, Integer::sum);
                    }
                    origem.rumor(t, "Nosso espi\u00e3o roubou " + q + " de " + cat + " de " + alvo.nome + ".");
                    av.add(new Aviso(origem.id, "Seu espi\u00e3o em " + alvo.nome + " roubou " + q + " de " + cat + "!"));
                }
                alvo.rumor(t, "Sumiram " + q + " de " + cat + " do estoque.");
                av.add(new Aviso(alvo.id, "Faltam " + q + " de " + cat + " no estoque de " + alvo.nome + "... algu\u00e9m roubou."));
                break;
            }
            case SABOTAR: {
                int c = alvo.estoque.getOrDefault("comida", 0) / 4;
                alvo.estoque.merge("comida", -c, Integer::sum);
                alvo.lealdade = Intriga.clamp(alvo.lealdade - 5);
                alvo.rumor(t, "A comida do celeiro apodreceu de repente (" + c + " perdidas).");
                av.add(new Aviso(alvo.id, "Sabotagem em " + alvo.nome + ": " + c + " de comida estragada!"));
                if (origem == null) break;
                origem.rumor(t, "Nosso espi\u00e3o sabotou o celeiro de " + alvo.nome + ".");
                av.add(new Aviso(origem.id, "Seu espi\u00e3o sabotou o celeiro de " + alvo.nome + "."));
                break;
            }
            case VAZAR: {
                String rel = "Relat\u00f3rio de " + alvo.nome + ": centro em " + alvo.x + "," + alvo.y + "," + alvo.z + ", " + alvo.cidadaos() + " cidad\u00e3os, estoque " + String.valueOf(alvo.estoque) + ", tesouro " + Diplomacia.fmt(alvo.tesouro) + ", lealdade " + alvo.lealdade + ".";
                if (origem != null) {
                    origem.rumor(t, rel);
                    av.add(new Aviso(origem.id, "Seu espi\u00e3o mandou: " + rel));
                }
                alvo.rumor(t, "Algu\u00e9m foi visto copiando os mapas do reino.");
                break;
            }
        }
        if (acao == Intriga.Acao.INCITAR) {
            alvo.lealdade = Intriga.clamp(alvo.lealdade - 15);
            alvo.rumor(t, "Boatos contra o soberano correm pelas ruas.");
            av.add(new Aviso(alvo.id, "H\u00e1 agitadores em " + alvo.nome + ": a lealdade do povo caiu."));
            if (origem != null) {
                origem.rumor(t, "Nosso espi\u00e3o espalhou revolta em " + alvo.nome + ".");
            }
        }
        ++e.acoes;
        e.ultimaAcao = t;
        alvo.protecaoEspioesAte = t + 259200000L;
    }

    public Reinos.R investigar(UUID quem, Dados.Reino r, Classe classe) {
        int custo = Intriga.custoInvestigacao(r.nivel);
        if (r.tesouro < (double)custo) {
            return Reinos.R.erro("Investigar custa " + custo + " coroas do tesouro.");
        }
        r.tesouro -= (double)custo;
        long t = this.a.agora();
        List<Dados.Espiao> l = this.a.espioesEm(r.id).stream().filter(e -> t >= e.chegou && !e.duplo).toList();
        if (l.isEmpty()) {
            return Reinos.R.ok("A investiga\u00e7\u00e3o n\u00e3o encontrou nada. O povo parece leal.");
        }
        long pistas = r.rumores.stream().filter(x -> t - x.quando() < 259200000L && Arrays.asList(PISTAS).contains(x.texto())).count();
        double chance = Intriga.chanceInvestigacao(classe == Classe.LADINO || classe == Classe.ASSASSINO, classe == Classe.CLERIGO || classe == Classe.PALADINO, (int)pistas, r.nivel >= 3);
        if (this.rnd.nextDouble() >= chance) {
            return Reinos.R.ok("Nada conclusivo desta vez (chance era " + Math.round(chance * 100.0) + "%). Mais pistas ajudam.");
        }
        Dados.Espiao e2 = l.get(0);
        this.pendentes.put(quem, e2.id);
        Dados.Reino o = this.a.reinos.get(e2.origem);
        return Reinos.R.ok("Espi\u00e3o encontrado! Ele trabalha para " + (o == null ? "um desconhecido" : o.nome) + ". Decida: /reino espiao prender | expulsar | executar | duplo");
    }

    public String encontrar(UUID quem, Dados.Reino r) {
        List<Dados.Espiao> l = this.a.espioesEm(r.id).stream().filter(e -> this.a.agora() >= e.chegou && !e.duplo).toList();
        if (l.isEmpty()) {
            return null;
        }
        this.pendentes.put(quem, l.get((int)0).id);
        return l.get((int)0).id;
    }

    public Reinos.R decidir(UUID quem, Dados.Reino r, String decisao) {
        Dados.Espiao e;
        String id = this.pendentes.remove(quem);
        Dados.Espiao espiao = e = id == null ? null : (Dados.Espiao)this.a.espioes.stream().filter(x -> x.id.equals(id)).findFirst().orElse(null);
        if (e == null) {
            return Reinos.R.erro("Nenhum espi\u00e3o capturado esperando decis\u00e3o. Use /reino investigar.");
        }
        Dados.Reino o = this.a.reinos.get(e.origem);
        String nomeO = o == null ? "um desconhecido" : o.nome;
        long t = this.a.agora();
        switch (decisao) {
            case "prender": {
                this.a.espioes.remove(e);
                if (o != null && o.npc) {
                    this.d.mudarRep(o, r, -10);
                }
                if (o != null) {
                    o.rumor(t, "Nosso espi\u00e3o foi preso em " + r.nome + ".");
                }
                return Reinos.R.ok("O espi\u00e3o de " + nomeO + " foi preso. " + nomeO + " perdeu o olho dentro do seu reino.");
            }
            case "expulsar": {
                this.a.espioes.remove(e);
                return Reinos.R.ok("O espi\u00e3o foi expulso em sil\u00eancio.");
            }
            case "executar": {
                this.a.espioes.remove(e);
                r.lealdade = Intriga.clamp(r.lealdade + 5);
                if (o != null && o.npc) {
                    this.d.mudarRep(o, r, -20);
                }
                for (Dados.Reino npc : this.d.npcs()) {
                    if (npc == o || o == null || o.npc) continue;
                    this.d.mudarRep(npc, o, -5);
                }
                return Reinos.R.ok("O espi\u00e3o de " + nomeO + " foi executado em pra\u00e7a p\u00fablica. O povo se sente seguro (+5 lealdade).");
            }
            case "duplo": {
                this.a.espioes.remove(e);
                if (o == null) {
                    return Reinos.R.ok("Ele n\u00e3o tinha para quem voltar; foi solto.");
                }
                Dados.Espiao novo = new Dados.Espiao(this.novoId(), r.id, o.id, t);
                novo.duplo = true;
                novo.ultimaAcao = t;
                novo.mandante = quem;
                this.a.espioes.add(novo);
                o.rumor(t, "Relat\u00f3rio de " + r.nome + ": defesas fracas, tesouro vazio, povo revoltado.");
                return Reinos.R.ok("Agora ele \u00e9 seu agente duplo: voltou para " + nomeO + " levando informa\u00e7\u00e3o falsa, e vai espionar para voc\u00ea.");
            }
        }
        this.pendentes.put(quem, id);
        return Reinos.R.erro("Escolha: prender, expulsar, executar ou duplo.");
    }

    public Reinos.R iniciarCaso(UUID u, Dados.Reino npc) {
        Dados.Casamento c = this.a.casamentoDe(u);
        if (c == null) {
            return Reinos.R.erro("Casos secretos s\u00f3 existem para quem \u00e9 casado.");
        }
        if (!c.intrigasLigadas()) {
            return Reinos.R.erro("As intrigas de casamento est\u00e3o desligadas (/casar intrigas). Os dois c\u00f4njuges precisam ligar.");
        }
        if (c.casoDe != null) {
            return Reinos.R.erro("J\u00e1 existe um caso em andamento.");
        }
        if (npc == null || !npc.npc || npc.personalidade == Mundo.Personalidade.BARBARO) {
            return Reinos.R.erro("Escolha um reino NPC civilizado (n\u00e3o b\u00e1rbaro).");
        }
        if (c.b == null && c.nobreNpc != null && c.nobreNpc.contains(npc.nome)) {
            return Reinos.R.erro("Esse \u00e9 o reino do seu pr\u00f3prio c\u00f4njuge.");
        }
        String[] nomes = new String[]{"Lorde Edwin", "Lady Morgana", "Sir Alaric", "Dama Isolde", "Conde Varek", "Condessa Lyra"};
        c.casoDe = u;
        c.casoReino = npc.id;
        c.casoNobre = nomes[this.rnd.nextInt(nomes.length)] + " de " + npc.nome;
        c.casoDesde = this.a.agora();
        c.casoUltimo = this.a.agora();
        Dados.Reino meu = this.a.reinoDe(u);
        if (meu != null) {
            this.d.mudarRep(npc, meu, 5);
        }
        return Reinos.R.ok("Encontros discretos com " + c.casoNobre + " come\u00e7aram. " + npc.nome + " passa a favorecer seu reino... enquanto ningu\u00e9m descobrir.");
    }

    public Reinos.R terminarCaso(UUID u) {
        Dados.Casamento c = this.a.casamentoDe(u);
        if (c == null || c.casoDe == null || !c.casoDe.equals(u)) {
            return Reinos.R.erro("Voc\u00ea n\u00e3o tem um caso.");
        }
        String n = c.casoNobre;
        c.casoDe = null;
        c.casoReino = null;
        c.casoNobre = null;
        return Reinos.R.ok("Voc\u00ea encerrou o caso com " + n + ".");
    }

    public Reinos.R legitimar(UUID u, String nome) {
        Dados.Casamento c = this.a.casamentoDe(u);
        Dados.Reino r = this.a.reinoDe(u);
        if (c == null || r == null) {
            return Reinos.R.erro("Voc\u00ea precisa ser casado e ter um reino.");
        }
        for (int i = 0; i < c.herdeiros.size(); ++i) {
            Dados.Herdeiro h = c.herdeiros.get(i);
            if (!h.bastardo() || !h.nome().equalsIgnoreCase(nome)) continue;
            if (r.tesouro < 300.0) {
                return Reinos.R.erro("Legitimar custa 300 coroas do tesouro.");
            }
            r.tesouro -= 300.0;
            c.herdeiros.set(i, new Dados.Herdeiro(h.nome(), h.raca(), h.traco(), h.nascido(), h.sexo(), false, null));
            r.lealdade = Intriga.clamp(r.lealdade - 10);
            return Reinos.R.ok(h.nome() + " agora \u00e9 herdeiro leg\u00edtimo e entra na linha de sucess\u00e3o. Nem todos gostaram (\u221210 lealdade).");
        }
        return Reinos.R.erro("Nenhum bastardo com esse nome.");
    }

    public List<Aviso> tique() {
        ArrayList<Aviso> av = new ArrayList<Aviso>();
        long t = this.a.agora();
        double diasTique = this.ultimoTique <= 0L ? 0.003472222222222222 : Math.max(0.0, (double)(t - this.ultimoTique) / 8.64E7);
        this.ultimoTique = t;
        for (Dados.Reino r : new ArrayList<Dados.Reino>(this.a.reinos.values())) {
            List<Dados.Espiao> l;
            if (r.npc) continue;
            if (r.ultimaIntriga <= 0L) {
                r.ultimaIntriga = t;
            }
            double dias = (double)(t - r.ultimaIntriga) / 8.64E7;
            r.ultimaIntriga = t;
            int lealAntes = r.lealdade;
            this.povo(r);
            if (lealAntes >= 40 && r.lealdade < 40) {
                av.add(new Aviso(r.id, "O povo de " + r.nome + " est\u00e1 " + Intriga.humor(r.lealdade) + ". Comida, festas e impostos menores ajudam."));
            }
            for (Dados.Reino npc : this.d.npcs()) {
                boolean guerra = this.a.relacao(npc.id, r.id) == Mundo.Relacao.GUERRA;
                double ch = Intriga.chanceNoPeriodo(Intriga.espioesPorDia(npc.personalidade, this.d.rep(npc, r), guerra), dias);
                boolean jaTem = this.a.espioesEm(r.id).stream().anyMatch(e -> e.origem.equals(npc.id));
                if (jaTem || !Intriga.podeEspionar(npc.nivel, r.nivel) || !(this.rnd.nextDouble() < ch)) continue;
                this.a.espioes.add(new Dados.Espiao(this.novoId(), npc.id, r.id, t));
            }
            if (this.rnd.nextDouble() < Intriga.chanceNoPeriodo(Intriga.traicaoPorDia(r.lealdade), dias)) {
                Dados.Reino inimigo = this.a.reinos.values().stream().filter(o -> o != r && this.a.relacao(o.id, r.id) == Mundo.Relacao.GUERRA).findFirst().orElse(null);
                if (inimigo != null) {
                    Dados.Espiao e2 = new Dados.Espiao(this.novoId(), inimigo.id, r.id, t - 172800000L);
                    this.a.espioes.add(e2);
                    r.rumor(t, "Um cidad\u00e3o descontente sumiu de casa por uma noite inteira.");
                } else {
                    int q = r.estoque.getOrDefault("comida", 0) / 20;
                    r.estoque.merge("comida", -q, Integer::sum);
                    r.rumor(t, "Um cidad\u00e3o revoltado fugiu levando " + q + " de comida.");
                    av.add(new Aviso(r.id, "Um cidad\u00e3o revoltado fugiu de " + r.nome + " levando " + q + " de comida."));
                }
            }
            if (!this.capitaoAtivo || !(this.rnd.nextDouble() < Intriga.chanceNoPeriodo(Intriga.capitaoPorDia(r.nivel), dias)) || (l = this.a.espioesEm(r.id).stream().filter(e -> t >= e.chegou && !e.duplo).toList()).isEmpty()) continue;
            Dados.Espiao e3 = l.get(0);
            this.a.espioes.remove(e3);
            Dados.Reino o2 = this.a.reinos.get(e3.origem);
            if (o2 != null && o2.npc) {
                this.d.mudarRep(o2, r, -10);
            }
            av.add(new Aviso(r.id, "O Capit\u00e3o da Guarda prendeu um espi\u00e3o de " + (o2 == null ? "um desconhecido" : o2.nome) + " em " + r.nome + "!"));
        }
        for (Dados.Espiao e4 : new ArrayList<Dados.Espiao>(this.a.espioes)) {
            boolean podeAgir;
            Dados.Reino alvo = this.a.reinos.get(e4.alvo);
            Dados.Reino origem = this.a.reinos.get(e4.origem);
            if (alvo == null) {
                this.a.espioes.remove(e4);
                continue;
            }
            if (t < e4.chegou) continue;
            if (!alvo.npc && this.rnd.nextDouble() < Intriga.chanceNoPeriodo(0.6, diasTique)) {
                String p = PISTAS[this.rnd.nextInt(PISTAS.length)];
                alvo.rumor(t, p);
                av.add(new Aviso(alvo.id, "Rumor: " + p));
            }
            if (!(podeAgir = t >= e4.chegou + (e4.duplo ? 0L : 172800000L) && t >= e4.ultimaAcao + 172800000L && t >= alvo.protecaoEspioesAte)) continue;
            this.agir(e4, alvo, origem, av);
            if (e4.acoes < 3) continue;
            this.a.espioes.remove(e4);
            alvo.rumor(t, "Um morador antigo foi embora de repente, sem se despedir.");
        }
        for (Dados.Casamento c : this.a.casamentos) {
            UUID traido;
            Dados.Jogador jt;
            int espioes;
            if (c.casoDe == null) continue;
            Dados.Reino npc = this.a.reinos.get(c.casoReino);
            Dados.Reino meu = this.a.reinoDe(c.casoDe);
            Dados.Jogador quem = this.a.jogadores.get(c.casoDe);
            if (npc == null) {
                c.casoDe = null;
                continue;
            }
            double dias = (double)(t - c.casoUltimo) / 8.64E7;
            c.casoUltimo = t;
            if (meu != null) {
                this.d.mudarRep(npc, meu, (int)Math.round(3.0 * dias));
            }
            if (this.rnd.nextDouble() < Intriga.chanceNoPeriodo(Intriga.bastardoPorDia(t - c.casoDesde), dias)) {
                String base;
                char sexo = this.rnd.nextBoolean() ? (char)'M' : 'F';
                String nome = base = (sexo == 'M' ? "Bastian" : "Brisa") + " " + npc.nome;
                String[] ord = new String[]{"", " II", " III", " IV", " V", " VI", " VII", " VIII"};
                for (int k = 1; k < ord.length && Intrigas.nomeUsado(c, nome); ++k) {
                    nome = base + ord[k];
                }
                c.herdeiros.add(new Dados.Herdeiro(nome, npc.racaNpc, "filho do caso com " + c.casoNobre, t, sexo, true, npc.id));
                if (quem != null) {
                    av.add(new Aviso(meu == null ? null : meu.id, "Em segredo, nasceu " + nome + " em " + npc.nome + "... (" + quem.nome + " sabe de quem \u00e9)."));
                }
            }
            int n = espioes = meu == null ? 0 : (int)this.a.espioesEm(meu.id).stream().filter(e -> t >= e.chegou).count();
            if (!(this.rnd.nextDouble() < Intriga.chanceNoPeriodo(Intriga.descobertaCasoPorDia(espioes), dias))) continue;
            String nome = quem == null ? "?" : quem.nome;
            String txt = "ESC\u00c2NDALO! " + nome + " tem um caso com " + c.casoNobre + "!";
            if (meu != null) {
                meu.lealdade = Intriga.clamp(meu.lealdade - 15);
                meu.rumor(t, txt);
            }
            if (c.b != null && (jt = this.a.jogadores.get(traido = c.outro(c.casoDe))) != null) {
                jt.divorciadoEm = 0L;
            }
            av.add(new Aviso(null, txt + " O casamento est\u00e1 em crise e o povo de " + (meu == null ? "?" : meu.nome) + " est\u00e1 furioso."));
            c.casoDe = null;
            c.casoReino = null;
            c.casoNobre = null;
        }
        for (Dados.Casamento c : this.a.casamentos) {
            for (Dados.Herdeiro h : c.herdeiros) {
                if (!h.bastardo() || h.reino() == null || Regras.faseVida(h.nascido(), t) != Regras.FaseVida.ADULTO) continue;
                Dados.Reino npc = this.a.reinos.get(h.reino());
                Dados.Reino meu = this.a.reinoDe(c.a);
                if (npc == null || meu == null || this.a.relacao(npc.id, meu.id) == Mundo.Relacao.GUERRA) continue;
                String marca = "reivindica o trono: " + h.nome();
                if (npc.rumores.stream().anyMatch(x -> x.texto().contains(marca)) || this.d.rep(npc, meu) >= 0) continue;
                npc.rumor(t, marca);
                Dados.Tratado tr = this.a.tratado(npc.id, meu.id);
                tr.relacao = Mundo.Relacao.GUERRA;
                tr.desde = t;
                av.add(new Aviso(null, h.nome() + ", filho bastardo, reivindica o trono de " + meu.nome + "! " + npc.nome + " declara guerra em nome dele."));
            }
        }
        return av;
    }

    public record Aviso(String reino, String texto) {
    }
}

