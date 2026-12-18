/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.dados.Armazem;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class Reinos {
    private final Armazem a;
    private final Map<UUID, Map.Entry<UUID, Long>> pedidos = new HashMap<UUID, Map.Entry<UUID, Long>>();
    private final Random rnd = new Random();

    public Reinos(Armazem a) {
        this.a = a;
    }

    private static String slug(String nome) {
        return nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    /** Cada raça tem um só reino de jogadores: quem quiser a mesma raça entra no reino que já existe. */
    public boolean umaRacaPorReino = true;

    /** Reino de jogadores (não NPC) cuja raça é r: a raça do soberano. */
    public Dados.Reino reinoDaRaca(br.reinos.modelo.Raca r) {
        if (r == null) return null;
        for (Dados.Reino o : this.a.reinos.values()) {
            if (o.npc || o.dono == null) continue;
            Dados.Jogador d = this.a.jogadores.get(o.dono);
            if (d != null && d.raca == r) return o;
        }
        return null;
    }

    public R validarFundacao(UUID dono, String nomeJogador, String nome, String mundo, int x, int y, int z) {
        Dados.Jogador j = this.a.jogador(dono, nomeJogador);
        if (j.reino != null) {
            return R.erro("Voc\u00ea j\u00e1 faz parte de um reino.");
        }
        Dados.Reino mesmaRaca = this.umaRacaPorReino ? this.reinoDaRaca(j.raca) : null;
        if (mesmaRaca != null) {
            Dados.Jogador soberano = this.a.jogadores.get(mesmaRaca.dono);
            return R.erro("J\u00e1 existe o reino da ra\u00e7a " + j.raca.masculino + ": " + mesmaRaca.nome + (soberano != null && soberano.nome != null ? " (soberano " + soberano.nome + ")" : "")
                    + ". Cada ra\u00e7a tem um s\u00f3 reino: pe\u00e7a um convite e use /reino entrar " + mesmaRaca.id + ", ou escolha outra ra\u00e7a.");
        }
        if (nome == null || nome.isBlank() || nome.length() > 24) {
            return R.erro("Escolha um nome de at\u00e9 24 letras.");
        }
        String id = Reinos.slug(nome);
        if (id.isEmpty() || this.a.reinos.containsKey(id)) {
            return R.erro("J\u00e1 existe um reino com esse nome.");
        }
        for (Dados.Reino o : this.a.reinos.values()) {
            double d;
            if (o.mundo == null || !o.mundo.equals(mundo) || !((d = Math.hypot(o.x - x, o.z - z)) < (double)(o.raio() + 32))) continue;
            return R.erro("Muito perto do territ\u00f3rio de " + o.nome + ".");
        }
        return R.ok("Local disponível.");
    }

    public R fundar(UUID dono, String nomeJogador, String nome, String mundo, int x, int y, int z) {
        R validacao=validarFundacao(dono,nomeJogador,nome,mundo,x,y,z);
        if(!validacao.ok())return validacao;
        Dados.Jogador j=this.a.jogador(dono,nomeJogador);
        String id=Reinos.slug(nome);
        long t = this.a.agora();
        Dados.Reino r = new Dados.Reino(id, nome.trim());
        r.sementeBase = java.util.UUID.randomUUID().getMostSignificantBits();
        r.versaoProjeto = PlantaAldeia.versaoNova(j.raca);
        r.dono = dono;
        r.membros.add(dono);
        r.fundadoEm = t;
        r.nivelDesde = t;
        r.ultimaProducao = t;
        r.ultimoImposto = t;
        r.mundo = mundo;
        r.x = x;
        r.y = y;
        r.z = z;
        this.a.reinos.put(id, r);
        j.reino = id;
        return R.ok("O reino " + r.nome + " foi fundado! Seus 3 primeiros cidad\u00e3os chegaram.");
    }

    public void produzir(Dados.Reino r) {
        long t = this.a.agora();
        double prodMult = r.npc ? 1.0 : br.reinos.regras.EconomiaVila.multiplicadorProdutividade(r.lealdade);
        int cota = r.npc ? 100 : br.reinos.regras.EconomiaVila.limitarCota(r.cotaVila);
        Regras.producao(r.nivel, r.cidadaos(), r.ultimaProducao, t).forEach((k, v) -> {
            double total = v * prodMult;
            var div = br.reinos.regras.EconomiaVila.dividir(total, cota);
            r.producao.merge((String)k, div.paraVila(), Double::sum);
            int pCid = (int) Math.floor(div.paraCidadao());
            if (!r.npc && pCid > 0) {
                r.reservaCidadaos.merge((String)k, pCid, Integer::sum);
            }
        });
        Map<String, Double> teto = Regras.producao(r.nivel, r.cidadaos(), 0L, 172800000L);
        r.producao.replaceAll((k, v) -> Math.min(v, teto.getOrDefault(k, (Double)v)));
        r.ultimaProducao = t;
        if (r.ultimoImposto <= 0L) {
            r.ultimoImposto = t;
        }
        long dt = Math.max(0L, Math.min(t - r.ultimoImposto, 172800000L));
        double taxaHora = r.npc
                ? Mundo.impostoPorHora(r.cidadaos(), r.nivel)
                : br.reinos.regras.EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
        r.tesouro += taxaHora * (double)dt / 3600000.0;
        r.ultimoImposto = t;
    }

    public Map<String, Integer> recolherParaEstoque(Dados.Reino r) {
        this.produzir(r);
        LinkedHashMap<String, Integer> entrou = new LinkedHashMap<String, Integer>();
        r.producao.replaceAll((k, v) -> {
            int inteiro = (int)Math.floor(v);
            if (inteiro > 0) {
                r.estoque.merge((String)k, inteiro, Integer::sum);
                entrou.put((String)k, inteiro);
            }
            return v - (double)inteiro;
        });
        return entrou;
    }

    public void depositar(Dados.Reino r, String categoria, int qtd) {
        r.estoque.merge(categoria, qtd, Integer::sum);
    }

    public int retirar(Dados.Reino r, String categoria, int qtd) {
        int tem = r.estoque.getOrDefault(categoria, 0);
        int tirou = Math.min(tem, qtd);
        r.estoque.put(categoria, tem - tirou);
        return tirou;
    }

    public R evoluir(Dados.Reino r) {
        if (!r.npc) {
            if (!br.reinos.regras.Ampliacao.concluir(r, a.agora())) return R.erro("A ampliação precisa ser concluída pelos cidadãos. Use /reino evoluir e /reino requisitos.");
            return R.ok(r.nome + " agora é " + Regras.nomeNivel(r.nivel) + "!");
        }
        this.recolherParaEstoque(r);
        Regras.Avaliacao av = Regras.avaliarEvolucao(r.nivel, r.nivelDesde, this.a.agora(), this.a.maiorNivel(), r.estoque);
        int alvo = r.nivel + 1;
        switch (av.bloqueio()) {
            case TEMPO: {
                return R.erro("Ainda falta " + Regras.duracao(av.faltaMs()) + " para " + r.nome + " virar " + Regras.nomeNivel(alvo) + "." + (String)(av.faltaRecursos().isEmpty() ? "" : " Recursos que faltam: " + String.valueOf(av.faltaRecursos())));
            }
            case RECURSOS: {
                return R.erro("Faltam recursos para virar " + Regras.nomeNivel(alvo) + ": " + String.valueOf(av.faltaRecursos()));
            }
        }
        Regras.recursosParaNivel(alvo).forEach((k, v) -> r.estoque.merge((String)k, -v.intValue(), Integer::sum));
        r.nivel = alvo;
        r.nivelDesde = this.a.agora();
        return R.ok(r.nome + " agora \u00e9 " + Regras.nomeNivel(alvo) + "! Cidad\u00e3os: " + r.cidadaos() + ", territ\u00f3rio: " + r.raio() + " blocos.");
    }

    public R expandir(UUID quem, int blocos, double custoPorBloco, int raioMax, boolean gratis) {
        Dados.Reino r = this.a.reinoDe(quem);
        if (r == null) {
            return R.erro("Voc\u00ea n\u00e3o tem reino.");
        }
        if (!quem.equals(r.dono) && !gratis) {
            return R.erro("S\u00f3 o soberano pode expandir o territ\u00f3rio do reino.");
        }
        if (blocos < 1 || blocos > 100) {
            return R.erro("Informe entre 1 e 100 blocos de raio por expans\u00e3o.");
        }
        int atual = r.raio();
        int novo = atual + blocos;
        if (novo > raioMax) {
            return R.erro("Limite m\u00e1ximo de raio do servidor: " + raioMax + " blocos (atual: " + atual + ").");
        }
        for (Dados.Reino o : this.a.reinos.values()) {
            if (o == r || o.mundo == null || !o.mundo.equals(r.mundo)) continue;
            double d = Math.hypot(o.x - r.x, o.z - r.z);
            if (d < (double)(novo + o.raio() + 8)) {
                int maxLivre = Math.max(0, (int)Math.floor(d - o.raio() - 8) - atual);
                return R.erro("Essa expans\u00e3o encostaria no territ\u00f3rio de " + o.nome + " (m\u00e1ximo livre nessa dire\u00e7\u00e3o: +" + maxLivre + " blocos).");
            }
        }
        double custo = gratis ? 0.0 : (double)blocos * Math.max(0.0, custoPorBloco);
        if (custo > 0.0) {
            Dados.Jogador j = this.a.jogadores.get(quem);
            double pessoal = j == null ? 0.0 : j.coroas;
            if (pessoal + r.tesouro + 1e-6 < custo) {
                return R.erro("Faltam coroas: precisa de " + Diplomacia.fmt(custo) + " coroas (voc\u00ea: " + Diplomacia.fmt(pessoal) + " + tesouro: " + Diplomacia.fmt(r.tesouro) + ").");
            }
            double doJogador = Math.min(pessoal, custo);
            if (j != null) j.coroas -= doJogador;
            double doTesouro = custo - doJogador;
            if (doTesouro > 0.0) r.tesouro = Math.max(0.0, r.tesouro - doTesouro);
        }
        r.raioExtra += blocos;
        return R.ok(r.nome + " expandido em +" + blocos + " blocos! Novo raio: " + r.raio() + " blocos"
                + (custo > 0.0 ? " (-" + Diplomacia.fmt(custo) + " coroas)." : " (gr\u00e1tis)."));
    }

    public R convidar(UUID dono, UUID alvo) {
        Dados.Reino r = this.a.reinoDe(dono);
        if (r == null || !dono.equals(r.dono)) {
            return R.erro("S\u00f3 o soberano pode convidar.");
        }
        r.convites.add(alvo);
        return R.ok("Convite enviado.");
    }

    public R entrar(UUID u, String nome, String reinoId) {
        Dados.Jogador j = this.a.jogador(u, nome);
        if (j.reino != null) {
            return R.erro("Saia do seu reino antes.");
        }
        Dados.Reino r = this.a.reinos.get(reinoId);
        if (r == null) {
            return R.erro("Reino n\u00e3o encontrado.");
        }
        if (!r.convites.remove(u)) {
            return R.erro("Voc\u00ea n\u00e3o foi convidado por " + r.nome + ".");
        }
        r.membros.add(u);
        j.reino = r.id;
        return R.ok("Voc\u00ea agora faz parte de " + r.nome + ".");
    }

    public R sair(UUID u) {
        Dados.Jogador j = this.a.jogadores.get(u);
        Dados.Reino r = this.a.reinoDe(u);
        if (r == null) {
            return R.erro("Voc\u00ea n\u00e3o est\u00e1 em um reino.");
        }
        if (u.equals(r.dono) && r.membros.size() > 1) {
            return R.erro("Passe a coroa antes de sair (/reino coroa <jogador>).");
        }
        r.membros.remove(u);
        j.reino = null;
        if (r.membros.isEmpty()) {
            this.a.reinos.remove(r.id);
        }
        return R.ok("Voc\u00ea deixou " + r.nome + ".");
    }

    public boolean aliados(Dados.Reino x, Dados.Reino y) {
        if (x == null || y == null) {
            return false;
        }
        if (x == y) {
            return true;
        }
        if (this.a.relacao(x.id, y.id) == Mundo.Relacao.ALIANCA) {
            return true;
        }
        for (Dados.Casamento c : this.a.casamentos) {
            if (c.b == null) continue;
            Dados.Reino ra = this.a.reinoDe(c.a);
            Dados.Reino rb = this.a.reinoDe(c.b);
            if ((ra != x || rb != y) && (ra != y || rb != x)) continue;
            return true;
        }
        return false;
    }

    public boolean casados(UUID x, UUID y) {
        Dados.Casamento c = this.a.casamentoDe(x);
        return c != null && y.equals(c.outro(x));
    }

    public boolean temAcesso(UUID u, Dados.Reino dono) {
        if (dono == null) {
            return true;
        }
        Dados.Reino meu = this.a.reinoDe(u);
        if (meu == dono || this.aliados(dono, meu)) {
            return true;
        }
        for (UUID m : dono.membros) {
            if (!this.casados(u, m)) continue;
            return true;
        }
        return false;
    }

    public boolean mesmoLado(UUID x, UUID y) {
        if (this.casados(x, y)) {
            return true;
        }
        Dados.Reino rx = this.a.reinoDe(x);
        Dados.Reino ry = this.a.reinoDe(y);
        return rx != null && this.aliados(rx, ry);
    }

    public Dados.Reino reinoEm(String mundo, int x, int z) {
        Dados.Reino melhor = null;
        double md = Double.MAX_VALUE;
        for (Dados.Reino r : this.a.reinos.values()) {
            double d;
            if (r.mundo == null || !r.mundo.equals(mundo) || !((d = Math.hypot(r.x - x, r.z - z)) <= (double)r.raio()) || !(d < md)) continue;
            md = d;
            melhor = r;
        }
        return melhor;
    }

    public R pedir(UUID de, UUID para) {
        if (de.equals(para)) {
            return R.erro("Voc\u00ea n\u00e3o pode se casar consigo mesmo.");
        }
        if (this.a.casamentoDe(de) != null) {
            return R.erro("Voc\u00ea j\u00e1 \u00e9 casado.");
        }
        if (this.a.casamentoDe(para) != null) {
            return R.erro("Essa pessoa j\u00e1 \u00e9 casada.");
        }
        Dados.Jogador jd = this.a.jogadores.get(de);
        if (jd != null && !Regras.podeCasarDeNovo(jd.divorciadoEm, this.a.agora())) {
            return R.erro("Voc\u00ea se divorciou h\u00e1 pouco. Espere " + Regras.duracao(259200000L - (this.a.agora() - jd.divorciadoEm)) + ".");
        }
        this.pedidos.put(para, Map.entry(de, this.a.agora()));
        return R.ok("Pedido feito! A outra pessoa tem 2 minutos para responder com /casar aceitar.");
    }

    public R aceitar(UUID quem) {
        Map.Entry<UUID, Long> p = this.pedidos.remove(quem);
        if (p == null || this.a.agora() - p.getValue() > 120000L) {
            return R.erro("Nenhum pedido de casamento v\u00e1lido para voc\u00ea.");
        }
        Dados.Jogador jq = this.a.jogadores.get(quem);
        if (jq != null && !Regras.podeCasarDeNovo(jq.divorciadoEm, this.a.agora())) {
            return R.erro("Voc\u00ea se divorciou h\u00e1 pouco tempo.");
        }
        if (this.a.casamentoDe(quem) != null || this.a.casamentoDe(p.getKey()) != null) {
            return R.erro("Algu\u00e9m j\u00e1 se casou nesse meio-tempo.");
        }
        this.a.casamentos.add(new Dados.Casamento(p.getKey(), quem, null, this.a.agora()));
        Dados.Reino r1 = this.a.reinoDe(p.getKey());
        Dados.Reino r2 = this.a.reinoDe(quem);
        String alianca = r1 != null && r2 != null && r1 != r2 ? " Os reinos " + r1.nome + " e " + r2.nome + " agora s\u00e3o aliados." : "";
        return R.ok("Casamento realizado!" + alianca);
    }

    public R recusar(UUID quem) {
        return this.pedidos.remove(quem) != null ? R.ok("Pedido recusado.") : R.erro("Nenhum pedido pendente.");
    }

    public R casarComNobre(UUID u) {
        if (this.a.casamentoDe(u) != null) {
            return R.erro("Voc\u00ea j\u00e1 \u00e9 casado.");
        }
        Dados.Reino r = this.a.reinoDe(u);
        if (r == null || r.nivel < 3) {
            return R.erro("Casamentos arranjados exigem um reino de n\u00edvel Cidade ou mais.");
        }
        Dados.Jogador j = this.a.jogadores.get(u);
        if (j != null && !Regras.podeCasarDeNovo(j.divorciadoEm, this.a.agora())) {
            return R.erro("Voc\u00ea se divorciou h\u00e1 pouco tempo.");
        }
        Raca raca = Raca.values()[this.rnd.nextInt(Raca.values().length)];
        String[] nomes = new String[]{"Aldren", "Bryna", "Corvin", "D\u00e1lia", "Eluan", "Fenna", "Garrick", "Helna", "Isolde", "Jorvik"};
        String nobre = nomes[this.rnd.nextInt(nomes.length)] + ", nobre " + raca.masculino.toLowerCase(Locale.ROOT);
        this.a.casamentos.add(new Dados.Casamento(u, null, nobre, this.a.agora()));
        return R.ok("Casamento arranjado com " + nobre + ". A paz com o reino dele est\u00e1 selada.");
    }

    public R divorciar(UUID u) {
        long t;
        Dados.Casamento c = this.a.casamentoDe(u);
        if (c == null) {
            return R.erro("Voc\u00ea n\u00e3o \u00e9 casado.");
        }
        this.a.casamentos.remove(c);
        this.a.jogador((UUID)c.a, (String)"?").divorciadoEm = t = this.a.agora();
        if (c.b != null) {
            this.a.jogador((UUID)c.b, (String)"?").divorciadoEm = t;
        }
        return R.ok("Div\u00f3rcio feito. A alian\u00e7a acabou, e h\u00e1 3 dias de espera para casar de novo.");
    }

    public R herdeiro(UUID u) {
        String[] stringArray;
        char sexo;
        Dados.Casamento c = this.a.casamentoDe(u);
        if (c == null) {
            return R.erro("Herdeiros v\u00eam de um casamento.");
        }
        long t = this.a.agora();
        if (!Regras.podeTerHerdeiro(c.desde, c.ultimoHerdeiro, t)) {
            long falta = Math.max(172800000L - (t - c.desde), c.ultimoHerdeiro <= 0L ? 0L : 604800000L - (t - c.ultimoHerdeiro));
            return R.erro("Ainda n\u00e3o. Falta " + Regras.duracao(falta) + ".");
        }
        Dados.Jogador pa = this.a.jogadores.get(c.a);
        Dados.Jogador pb = c.b == null ? null : this.a.jogadores.get(c.b);
        Raca ra = pa != null && pa.raca != null ? pa.raca : Raca.HUMANO;
        Raca rb = pb != null && pb.raca != null ? pb.raca : ra;
        boolean primeiro = this.rnd.nextBoolean();
        Raca raca = primeiro ? ra : rb;
        Raca outra = primeiro ? rb : ra;
        String traco = raca == outra ? "puro sangue" : "tra\u00e7o " + outra.masculino.toLowerCase(Locale.ROOT);
        char c2 = sexo = this.rnd.nextBoolean() ? (char)'M' : 'F';
        if (sexo == 'M') {
            String[] stringArray2 = new String[6];
            stringArray2[0] = "Tomas";
            stringArray2[1] = "Bren";
            stringArray2[2] = "Kael";
            stringArray2[3] = "Otto";
            stringArray2[4] = "Ravi";
            stringArray = stringArray2;
            stringArray2[5] = "L\u00facio";
        } else {
            String[] stringArray3 = new String[6];
            stringArray3[0] = "Lia";
            stringArray3[1] = "Maren";
            stringArray3[2] = "Tessa";
            stringArray3[3] = "Yara";
            stringArray3[4] = "Nadia";
            stringArray = stringArray3;
            stringArray3[5] = "\u00cdris";
        }
        String[] nm = stringArray;
        Dados.Herdeiro h = new Dados.Herdeiro(nm[this.rnd.nextInt(nm.length)], raca, traco, t, sexo);
        c.herdeiros.add(h);
        c.ultimoHerdeiro = t;
        return R.ok("Nasceu " + h.nome() + ", " + raca.nome(sexo).toLowerCase(Locale.ROOT) + " (" + traco + "). Vira adulto em 14 dias.");
    }

    public String regente(Dados.Reino r) {
        if (r.dono == null) {
            return null;
        }
        Dados.Jogador d = this.a.jogadores.get(r.dono);
        if (d == null || this.a.agora() - d.ultimoLogin < 864000000L) {
            return null;
        }
        Dados.Casamento c = this.a.casamentoDe(r.dono);
        if (c == null) {
            return null;
        }
        for (Dados.Herdeiro h : c.herdeiros) {
            if (Regras.faseVida(h.nascido(), this.a.agora()) != Regras.FaseVida.ADULTO) continue;
            return h.nome();
        }
        return null;
    }

    public record R(boolean ok, String msg) {
        static R ok(String m) {
            return new R(true, m);
        }

        static R erro(String m) {
            return new R(false, m);
        }
    }
}

