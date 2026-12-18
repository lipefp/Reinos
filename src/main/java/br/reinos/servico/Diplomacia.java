/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.dados.Armazem;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Reinos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class Diplomacia {
    private final Armazem a;
    private final Random rnd;
    private final Map<String, String> propostas = new HashMap<String, String>();
    private static final String[] NOMES_REINO = new String[]{"Valdoria", "Khazrim", "Brennar", "Ulthar", "Grakmor", "Sylvanor", "Morvath", "Ostrega", "Tharnis", "Elderan"};
    private static final String[] NOMES_REI = new String[]{"Aldric", "Brunhilda", "Corvin", "Dagna", "Eldrin", "Freya", "Gorm", "Hilda", "Ivar", "Jorunn"};

    /** Dias reais em que um reino recém-fundado não sofre declaração de guerra nem raid de NPC. */
    public double protecaoNovatoDias = 3.0;

    public Diplomacia(Armazem a, Random rnd) {
        this.a = a;
        this.rnd = rnd;
    }

    public Dados.Reino criarNpc(String nome, Raca raca, Mundo.Personalidade p, String mundo, int x, int y, int z) {
        long t;
        String id = nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        Dados.Reino r = new Dados.Reino(id, nome);
        r.sementeBase = java.util.UUID.randomUUID().getMostSignificantBits();
        r.versaoProjeto = PlantaAldeia.versaoNova(raca);
        r.npc = true;
        r.racaNpc = raca;
        r.personalidade = p;
        int i = this.rnd.nextInt(NOMES_REI.length);
        r.nomeRei = NOMES_REI[i];
        r.sexoRei = (char)(i % 2 == 0 ? 77 : 70);
        r.fundadoEm = t = this.a.agora();
        r.nivelDesde = t;
        r.ultimaProducao = t;
        r.ultimaDeriva = t;
        r.ultimaSaturacao = t;
        r.ultimoImposto = t;
        r.mundo = mundo;
        r.x = x;
        r.y = y;
        r.z = z;
        r.tesouro = 500.0;
        this.novaMissao(r);
        this.a.reinos.put(id, r);
        if (p == Mundo.Personalidade.BARBARO) {
            for (Dados.Reino j : this.jogadores()) {
                this.declarar(r, j);
            }
        }
        return r;
    }

    public String nomeLivre(int i) {
        for (int k = 0; k < NOMES_REINO.length; ++k) {
            String n = NOMES_REINO[(i + k) % NOMES_REINO.length];
            if (this.a.reinos.containsKey(n.toLowerCase(Locale.ROOT))) continue;
            return n;
        }
        return "Reino " + (i + 1);
    }

    public List<Dados.Reino> npcs() {
        return this.a.reinos.values().stream().filter(r -> r.npc).toList();
    }

    public List<Dados.Reino> jogadores() {
        return this.a.reinos.values().stream().filter(r -> !r.npc).toList();
    }

    public String titulo(Dados.Reino npc) {
        return (npc.sexoRei == 'F' ? "Rainha " : "Rei ") + npc.nomeRei;
    }

    private Raca racaDoDono(Dados.Reino r) {
        if (r.npc) {
            return r.racaNpc;
        }
        Dados.Jogador d = r.dono == null ? null : this.a.jogadores.get(r.dono);
        return d == null ? null : d.raca;
    }

    public int rep(Dados.Reino npc, Dados.Reino jog) {
        return npc.reputacao.computeIfAbsent(jog.id, k -> {
            Raca rn = npc.racaNpc;
            Raca rj = this.racaDoDono(jog);
            return Mundo.repInicial(rn == null ? null : rn.name(), rj == null ? null : rj.name(), npc.personalidade);
        });
    }

    public void mudarRep(Dados.Reino npc, Dados.Reino jog, int delta) {
        npc.reputacao.put(jog.id, Mundo.clamp(this.rep(npc, jog) + delta));
    }

    public Mundo.Relacao relacao(Dados.Reino x, Dados.Reino y) {
        return this.a.relacao(x.id, y.id);
    }

    private void atualizarMercado(Dados.Reino npc) {
        long t = this.a.agora();
        long dt = t - npc.ultimaSaturacao;
        npc.saturacao.replaceAll((k, v) -> Mundo.decairSaturacao(v, dt));
        npc.ultimaSaturacao = t;
    }

    public double cotacaoVenda(Dados.Reino npc, Dados.Reino jog, String cat) {
        this.atualizarMercado(npc);
        int rep = jog == null ? 0 : this.rep(npc, jog);
        return Mundo.precoVenda(cat, rep, npc.personalidade, npc.saturacao.getOrDefault(cat, 0.0));
    }

    public double cotacaoCompra(Dados.Reino npc, Dados.Reino jog, String cat) {
        int rep = jog == null ? 0 : this.rep(npc, jog);
        return Mundo.precoCompra(cat, rep, npc.personalidade);
    }

    public double vender(Dados.Reino npc, Dados.Reino jog, String cat, int qtd) {
        if (qtd <= 0 || npc.personalidade == Mundo.Personalidade.BARBARO) {
            return 0.0;
        }
        if (jog != null && this.relacao(npc, jog) == Mundo.Relacao.GUERRA) {
            return 0.0;
        }
        this.atualizarMercado(npc);
        int rep = jog == null ? 0 : this.rep(npc, jog);
        double sat = npc.saturacao.getOrDefault(cat, 0.0);
        double valor = Mundo.valorVenda(cat, qtd, rep, npc.personalidade, sat);
        if (valor <= 0.0) {
            return 0.0;
        }
        npc.saturacao.put(cat, sat + (double)qtd);
        if (jog != null) {
            this.mudarRep(npc, jog, Mundo.repPorComercio(valor, npc.personalidade));
        }
        return Math.floor(valor * 100.0) / 100.0;
    }

    public double custoCompra(Dados.Reino npc, Dados.Reino jog, String cat, int qtd) {
        if (npc.personalidade == Mundo.Personalidade.BARBARO) {
            return 0.0;
        }
        if (jog != null && this.relacao(npc, jog) == Mundo.Relacao.GUERRA) {
            return 0.0;
        }
        return Math.ceil(this.cotacaoCompra(npc, jog, cat) * (double)qtd * 100.0) / 100.0;
    }

    public Reinos.R venderDoEstoque(Dados.Reino jog, Dados.Reino npc, String cat, int qtd) {
        int tem = jog.estoque.getOrDefault(cat, 0);
        if (tem < qtd) {
            return Reinos.R.erro("O estoque s\u00f3 tem " + tem + " de " + cat + ".");
        }
        double v = this.vender(npc, jog, cat, qtd);
        if (v <= 0.0) {
            return Reinos.R.erro(npc.nome + " n\u00e3o comercia com voc\u00ea agora.");
        }
        jog.estoque.put(cat, tem - qtd);
        jog.tesouro += v;
        return Reinos.R.ok("Vendeu " + qtd + " de " + cat + " para " + npc.nome + " por " + Diplomacia.fmt(v) + " coroas. Reputa\u00e7\u00e3o: " + this.rep(npc, jog) + ".");
    }

    public Reinos.R comprarParaEstoque(Dados.Reino jog, Dados.Reino npc, String cat, int qtd) {
        double custo = this.custoCompra(npc, jog, cat, qtd);
        if (custo <= 0.0) {
            return Reinos.R.erro(npc.nome + " n\u00e3o vende para voc\u00ea agora.");
        }
        if (jog.tesouro < custo) {
            return Reinos.R.erro("O tesouro tem " + Diplomacia.fmt(jog.tesouro) + " coroas; precisa de " + Diplomacia.fmt(custo) + ".");
        }
        jog.tesouro -= custo;
        jog.estoque.merge(cat, qtd, Integer::sum);
        this.mudarRep(npc, jog, Mundo.repPorComercio(custo, npc.personalidade));
        return Reinos.R.ok("Comprou " + qtd + " de " + cat + " de " + npc.nome + " por " + Diplomacia.fmt(custo) + " coroas.");
    }

    public Reinos.R presente(Dados.Reino jog, Dados.Reino npc, int coroas) {
        if (coroas <= 0) {
            return Reinos.R.erro("Valor inv\u00e1lido.");
        }
        if (jog.tesouro < (double)coroas) {
            return Reinos.R.erro("O tesouro n\u00e3o tem " + coroas + " coroas.");
        }
        jog.tesouro -= (double)coroas;
        npc.tesouro += (double)coroas;
        int d = Mundo.repPorPresente(coroas);
        this.mudarRep(npc, jog, d);
        return Reinos.R.ok(this.titulo(npc) + " de " + npc.nome + " agradece o presente. Reputa\u00e7\u00e3o +" + d + " (agora " + this.rep(npc, jog) + ").");
    }

    public Reinos.R pagar(Dados.Reino de, Dados.Reino para, int coroas) {
        if (coroas <= 0 || de.tesouro < (double)coroas) {
            return Reinos.R.erro("O tesouro n\u00e3o tem " + coroas + " coroas.");
        }
        de.tesouro -= (double)coroas;
        para.tesouro += (double)coroas;
        if (para.npc) {
            this.mudarRep(para, de, Mundo.repPorPresente(coroas));
        }
        return Reinos.R.ok(de.nome + " pagou " + coroas + " coroas a " + para.nome + ".");
    }

    public void novaMissao(Dados.Reino npc) {
        String[] cats = new String[]{"madeira", "pedra", "comida", "ferro", "couro"};
        String c = cats[this.rnd.nextInt(cats.length)];
        int nivel = Math.max(1, npc.nivel);
        int qtd = switch (c) {
            case "ferro" -> 8 * nivel;
            case "couro" -> 6 * nivel;
            case "pedra" -> 64 * nivel;
            default -> 32 * nivel;
        };
        npc.missaoCat = c;
        npc.missaoQtd = qtd;
        npc.missaoRecompensa = (int)Math.round(Mundo.PRECO_BASE.get(c) * (double)qtd * 1.5);
    }

    public Reinos.R cumprirMissao(Dados.Reino jog, Dados.Reino npc) {
        if (npc.missaoCat == null) {
            return Reinos.R.erro("Nenhuma miss\u00e3o.");
        }
        if (this.relacao(jog, npc) == Mundo.Relacao.GUERRA) {
            return Reinos.R.erro("Em guerra ningu\u00e9m aceita sua ajuda.");
        }
        int tem = jog.estoque.getOrDefault(npc.missaoCat, 0);
        if (tem < npc.missaoQtd) {
            return Reinos.R.erro("Miss\u00e3o: entregar " + npc.missaoQtd + " de " + npc.missaoCat + ". O estoque tem " + tem + ".");
        }
        jog.estoque.put(npc.missaoCat, tem - npc.missaoQtd);
        jog.tesouro += (double)npc.missaoRecompensa;
        this.mudarRep(npc, jog, 15);
        String m = "Miss\u00e3o cumprida para " + npc.nome + ": +" + npc.missaoRecompensa + " coroas e +15 de reputa\u00e7\u00e3o (agora " + this.rep(npc, jog) + ").";
        this.novaMissao(npc);
        return Reinos.R.ok(m);
    }

    private void declarar(Dados.Reino x, Dados.Reino y) {
        Dados.Tratado t = this.a.tratado(x.id, y.id);
        t.relacao = Mundo.Relacao.GUERRA;
        t.desde = this.a.agora();
    }

    public Reinos.R declararGuerra(Dados.Reino de, Dados.Reino alvo) {
        if (de == alvo) {
            return Reinos.R.erro("N\u00e3o d\u00e1 para declarar guerra a si mesmo.");
        }
        if (this.relacao(de, alvo) == Mundo.Relacao.GUERRA) {
            return Reinos.R.erro("Voc\u00eas j\u00e1 est\u00e3o em guerra.");
        }
        Dados.Tratado t = this.a.tratados.get(Dados.chave(de.id, alvo.id));
        if (t != null && t.relacao == Mundo.Relacao.TREGUA && this.a.agora() < t.tregaAte) {
            return Reinos.R.erro("H\u00e1 uma tr\u00e9gua at\u00e9 daqui a " + Regras.duracao(t.tregaAte - this.a.agora()) + ".");
        }
        for (Dados.Casamento c : this.a.casamentos) {
            if (c.b == null || (this.a.reinoDe(c.a) != de || this.a.reinoDe(c.b) != alvo) && (this.a.reinoDe(c.a) != alvo || this.a.reinoDe(c.b) != de)) continue;
            return Reinos.R.erro("Os soberanos s\u00e3o casados. Div\u00f3rcio antes da guerra.");
        }
        this.declarar(de, alvo);
        if (alvo.npc) {
            this.mudarRep(alvo, de, -30);
        }
        return Reinos.R.ok(de.nome + " declarou guerra a " + alvo.nome + "!");
    }

    public Reinos.R pedirPazNpc(Dados.Reino jog, Dados.Reino npc, boolean pagar) {
        if (this.relacao(jog, npc) != Mundo.Relacao.GUERRA) {
            return Reinos.R.erro("Voc\u00eas n\u00e3o est\u00e3o em guerra.");
        }
        int rep = this.rep(npc, jog);
        if (!Mundo.aceitaPazGratis(npc.personalidade, rep)) {
            int custo = Mundo.custoPaz(npc.nivel, npc.personalidade);
            if (!pagar) {
                return Reinos.R.erro(this.titulo(npc) + " s\u00f3 aceita paz com tributo de " + custo + " coroas. Use pagar.");
            }
            if (jog.tesouro < (double)custo) {
                return Reinos.R.erro("O tributo \u00e9 " + custo + " coroas; o tesouro tem " + Diplomacia.fmt(jog.tesouro) + ".");
            }
            jog.tesouro -= (double)custo;
            npc.tesouro += (double)custo;
        }
        this.tregua(jog, npc);
        this.mudarRep(npc, jog, 15);
        return Reinos.R.ok("Paz com " + npc.nome + ". Tr\u00e9gua de 3 dias.");
    }

    private void tregua(Dados.Reino x, Dados.Reino y) {
        Dados.Tratado t = this.a.tratado(x.id, y.id);
        t.relacao = Mundo.Relacao.TREGUA;
        t.desde = this.a.agora();
        t.tregaAte = this.a.agora() + 259200000L;
    }

    public Reinos.R pedirAliancaNpc(Dados.Reino jog, Dados.Reino npc) {
        int rep = this.rep(npc, jog);
        if (!Mundo.aceitaAlianca(npc.personalidade, rep, this.relacao(jog, npc))) {
            return Reinos.R.erro(this.titulo(npc) + " recusa. " + (String)(npc.personalidade == Mundo.Personalidade.BARBARO ? "B\u00e1rbaros n\u00e3o fazem alian\u00e7as." : "Reputa\u00e7\u00e3o " + rep + "/60."));
        }
        Dados.Tratado t = this.a.tratado(jog.id, npc.id);
        t.relacao = Mundo.Relacao.ALIANCA;
        t.desde = this.a.agora();
        return Reinos.R.ok(npc.nome + " agora \u00e9 aliado de " + jog.nome + "!");
    }

    public String propostaRecebida(Dados.Reino quem, Dados.Reino de) {
        if (quem == null || de == null) return null;
        return this.propostas.get(de.id + ">" + quem.id);
    }

    public String propostaEnviada(Dados.Reino de, Dados.Reino para) {
        if (de == null || para == null) return null;
        return this.propostas.get(de.id + ">" + para.id);
    }

    public Reinos.R propor(Dados.Reino de, Dados.Reino para, String tipo) {
        if (de == para) {
            return Reinos.R.erro("Escolha outro reino.");
        }
        if (tipo.equals("paz") && this.relacao(de, para) != Mundo.Relacao.GUERRA) {
            return Reinos.R.erro("Voc\u00eas n\u00e3o est\u00e3o em guerra.");
        }
        if (tipo.equals("alianca") && this.relacao(de, para) == Mundo.Relacao.GUERRA) {
            return Reinos.R.erro("Fa\u00e7am a paz primeiro.");
        }
        if (tipo.equals("alianca") && this.relacao(de, para) == Mundo.Relacao.ALIANCA) {
            return Reinos.R.erro("J\u00e1 s\u00e3o aliados.");
        }
        this.propostas.put(de.id + ">" + para.id, tipo);
        return Reinos.R.ok("Proposta de " + (tipo.equals("paz") ? "paz" : "alian\u00e7a") + " enviada a " + para.nome + ".");
    }

    public Reinos.R aceitar(Dados.Reino quem, Dados.Reino de) {
        String tipo = this.propostas.remove(de.id + ">" + quem.id);
        if (tipo == null) {
            return Reinos.R.erro("Nenhuma proposta de " + de.nome + ".");
        }
        if (tipo.equals("paz")) {
            this.tregua(quem, de);
            return Reinos.R.ok("Paz entre " + de.nome + " e " + quem.nome + ". Tr\u00e9gua de 3 dias.");
        }
        Dados.Tratado t = this.a.tratado(quem.id, de.id);
        t.relacao = Mundo.Relacao.ALIANCA;
        t.desde = this.a.agora();
        return Reinos.R.ok(de.nome + " e " + quem.nome + " agora s\u00e3o aliados!");
    }

    public Reinos.R romperAlianca(Dados.Reino de, Dados.Reino com) {
        if (this.relacao(de, com) != Mundo.Relacao.ALIANCA) {
            return Reinos.R.erro("Voc\u00eas n\u00e3o s\u00e3o aliados.");
        }
        this.a.tratado((String)de.id, (String)com.id).relacao = Mundo.Relacao.NEUTRO;
        if (com.npc) {
            this.mudarRep(com, de, -25);
        }
        return Reinos.R.ok(de.nome + " rompeu a alian\u00e7a com " + com.nome + ".");
    }

    public List<Evento> tique(Set<String> raidsPermitidas) {
        ArrayList<Evento> ev = new ArrayList<Evento>();
        long t = this.a.agora();
        List<Dados.Reino> js = this.jogadores();
        int[] niveis = js.stream().mapToInt(r -> r.nivel).toArray();
        for (Dados.Tratado tr : this.a.tratados.values()) {
            if (tr.relacao != Mundo.Relacao.TREGUA || t < tr.tregaAte) continue;
            tr.relacao = Mundo.Relacao.NEUTRO;
        }
        for (Dados.Reino npc : this.npcs()) {
            int novoNivel = Mundo.nivelNpc(npc.fundadoEm, t, npc.personalidade);
            if (novoNivel > npc.nivel) {
                npc.nivel = novoNivel;
                npc.nivelDesde = t;
                ev.add(new Evento(npc.nome + " cresceu e agora \u00e9 " + Regras.nomeNivel(novoNivel) + ".", null, null));
            }
            this.atualizarMercado(npc);
            double dias = (double)(t - npc.ultimaDeriva) / 8.64E7;
            npc.ultimaDeriva = t;
            for (Dados.Reino j : js) {
                long trega;
                int antes = this.rep(npc, j);
                // a deriva só conta o tempo em que o reino já existia (antes, um reino recém-fundado "herdava" horas de antipatia)
                double diasJ = Math.max(0.0, Math.min(dias, (double)(t - j.fundadoEm) / 8.64E7));
                npc.reputacao.put(j.id, Mundo.deriva(antes, npc.personalidade, diasJ, Mundo.disparou(j.nivel, niveis)));
                boolean novato = t - j.fundadoEm < (long)(this.protecaoNovatoDias * 8.64E7);
                Dados.Tratado tr = this.a.tratados.get(Dados.chave(npc.id, j.id));
                Mundo.Relacao rel = tr == null ? Mundo.Relacao.NEUTRO : tr.relacao;
                long l = trega = tr == null ? 0L : tr.tregaAte;
                if (!novato && Mundo.declaraGuerra(npc.personalidade, this.rep(npc, j), npc.nivel, j.nivel, rel, trega, t)) {
                    this.declarar(npc, j);
                    ev.add(new Evento(this.titulo(npc) + " de " + npc.nome + " declarou guerra a " + j.nome + "!", null, null));
                }
                if (novato || this.relacao(npc, j) != Mundo.Relacao.GUERRA || !raidsPermitidas.contains(j.id) || !(dias > 0.0) || !(this.rnd.nextDouble() < Math.min(1.0, Mundo.raidsPorDia(npc.personalidade) * dias))) continue;
                ev.add(new Evento("Uma raid de " + npc.nome + " est\u00e1 chegando em " + j.nome + "!", npc.id, j.id));
            }
        }
        return ev;
    }

    public static String fmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v).replace('.', ',');
    }

    public record Evento(String texto, String raidNpc, String raidAlvo) {
    }
}

