/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.dados;

import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Armazem {
    public final Map<UUID, Dados.Jogador> jogadores = new HashMap<UUID, Dados.Jogador>();
    public final Map<String, Dados.Reino> reinos = new LinkedHashMap<String, Dados.Reino>();
    public final List<Dados.Casamento> casamentos = new ArrayList<Dados.Casamento>();
    public final Map<String, Dados.Tratado> tratados = new HashMap<String, Dados.Tratado>();
    public final List<Dados.Espiao> espioes = new ArrayList<Dados.Espiao>();
    private final File pasta;
    private final Logger log;
    public long deslocamento;
    public double coroasIniciais = 300.0;

    public List<Dados.Espiao> espioesEm(String reino) {
        return this.espioes.stream().filter(e -> e.alvo.equals(reino)).toList();
    }

    public Dados.Tratado tratado(String a, String b) {
        return this.tratados.computeIfAbsent(Dados.chave(a, b), k -> new Dados.Tratado());
    }

    public Mundo.Relacao relacao(String a, String b) {
        Dados.Tratado t = this.tratados.get(Dados.chave(a, b));
        return t == null ? Mundo.Relacao.NEUTRO : t.relacao;
    }

    public Armazem(File pasta, Logger log) {
        this.pasta = pasta;
        this.log = log;
    }

    public long agora() {
        return System.currentTimeMillis() + this.deslocamento;
    }

    public Dados.Jogador jogador(UUID id, String nome) {
        return this.jogadores.computeIfAbsent(id, k -> {
            Dados.Jogador j = new Dados.Jogador((UUID)k, nome);
            if (this.coroasIniciais > 0.0) {
                j.coroas = this.coroasIniciais;
                j.coroasIniciaisRecebidas = true;
            }
            return j;
        });
    }

    public int concederCoroasIniciaisPendentes() {
        if (this.coroasIniciais <= 0.0) return 0;
        int n = 0;
        for (Dados.Jogador j : this.jogadores.values()) {
            if (!j.coroasIniciaisRecebidas) {
                j.coroas += this.coroasIniciais;
                j.coroasIniciaisRecebidas = true;
                n++;
            }
        }
        if (n > 0) this.salvar();
        return n;
    }

    public Dados.Reino reinoDe(UUID id) {
        Dados.Jogador j = this.jogadores.get(id);
        return j == null || j.reino == null ? null : this.reinos.get(j.reino);
    }

    public Dados.Casamento casamentoDe(UUID id) {
        for (Dados.Casamento c : this.casamentos) {
            if (!c.envolve(id)) continue;
            return c;
        }
        return null;
    }

    public int maiorNivel() {
        return this.reinos.values().stream().filter(r -> !r.npc).mapToInt(r -> r.nivel).max().orElse(1);
    }

    public void carregar() {
        ConfigurationSection configurationSection;
        ConfigurationSection rs;
        this.pasta.mkdirs();
        this.jogadores.clear();
        this.reinos.clear();
        this.casamentos.clear();
        this.tratados.clear();
        this.espioes.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(this.pasta, "dados.yml"));
        this.deslocamento = y.getLong("relogio.deslocamento", 0L);
        ConfigurationSection js = y.getConfigurationSection("jogadores");
        if (js != null) {
            for (String string : js.getKeys(false)) {
                ConfigurationSection s = js.getConfigurationSection(string);
                Dados.Jogador jogador = new Dados.Jogador(UUID.fromString(string), s.getString("nome", "?"));
                jogador.raca = Armazem.enumOu(Raca.class, s.getString("raca"));
                jogador.sexo = s.getString("sexo", "M").charAt(0);
                jogador.variacao = s.getInt("variacao", 1);
                jogador.classe = Armazem.enumOu(Classe.class, s.getString("classe"));
                jogador.classeTrocadaEm = s.getLong("classeTrocadaEm");
                jogador.sangue = br.reinos.regras.SangueRegras.limitar(s.getDouble("sangue",100));
                jogador.reino = s.getString("reino");
                jogador.ultimoLogin = s.getLong("ultimoLogin");
                jogador.divorciadoEm = s.getLong("divorciadoEm");
                jogador.traidor = s.getBoolean("traidor");
                jogador.coroas = s.getDouble("coroas");
                jogador.coroasIniciaisRecebidas = s.getBoolean("coroasIniciaisRecebidas");
                ProgressoYaml.carregar(s.getConfigurationSection("aventura"),jogador.aventura);
                jogador.armaRecebida=s.getBoolean("armaRecebida");
                this.jogadores.put(jogador.id, jogador);
            }
        }
        if ((rs = y.getConfigurationSection("reinos")) != null) {
            for (String k : rs.getKeys(false)) {
                ConfigurationSection st;
                ConfigurationSection p;
                ConfigurationSection configurationSection2 = rs.getConfigurationSection(k);
                Dados.Reino r = new Dados.Reino(k, configurationSection2.getString("nome", k));
                String d = configurationSection2.getString("dono");
                r.dono = d == null ? null : UUID.fromString(d);
                configurationSection2.getStringList("membros").forEach(m -> r.membros.add(UUID.fromString(m)));
                r.nivel = configurationSection2.getInt("nivel", 1);
                r.raioExtra = Math.max(0, configurationSection2.getInt("raioExtra", 0));
                r.obraAutomatica=configurationSection2.getBoolean("obraAutomatica");
                r.pedidoObra=configurationSection2.getInt("pedidoObra");
                r.ampliacaoAlvo=configurationSection2.getInt("ampliacaoAlvo");
                r.patrulhasEtapa=configurationSection2.getInt("patrulhasEtapa");
                r.ampliacaoProgresso=configurationSection2.getInt("ampliacaoProgresso");
                var bases=configurationSection2.getConfigurationSection("objetivosBase");
                if(bases!=null)for(String chave:bases.getKeys(false))r.objetivosBase.put(chave,bases.getInt(chave));
                r.cultivoMarinho=configurationSection2.getString("cultivoMarinho");
                r.obraPagaAte=configurationSection2.getInt("obraPagaAte");
                r.versaoProjeto = configurationSection2.getInt("versaoProjeto", 1);
                r.ambienteBase = br.reinos.servico.AmbienteBase.carregar(configurationSection2.getString("ambienteBase"));
                r.sementeBase = configurationSection2.contains("sementeBase") ? configurationSection2.getLong("sementeBase") : null;
                r.variacaoBase = br.reinos.servico.VariacaoBase.carregar(configurationSection2.getString("variacaoBase"));
                r.fundadoEm = configurationSection2.getLong("fundadoEm");
                r.nivelDesde = configurationSection2.getLong("nivelDesde");
                r.ultimaProducao = configurationSection2.getLong("ultimaProducao");
                r.mundo = configurationSection2.getString("mundo");
                r.x = configurationSection2.getInt("x");
                r.y = configurationSection2.getInt("y");
                r.z = configurationSection2.getInt("z");
                ConfigurationSection e = configurationSection2.getConfigurationSection("estoque");
                if (e != null) {
                    for (String string : e.getKeys(false)) {
                        r.estoque.put(string, e.getInt(string));
                    }
                }
                if ((p = configurationSection2.getConfigurationSection("producao")) != null) {
                    for (Object c3 : p.getKeys(false)) {
                        r.producao.put((String)c3, p.getDouble((String)c3));
                    }
                }
                r.npc = configurationSection2.getBoolean("npc");
                r.racaNpc = Armazem.enumOu(Raca.class, configurationSection2.getString("racaNpc"));
                r.tesouro = configurationSection2.getDouble("tesouro");
                r.ultimoImposto = configurationSection2.getLong("ultimoImposto");
                r.personalidade = Armazem.enumOu(Mundo.Personalidade.class, configurationSection2.getString("personalidade"));
                r.nomeRei = configurationSection2.getString("nomeRei");
                r.sexoRei = configurationSection2.getString("sexoRei", "M").charAt(0);
                r.ultimaDeriva = configurationSection2.getLong("ultimaDeriva");
                r.ultimaSaturacao = configurationSection2.getLong("ultimaSaturacao");
                ConfigurationSection configurationSection3 = configurationSection2.getConfigurationSection("reputacao");
                if (configurationSection3 != null) {
                    java.util.Iterator<String> c3;
                    c3 = configurationSection3.getKeys(false).iterator();
                    while (c3.hasNext()) {
                        String string = (String)c3.next();
                        r.reputacao.put(string, configurationSection3.getInt(string));
                    }
                }
                if ((st = configurationSection2.getConfigurationSection("saturacao")) != null) {
                    for (String c5 : st.getKeys(false)) {
                        r.saturacao.put(c5, st.getDouble(c5));
                    }
                }
                r.missaoCat = configurationSection2.getString("missao.cat");
                r.missaoQtd = configurationSection2.getInt("missao.qtd");
                r.missaoRecompensa = configurationSection2.getInt("missao.recompensa");
                r.lealdade = configurationSection2.getInt("lealdade", 70);
                r.taxa = configurationSection2.getDouble("taxa", 1.0);
                r.cotaVila = br.reinos.regras.EconomiaVila.limitarCota(configurationSection2.getInt("cotaVila", br.reinos.regras.EconomiaVila.COTA_PADRAO));
                ConfigurationSection resCid = configurationSection2.getConfigurationSection("reservaCidadaos");
                if (resCid != null) {
                    for (String rk : resCid.getKeys(false)) {
                        r.reservaCidadaos.put(rk, resCid.getInt(rk));
                    }
                }
                r.mercadorPos = configurationSection2.getString("mercadorPos");
                r.bauEstoque = configurationSection2.getString("bauEstoque");
                r.bairroCidadaos = configurationSection2.getString("bairroCidadaos");
                r.rocaComunitaria = configurationSection2.getString("rocaComunitaria");
                r.casasPrivadas.addAll(configurationSection2.getStringList("casasPrivadas"));
                r.ultimaLealdade = configurationSection2.getLong("ultimaLealdade");
                r.ultimoConsumo = configurationSection2.getLong("ultimoConsumo");
                r.festaAte = configurationSection2.getLong("festaAte");
                r.raidPerdidaEm = configurationSection2.getLong("raidPerdidaEm");
                r.raidVencidaEm = configurationSection2.getLong("raidVencidaEm");
                r.protecaoEspioesAte = configurationSection2.getLong("protecaoEspioesAte");
                r.ultimaIntriga = configurationSection2.getLong("ultimaIntriga");
                for (Map<?, ?> m2 : configurationSection2.getMapList("rumores")) {
                    r.rumores.add(new Dados.Rumor(((Number)m2.get("t")).longValue(), (String)m2.get("x")));
                }
                r.aldeiaReal = configurationSection2.getBoolean("aldeiaReal");
                r.casasConstruidas = configurationSection2.getInt("casasConstruidas", -1);
                r.pedreira = configurationSection2.getString("pedreira");
                r.pedreiraFundo = configurationSection2.getInt("pedreiraFundo");
                this.reinos.put(k, r);
            }
        }
        if ((configurationSection = y.getConfigurationSection("tratados")) != null) {
            for (String string : configurationSection.getKeys(false)) {
                Dados.Tratado t = new Dados.Tratado();
                t.relacao = Armazem.enumOu(Mundo.Relacao.class, configurationSection.getString(string + ".relacao"));
                if (t.relacao == null) {
                    t.relacao = Mundo.Relacao.NEUTRO;
                }
                t.desde = configurationSection.getLong(string + ".desde");
                t.tregaAte = configurationSection.getLong(string + ".tregaAte");
                this.tratados.put(string.replace("__", "|"), t);
            }
        }
        for (Map map : y.getMapList("casamentos")) {
            Object hs;
            UUID a = UUID.fromString((String)map.get("a"));
            Object b = map.get("b");
            Dados.Casamento c = new Dados.Casamento(a, b == null ? null : UUID.fromString((String)b), (String)map.get("nobre"), ((Number)map.get("desde")).longValue());
            Object uh = map.get("ultimoHerdeiro");
            c.ultimoHerdeiro = uh == null ? 0L : ((Number)uh).longValue();
            c.intrigasA = Boolean.TRUE.equals(map.get("intrigasA"));
            c.intrigasB = Boolean.TRUE.equals(map.get("intrigasB"));
            Object v = map.get("casoDe");
            if (v != null) {
                c.casoDe = UUID.fromString((String)v);
                c.casoReino = (String)map.get("casoReino");
                c.casoNobre = (String)map.get("casoNobre");
                c.casoDesde = ((Number)map.get("casoDesde")).longValue();
                c.casoUltimo = ((Number)map.get("casoUltimo")).longValue();
            }
            if ((hs = map.get("herdeiros")) instanceof List) {
                List list = (List)hs;
                for (Object o : list) {
                    Map h = (Map)o;
                    c.herdeiros.add(new Dados.Herdeiro((String)h.get("nome"), Raca.valueOf((String)h.get("raca")), (String)h.get("traco"), ((Number)h.get("nascido")).longValue(), ((String)h.get("sexo")).charAt(0), Boolean.TRUE.equals(h.get("bastardo")), (String)h.get("reino")));
                }
            }
            this.casamentos.add(c);
        }
        for (Map map : y.getMapList("espioes")) {
            Dados.Espiao e = new Dados.Espiao((String)map.get("id"), (String)map.get("origem"), (String)map.get("alvo"), ((Number)map.get("chegou")).longValue());
            e.ultimaAcao = ((Number)map.get("ultimaAcao")).longValue();
            e.acoes = ((Number)map.get("acoes")).intValue();
            e.duplo = Boolean.TRUE.equals(map.get("duplo"));
            if (map.get("mandante") != null) {
                e.mandante = UUID.fromString((String)map.get("mandante"));
            }
            this.espioes.add(e);
        }
        this.log.info("REINOS: " + this.jogadores.size() + " jogadores, " + this.reinos.size() + " reinos, " + this.casamentos.size() + " casamentos carregados.");
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("relogio.deslocamento", this.deslocamento);
        for (Dados.Jogador jogador : this.jogadores.values()) {
            String string = "jogadores." + String.valueOf(jogador.id) + ".";
            y.set(string + "nome", jogador.nome);
            y.set(string + "raca", jogador.raca == null ? null : jogador.raca.name());
            y.set(string + "sexo", String.valueOf(jogador.sexo));
            y.set(string + "variacao", jogador.variacao);
            y.set(string + "classe", jogador.classe == null ? null : jogador.classe.name());
            y.set(string + "classeTrocadaEm", jogador.classeTrocadaEm);
            y.set(string + "sangue", jogador.sangue);
            y.set(string + "reino", jogador.reino);
            y.set(string + "ultimoLogin", jogador.ultimoLogin);
            y.set(string + "divorciadoEm", jogador.divorciadoEm);
            y.set(string + "traidor", jogador.traidor);
            y.set(string + "coroas", jogador.coroas);
            y.set(string + "coroasIniciaisRecebidas", jogador.coroasIniciaisRecebidas);
            ProgressoYaml.salvar(y.createSection(string + "aventura"),jogador.aventura);
            y.set(string+"armaRecebida",jogador.armaRecebida);
        }
        for (Dados.Reino reino : this.reinos.values()) {
            String string = "reinos." + reino.id + ".";
            y.set(string + "nome", reino.nome);
            y.set(string + "dono", reino.dono == null ? null : reino.dono.toString());
            y.set(string + "membros", reino.membros.stream().map(UUID::toString).toList());
            y.set(string + "nivel", reino.nivel);
            if (reino.raioExtra > 0) y.set(string + "raioExtra", reino.raioExtra);
            y.set(string+"obraAutomatica",reino.obraAutomatica);
            y.set(string+"pedidoObra",reino.pedidoObra);
            y.set(string+"ampliacaoAlvo",reino.ampliacaoAlvo);
            y.set(string+"patrulhasEtapa",reino.patrulhasEtapa);
            y.set(string+"ampliacaoProgresso",reino.ampliacaoProgresso);
            y.createSection(string+"objetivosBase",reino.objetivosBase);
            y.set(string+"cultivoMarinho",reino.cultivoMarinho);
            y.set(string+"obraPagaAte",reino.obraPagaAte);
            y.set(string + "variacaoBase", reino.variacaoBase.name());
            y.set(string + "sementeBase", reino.sementeBase);
            y.set(string + "ambienteBase", reino.ambienteBase.name());
            y.set(string + "versaoProjeto", reino.versaoProjeto);
            y.set(string + "fundadoEm", reino.fundadoEm);
            y.set(string + "nivelDesde", reino.nivelDesde);
            y.set(string + "ultimaProducao", reino.ultimaProducao);
            y.set(string + "mundo", reino.mundo);
            y.set(string + "x", reino.x);
            y.set(string + "y", reino.y);
            y.set(string + "z", reino.z);
            reino.estoque.forEach((k, v) -> y.set(string + "estoque." + k, v));
            reino.producao.forEach((k, v) -> y.set(string + "producao." + k, v));
            y.set(string + "npc", reino.npc);
            y.set(string + "racaNpc", reino.racaNpc == null ? null : reino.racaNpc.name());
            y.set(string + "tesouro", reino.tesouro);
            y.set(string + "ultimoImposto", reino.ultimoImposto);
            y.set(string + "personalidade", reino.personalidade == null ? null : reino.personalidade.name());
            y.set(string + "nomeRei", reino.nomeRei);
            y.set(string + "sexoRei", String.valueOf(reino.sexoRei));
            y.set(string + "ultimaDeriva", reino.ultimaDeriva);
            y.set(string + "ultimaSaturacao", reino.ultimaSaturacao);
            reino.reputacao.forEach((k, v) -> y.set(string + "reputacao." + k, v));
            reino.saturacao.forEach((k, v) -> y.set(string + "saturacao." + k, v));
            y.set(string + "lealdade", reino.lealdade);
            y.set(string + "taxa", reino.taxa);
            y.set(string + "cotaVila", reino.cotaVila);
            reino.reservaCidadaos.forEach((k, v) -> y.set(string + "reservaCidadaos." + k, v));
            if (reino.mercadorPos != null) y.set(string + "mercadorPos", reino.mercadorPos);
            if (reino.bauEstoque != null) y.set(string + "bauEstoque", reino.bauEstoque);
            if (reino.bairroCidadaos != null) y.set(string + "bairroCidadaos", reino.bairroCidadaos);
            if (reino.rocaComunitaria != null) y.set(string + "rocaComunitaria", reino.rocaComunitaria);
            if (!reino.casasPrivadas.isEmpty()) y.set(string + "casasPrivadas", new ArrayList<>(reino.casasPrivadas));
            y.set(string + "ultimaLealdade", reino.ultimaLealdade);
            y.set(string + "ultimoConsumo", reino.ultimoConsumo);
            y.set(string + "festaAte", reino.festaAte);
            y.set(string + "raidPerdidaEm", reino.raidPerdidaEm);
            y.set(string + "raidVencidaEm", reino.raidVencidaEm);
            y.set(string + "protecaoEspioesAte", reino.protecaoEspioesAte);
            y.set(string + "ultimaIntriga", reino.ultimaIntriga);
            y.set(string + "rumores", reino.rumores.stream().map(x -> Map.of("t", x.quando(), "x", x.texto())).toList());
            y.set(string + "aldeiaReal", reino.aldeiaReal);
            y.set(string + "casasConstruidas", reino.casasConstruidas);
            y.set(string + "pedreira", reino.pedreira);
            y.set(string + "pedreiraFundo", reino.pedreiraFundo);
            y.set(string + "missao.cat", reino.missaoCat);
            y.set(string + "missao.qtd", reino.missaoQtd);
            y.set(string + "missao.recompensa", reino.missaoRecompensa);
        }
        this.tratados.forEach((k, t) -> {
            String kk = "tratados." + k.replace("|", "__");
            y.set(kk + ".relacao", t.relacao.name());
            y.set(kk + ".desde", t.desde);
            y.set(kk + ".tregaAte", t.tregaAte);
        });
        ArrayList cs = new ArrayList();
        for (Dados.Casamento casamento : this.casamentos) {
            LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("a", casamento.a.toString());
            if (casamento.b != null) {
                m.put("b", casamento.b.toString());
            }
            if (casamento.nobreNpc != null) {
                m.put("nobre", casamento.nobreNpc);
            }
            m.put("desde", casamento.desde);
            m.put("ultimoHerdeiro", casamento.ultimoHerdeiro);
            m.put("intrigasA", casamento.intrigasA);
            m.put("intrigasB", casamento.intrigasB);
            if (casamento.casoDe != null) {
                m.put("casoDe", casamento.casoDe.toString());
                m.put("casoReino", casamento.casoReino);
                m.put("casoNobre", casamento.casoNobre);
                m.put("casoDesde", casamento.casoDesde);
                m.put("casoUltimo", casamento.casoUltimo);
            }
            ArrayList<LinkedHashMap<String, Object>> hs = new ArrayList<LinkedHashMap<String, Object>>();
            for (Dados.Herdeiro h : casamento.herdeiros) {
                LinkedHashMap<String, Object> hm = new LinkedHashMap<String, Object>(Map.of("nome", h.nome(), "raca", h.raca().name(), "traco", h.traco(), "nascido", h.nascido(), "sexo", String.valueOf(h.sexo()), "bastardo", h.bastardo()));
                if (h.reino() != null) {
                    hm.put("reino", h.reino());
                }
                hs.add(hm);
            }
            m.put("herdeiros", hs);
            cs.add(m);
        }
        y.set("casamentos", cs);
        ArrayList arrayList = new ArrayList();
        for (Dados.Espiao e : this.espioes) {
            LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", e.id);
            m.put("origem", e.origem);
            m.put("alvo", e.alvo);
            m.put("chegou", e.chegou);
            m.put("ultimaAcao", e.ultimaAcao);
            m.put("acoes", e.acoes);
            m.put("duplo", e.duplo);
            if (e.mandante != null) {
                m.put("mandante", e.mandante.toString());
            }
            arrayList.add(m);
        }
        y.set("espioes", arrayList);
        try {
            ArquivoAtomico.salvar(y,new File(this.pasta, "dados.yml"));
        }
        catch (IOException iOException) {
            this.log.severe("REINOS: falha ao salvar dados: " + iOException.getMessage());
        }
    }

    private static <E extends Enum<E>> E enumOu(Class<E> c, String s) {
        if (s == null) {
            return null;
        }
        try {
            return Enum.valueOf(c, s);
        }
        catch (IllegalArgumentException e) {
            return null;
        }
    }
}

