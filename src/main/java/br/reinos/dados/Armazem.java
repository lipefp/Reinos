package br.reinos.dados;

import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.EconomiaVila;
import br.reinos.regras.ExperienciaOficio.Oficio;
import br.reinos.regras.Moradias;
import br.reinos.regras.Mundo;
import br.reinos.regras.SangueRegras;
import br.reinos.servico.AmbienteBase;
import br.reinos.servico.VariacaoBase;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Armazem {
   public final Map<UUID, Dados.Jogador> jogadores = new HashMap<>();
   public final Map<String, Dados.Reino> reinos = new LinkedHashMap<>();
   public final List<Dados.Casamento> casamentos = new ArrayList<>();
   public final Map<String, Dados.Tratado> tratados = new HashMap<>();
   public final List<Dados.Espiao> espioes = new ArrayList<>();
   private final File pasta;
   private final Logger log;
   private final Map<UUID, PremioContrato> recibosContratos = new LinkedHashMap<>();
   private final Map<String, Integer> experienciaOficios = new LinkedHashMap<>();
   private final Map<String, Long> recibosCargas = new LinkedHashMap<>();
   private final Map<String, Integer> restosCargas = new LinkedHashMap<>();
   private TransferenciaEstoque depositoPendente;
   private String ultimoPagamentoHut;
   private String ultimoMovimentoManual;
   private boolean pendenciaConfirmada;
   private boolean dadosCarregados = true;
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
         Dados.Jogador j = new Dados.Jogador(k, nome);
         if (this.coroasIniciais > 0.0) {
            j.coroas = this.coroasIniciais;
            j.coroasIniciaisRecebidas = true;
         }

         return j;
      });
   }

   public int concederCoroasIniciaisPendentes() {
      if (this.coroasIniciais <= 0.0) {
         return 0;
      } else {
         int n = 0;

         for (Dados.Jogador j : this.jogadores.values()) {
            if (!j.coroasIniciaisRecebidas) {
               j.coroas = j.coroas + this.coroasIniciais;
               j.coroasIniciaisRecebidas = true;
               n++;
            }
         }

         if (n > 0) {
            this.salvar();
         }

         return n;
      }
   }

   public Dados.Reino reinoDe(UUID id) {
      Dados.Jogador j = this.jogadores.get(id);
      return j != null && j.reino != null ? this.reinos.get(j.reino) : null;
   }

   public Dados.Casamento casamentoDe(UUID id) {
      for (Dados.Casamento c : this.casamentos) {
         if (c.envolve(id)) {
            return c;
         }
      }

      return null;
   }

   public int maiorNivel() {
      return this.reinos.values().stream().filter(r -> !r.npc).mapToInt(r -> r.nivel).max().orElse(1);
   }

   public synchronized void carregar() {
      this.dadosCarregados = false;
      this.pasta.mkdirs();
      File arquivo = new File(this.pasta, "dados.yml");
      YamlConfiguration y = new YamlConfiguration();
      if (arquivo.exists()) {
         try {
            y.load(arquivo);
         } catch (IOException erro) {
            throw new UncheckedIOException("Falha ao carregar dados.yml", erro);
         } catch (InvalidConfigurationException erro) {
            throw new IllegalStateException("dados.yml inválido", erro);
         }
      }
      this.experienciaOficios.clear();
      ConfigurationSection oficios = y.getConfigurationSection("experienciaOficios");
      if (oficios != null) oficios.getKeys(false).forEach(chave ->
         this.experienciaOficios.put(chave, Math.max(0, oficios.getInt(chave))));
      this.recibosCargas.clear();
      ConfigurationSection cargas = y.getConfigurationSection("recibosCargas");
      if (cargas != null) {
         cargas.getKeys(false).forEach(k -> this.recibosCargas.put(k, cargas.getLong(k)));
      } else if (y.contains("recibosCargas")) {
         throw new IllegalStateException("Recibos de cargas inválidos em dados.yml");
      }
      this.restosCargas.clear();
      ConfigurationSection restos = y.getConfigurationSection("restosCargas");
      if (restos != null) {
         restos.getKeys(false).forEach(k -> this.restosCargas.put(k, restos.getInt(k)));
      }
      this.ultimoPagamentoHut = y.getString("ultimoPagamentoHut");
      this.ultimoMovimentoManual = y.getString("ultimoMovimentoManual");
      ConfigurationSection pendente = y.getConfigurationSection("depositoPendente");
      this.depositoPendente = pendente == null ? null : TransferenciaEstoque.ler(pendente);
      if (pendente == null && y.contains("depositoPendente")) {
         throw new IllegalStateException("Transferência pendente inválida em dados.yml");
      }
      this.pendenciaConfirmada = this.depositoPendente != null;
      this.recibosContratos.clear();
      ConfigurationSection recibos = y.getConfigurationSection("recibosContratos");
      if (recibos != null) {
         for (String id : recibos.getKeys(false)) {
            UUID uuid = UUID.fromString(id);
            this.recibosContratos.put(uuid, PremioContrato.ler(uuid, recibos.getConfigurationSection(id)));
         }
      } else if (y.contains("recibosContratos")) {
         throw new IllegalStateException("Recibos de contratos inválidos em dados.yml");
      }
      this.jogadores.clear();
      this.reinos.clear();
      this.casamentos.clear();
      this.tratados.clear();
      this.espioes.clear();
      this.deslocamento = y.getLong("relogio.deslocamento", 0L);
      ConfigurationSection js = y.getConfigurationSection("jogadores");
      if (js != null) {
         for (String string : js.getKeys(false)) {
            ConfigurationSection s = js.getConfigurationSection(string);
            Dados.Jogador jogador = new Dados.Jogador(UUID.fromString(string), s.getString("nome", "?"));
            jogador.raca = enumOu(Raca.class, s.getString("raca"));
            jogador.sexo = s.getString("sexo", "M").charAt(0);
            jogador.variacao = s.getInt("variacao", 1);
            jogador.classe = enumOu(Classe.class, s.getString("classe"));
            jogador.classeTrocadaEm = s.getLong("classeTrocadaEm");
            jogador.sangue = SangueRegras.limitar(s.getDouble("sangue", 100.0));
            jogador.reino = s.getString("reino");
            jogador.ultimoLogin = s.getLong("ultimoLogin");
            jogador.divorciadoEm = s.getLong("divorciadoEm");
            jogador.traidor = s.getBoolean("traidor");
            jogador.coroas = s.getDouble("coroas");
            jogador.coroasIniciaisRecebidas = s.getBoolean("coroasIniciaisRecebidas");
            ProgressoYaml.carregar(s.getConfigurationSection("aventura"), jogador.aventura);
            jogador.armaRecebida = s.getBoolean("armaRecebida");
            this.jogadores.put(jogador.id, jogador);
         }
      }

      ConfigurationSection rs;
      if ((rs = y.getConfigurationSection("reinos")) != null) {
         for (String k : rs.getKeys(false)) {
            ConfigurationSection configurationSection2 = rs.getConfigurationSection(k);
            Dados.Reino r = new Dados.Reino(k, configurationSection2.getString("nome", k));
            String d = configurationSection2.getString("dono");
            r.dono = d == null ? null : UUID.fromString(d);
            configurationSection2.getStringList("membros").forEach(m -> r.membros.add(UUID.fromString(m)));
            r.nivel = configurationSection2.getInt("nivel", 1);
            r.raioExtra = Math.max(0, configurationSection2.getInt("raioExtra", 0));
            r.obraAutomatica = configurationSection2.getBoolean("obraAutomatica");
            r.pedidoObra = configurationSection2.getInt("pedidoObra");
            r.ampliacaoAlvo = configurationSection2.getInt("ampliacaoAlvo");
            r.patrulhasEtapa = configurationSection2.getInt("patrulhasEtapa");
            r.ampliacaoProgresso = configurationSection2.getInt("ampliacaoProgresso");
            ConfigurationSection bases = configurationSection2.getConfigurationSection("objetivosBase");
            if (bases != null) {
               for (String chave : bases.getKeys(false)) {
                  r.objetivosBase.put(chave, bases.getInt(chave));
               }
            }

            r.cultivoMarinho = configurationSection2.getString("cultivoMarinho");
            r.obraPagaAte = configurationSection2.getInt("obraPagaAte");
            r.versaoProjeto = configurationSection2.getInt("versaoProjeto", 1);
            r.ambienteBase = AmbienteBase.carregar(configurationSection2.getString("ambienteBase"));
            r.sementeBase = configurationSection2.contains("sementeBase") ? configurationSection2.getLong("sementeBase") : null;
            r.variacaoBase = VariacaoBase.carregar(configurationSection2.getString("variacaoBase"));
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

            ConfigurationSection p;
            if ((p = configurationSection2.getConfigurationSection("producao")) != null) {
               for (Object c3 : p.getKeys(false)) {
                  r.producao.put((String)c3, p.getDouble((String)c3));
               }
            }

            r.npc = configurationSection2.getBoolean("npc");
            r.racaNpc = enumOu(Raca.class, configurationSection2.getString("racaNpc"));
            r.tesouro = configurationSection2.getDouble("tesouro");
            r.ultimoImposto = configurationSection2.getLong("ultimoImposto");
            r.personalidade = enumOu(Mundo.Personalidade.class, configurationSection2.getString("personalidade"));
            r.nomeRei = configurationSection2.getString("nomeRei");
            r.sexoRei = configurationSection2.getString("sexoRei", "M").charAt(0);
            r.ultimaDeriva = configurationSection2.getLong("ultimaDeriva");
            r.ultimaSaturacao = configurationSection2.getLong("ultimaSaturacao");
            ConfigurationSection configurationSection3 = configurationSection2.getConfigurationSection("reputacao");
            if (configurationSection3 != null) {
               for (String string : configurationSection3.getKeys(false)) {
                  r.reputacao.put(string, configurationSection3.getInt(string));
               }
            }

            ConfigurationSection st;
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
            r.cotaVila = EconomiaVila.limitarCota(configurationSection2.getInt("cotaVila", 50));
            ConfigurationSection resCid = configurationSection2.getConfigurationSection("reservaCidadaos");
            if (resCid != null) {
               for (String rk : resCid.getKeys(false)) {
                  r.reservaCidadaos.put(rk, resCid.getInt(rk));
               }
            }

            ConfigurationSection tiposMadeira = configurationSection2.getConfigurationSection("tiposMadeira");
            if (tiposMadeira != null) {
               for (String tipo : tiposMadeira.getKeys(false)) r.tiposMadeira.put(tipo, tiposMadeira.getInt(tipo));
            }

            r.mercadorPos = configurationSection2.getString("mercadorPos");
            r.bauEstoque = configurationSection2.getString("bauEstoque");
            ConfigurationSection secBairros = configurationSection2.getConfigurationSection("bairrosCidadaos");
            if (secBairros != null) {
               for (String nomeBairro : secBairros.getKeys(false)) {
                  String zona = secBairros.getString(nomeBairro);
                  String norm = Dados.Reino.normalizarNomeBairro(nomeBairro);
                  if (!norm.isEmpty() && zona != null && !zona.isBlank()) {
                     r.bairrosCidadaos.put(norm, zona.trim());
                  }
               }
            }
            String bairroLegado = configurationSection2.getString("bairroCidadaos");
            if (bairroLegado != null && !bairroLegado.isBlank() && r.bairrosCidadaos.isEmpty()) {
               r.bairrosCidadaos.put("principal", bairroLegado.trim());
            }
            r.bairroCidadaos = null;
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
            ConfigurationSection moradores = configurationSection2.getConfigurationSection("moradores");
            if (moradores != null) {
               for (String indice : moradores.getKeys(false)) {
                  try {
                     int i = Integer.parseInt(indice);
                     UUID uuid = UUID.fromString(moradores.getString(indice + ".uuid", ""));
                     List<Integer> xyz = moradores.getIntegerList(indice + ".cama");
                     if (i >= 0) r.moradores.put(i, new Dados.VinculoMorador(uuid, xyz.size() == 3
                        ? new Moradias.Ponto(xyz.get(0), xyz.get(1), xyz.get(2)) : null));
                  } catch (IllegalArgumentException erro) {
                     this.log.warning("Vínculo de morador inválido em " + k + ": " + indice);
                  }
               }
            }
            r.pedreira = configurationSection2.getString("pedreira");
            r.pedreiraFundo = configurationSection2.getInt("pedreiraFundo");
            r.trabalhoFora.addAll(configurationSection2.getStringList("trabalhoFora"));
            this.reinos.put(k, r);
         }
      }

      ConfigurationSection configurationSection;
      if ((configurationSection = y.getConfigurationSection("tratados")) != null) {
         for (String string : configurationSection.getKeys(false)) {
            Dados.Tratado t = new Dados.Tratado();
            t.relacao = enumOu(Mundo.Relacao.class, configurationSection.getString(string + ".relacao"));
            if (t.relacao == null) {
               t.relacao = Mundo.Relacao.NEUTRO;
            }

            t.desde = configurationSection.getLong(string + ".desde");
            t.tregaAte = configurationSection.getLong(string + ".tregaAte");
            this.tratados.put(string.replace("__", "|"), t);
         }
      }

      for (Map map : y.getMapList("casamentos")) {
         UUID a = UUID.fromString((String)map.get("a"));
         Object b = map.get("b");
         Dados.Casamento c = new Dados.Casamento(
            a, b == null ? null : UUID.fromString((String)b), (String)map.get("nobre"), ((Number)map.get("desde")).longValue()
         );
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

         Object hs;
         if ((hs = map.get("herdeiros")) instanceof List) {
            for (Object o : (List)hs) {
               Map h = (Map)o;
               c.herdeiros
                  .add(
                     new Dados.Herdeiro(
                        (String)h.get("nome"),
                        Raca.valueOf((String)h.get("raca")),
                        (String)h.get("traco"),
                        ((Number)h.get("nascido")).longValue(),
                        ((String)h.get("sexo")).charAt(0),
                        Boolean.TRUE.equals(h.get("bastardo")),
                        (String)h.get("reino")
                     )
                  );
            }
         }

         this.casamentos.add(c);
      }

      for (Map map : y.getMapList("espioes")) {
         Dados.Espiao ex = new Dados.Espiao((String)map.get("id"), (String)map.get("origem"), (String)map.get("alvo"), ((Number)map.get("chegou")).longValue());
         ex.ultimaAcao = ((Number)map.get("ultimaAcao")).longValue();
         ex.acoes = ((Number)map.get("acoes")).intValue();
         ex.duplo = Boolean.TRUE.equals(map.get("duplo"));
         if (map.get("mandante") != null) {
            ex.mandante = UUID.fromString((String)map.get("mandante"));
         }

         this.espioes.add(ex);
      }

      this.dadosCarregados = true;
      this.log
         .info("REINOS: " + this.jogadores.size() + " jogadores, " + this.reinos.size() + " reinos, " + this.casamentos.size() + " casamentos carregados.");
   }

   public synchronized void salvar() {
      try {
         this.gravarDados();
      } catch (IOException erro) {
         this.log.severe("REINOS: falha ao salvar dados: " + erro.getMessage());
      }
   }

   /** Chamado na thread principal, em ordem com os demais débitos e créditos do tesouro. */
   public synchronized void creditarPremioContrato(PremioContrato premio) throws IOException {
      PremioContrato recibo = this.recibosContratos.get(premio.id());
      if (recibo != null) {
         if (!recibo.equals(premio)) {
            throw new IOException("Recibo divergente para o prêmio " + premio.id());
         }
         // Confirma também a substituição anterior que pode ter falhado ao sincronizar o diretório.
         this.gravarDados();
         return;
      }

      Dados.Reino reino = this.reinos.get(premio.reino());
      if (reino == null || reino.npc || reino.fundadoEm != premio.fundadoEm()) {
         throw new IOException("Reino original indisponível para o prêmio " + premio.id());
      }

      double antes = reino.tesouro;
      reino.tesouro += premio.coroas();
      this.recibosContratos.put(premio.id(), premio);
      try {
         this.gravarDados();
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         // O arquivo novo já está visível. Preserva o par saldo/recibo para a próxima tentativa.
         throw erro;
      } catch (IOException | RuntimeException erro) {
         reino.tesouro = antes;
         this.recibosContratos.remove(premio.id());
         throw erro;
      }
   }

   private static String chaveCarga(UUID trabalhador, String categoria) {
      return trabalhador.toString() + "_" + categoria;
   }

   public synchronized long ultimaCarga(UUID trabalhador, String categoria) {
      return this.recibosCargas.getOrDefault(chaveCarga(trabalhador, categoria), -1L);
   }

   private static String chaveOficio(UUID morador, Oficio oficio) {
      return morador + "_" + oficio.name();
   }

   public synchronized int experienciaOficio(UUID morador, Oficio oficio) {
      return oficio == null ? 0 : this.experienciaOficios.getOrDefault(chaveOficio(morador, oficio), 0);
   }

   public synchronized int receberCarga(Dados.Reino reino, UUID trabalhador, String categoria, long sequencia, int quantidade)
      throws IOException {
      if (quantidade <= 0 || sequencia < 0 || this.reinos.get(reino.id) != reino) {
         throw new IOException("Carga sem reino ou identificação válidos");
      }
      String chave = chaveCarga(trabalhador, categoria);
      long ultima = this.ultimaCarga(trabalhador, categoria);
      if (sequencia <= ultima) {
         this.gravarDados();
         return 0;
      }

      String chaveCota = reino.id + "_" + reino.fundadoEm + "_" + categoria;
      int restoAnterior = this.restosCargas.getOrDefault(chaveCota, 0);
      int cota = reino.npc ? 100 : EconomiaVila.limitarCota(reino.cotaVila);
      long rateio = (long)cota * quantidade + restoAnterior;
      int vila = (int)(rateio / 100);
      Integer estoqueAnterior = reino.estoque.get(categoria);
      Integer reservaAnterior = reino.reservaCidadaos.get(categoria);
      Oficio oficio = reino.npc ? null : Oficio.daCarga(categoria);
      String chaveXp = oficio == null ? null : chaveOficio(trabalhador, oficio);
      Integer xpAnterior = chaveXp == null ? null : this.experienciaOficios.get(chaveXp);
      if (chaveXp != null) this.experienciaOficios.compute(chaveXp,
         (ignorado, xp) -> xp == null ? 1 : xp == Integer.MAX_VALUE ? xp : xp + 1);
      this.recibosCargas.put(chave, sequencia);
      restaurar(this.restosCargas, chaveCota, rateio % 100 == 0 ? null : (int)(rateio % 100));
      if (vila > 0) {
         reino.estoque.merge(categoria, vila, Integer::sum);
      }
      if (quantidade > vila) {
         reino.reservaCidadaos.merge(categoria, quantidade - vila, Integer::sum);
      }
      try {
         this.gravarDados();
         return vila;
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         throw erro;
      } catch (IOException | RuntimeException erro) {
         restaurar(reino.estoque, categoria, estoqueAnterior);
         restaurar(reino.reservaCidadaos, categoria, reservaAnterior);
         restaurar(this.recibosCargas, chave, ultima < 0 ? null : ultima);
         if (chaveXp != null) restaurar(this.experienciaOficios, chaveXp, xpAnterior);
         restaurar(this.restosCargas, chaveCota, restoAnterior == 0 ? null : restoAnterior);
         throw erro;
      }
   }

   private static <V> void restaurar(Map<String, V> mapa, String chave, V anterior) {
      if (anterior == null) {
         mapa.remove(chave);
      } else {
         mapa.put(chave, anterior);
      }
   }

   public synchronized void debitarMadeiraHut(PagamentoHut ordem, Dados.Reino reino) throws IOException {
      if (ordem.virtual() == 0) return;
      String id = ordem.id().toString();
      if (id.equals(this.ultimoPagamentoHut)) {
         this.gravarDados(true);
         return;
      }
      int disponivel = reino.estoque.getOrDefault("madeira", 0);
      if (disponivel < ordem.virtual()) throw new IOException("Madeira virtual reservada indisponível");
      String anterior = this.ultimoPagamentoHut;
      int sobra = disponivel - ordem.virtual();
      restaurar(reino.estoque, "madeira", sobra == 0 ? null : sobra);
      this.ultimoPagamentoHut = id;
      try {
         this.gravarDados(true);
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         throw erro;
      } catch (IOException | RuntimeException erro) {
         reino.estoque.put("madeira", disponivel);
         this.ultimoPagamentoHut = anterior;
         throw erro;
      }
   }

   public synchronized void verificarMovimentoManual(MovimentoManualEstoque ordem, Dados.Reino reino) throws IOException {
      if (!this.dadosCarregados || this.reinos.get(reino.id) != reino || reino.fundadoEm != ordem.fundadoEm()
         || !reino.id.equals(ordem.reino())) {
         throw new IOException("O reino do movimento manual está indisponível");
      }
      if (ordem.id().toString().equals(this.ultimoMovimentoManual)) return;
      for (var saldo : ordem.virtual().entrySet()) {
         long depois = (long) reino.estoque.getOrDefault(saldo.getKey(), 0) + saldo.getValue();
         if (depois < 0 || depois > Integer.MAX_VALUE) throw new IOException("Saldo virtual incompatível com o movimento");
      }
   }

   public synchronized void confirmarMovimentoManual(MovimentoManualEstoque ordem, Dados.Reino reino) throws IOException {
      this.verificarMovimentoManual(ordem, reino);
      if (ordem.virtual().isEmpty()) return;
      String id = ordem.id().toString();
      if (id.equals(this.ultimoMovimentoManual)) {
         this.gravarDados(true);
         return;
      }
      String reciboAnterior = this.ultimoMovimentoManual;
      var saldosAnteriores = new LinkedHashMap<String, Integer>();
      for (var saldo : ordem.virtual().entrySet()) {
         String categoria = saldo.getKey();
         saldosAnteriores.put(categoria, reino.estoque.get(categoria));
         int depois = reino.estoque.getOrDefault(categoria, 0) + saldo.getValue();
         restaurar(reino.estoque, categoria, depois == 0 ? null : depois);
      }
      this.ultimoMovimentoManual = id;
      try {
         this.gravarDados(true);
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         throw erro;
      } catch (IOException | RuntimeException erro) {
         saldosAnteriores.forEach((categoria, saldo) -> restaurar(reino.estoque, categoria, saldo));
         this.ultimoMovimentoManual = reciboAnterior;
         throw erro;
      }
   }

   /** Verifica a persistência do saldo antes de retirar um item do inventário que envia. */
   public synchronized void prepararMovimentoManual(MovimentoManualEstoque ordem, Dados.Reino reino) throws IOException {
      this.verificarMovimentoManual(ordem, reino);
      if (!ordem.virtual().isEmpty()) this.gravarDados(true);
   }

   public synchronized TransferenciaEstoque depositoPendente() {
      return this.depositoPendente;
   }

   public synchronized void reservarDeposito(TransferenciaEstoque ordem) throws IOException {
      Dados.Reino r = this.reinos.get(ordem.reino());
      if (this.depositoPendente != null || r == null || r.fundadoEm != ordem.fundadoEm()) {
         throw new IOException("Depósito já pendente ou reino indisponível");
      }
      int antes = r.estoque.getOrDefault(ordem.categoria(), 0);
      int saldo = antes - ordem.quantidade();
      if (saldo < 0) {
         throw new IOException("Estoque insuficiente para reservar o depósito");
      }
      restaurar(r.estoque, ordem.categoria(), saldo == 0 ? null : saldo);
      this.depositoPendente = ordem;
      this.pendenciaConfirmada = false;
      try {
         this.confirmarReservaDeposito();
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         throw erro;
      } catch (IOException | RuntimeException erro) {
         r.estoque.put(ordem.categoria(), antes);
         this.depositoPendente = null;
         throw erro;
      }
   }

   public synchronized void confirmarReservaDeposito() throws IOException {
      if (this.depositoPendente != null && !this.pendenciaConfirmada) {
         this.gravarDados(true);
         this.pendenciaConfirmada = true;
      }
   }

   public synchronized void encerrarDeposito(TransferenciaEstoque ordem, boolean devolverAoVirtual) throws IOException {
      if (!ordem.equals(this.depositoPendente)) {
         throw new IOException("Depósito pendente divergente");
      }
      Dados.Reino r = this.reinos.get(ordem.reino());
      if (devolverAoVirtual && (r == null || r.fundadoEm != ordem.fundadoEm())) {
         throw new IOException("Reino original indisponível para devolver o depósito");
      }
      Integer antes = devolverAoVirtual ? r.estoque.get(ordem.categoria()) : null;
      if (devolverAoVirtual) {
         r.estoque.merge(ordem.categoria(), ordem.quantidade(), Integer::sum);
      }
      this.depositoPendente = null;
      try {
         this.gravarDados(true);
         this.pendenciaConfirmada = false;
      } catch (ArquivoDuravel.SubstituicaoSemConfirmacao erro) {
         // O estado novo já é visível. Mantém a devolução junto da retirada da ordem.
         this.pendenciaConfirmada = false;
         throw erro;
      } catch (IOException | RuntimeException erro) {
         this.depositoPendente = ordem;
         if (devolverAoVirtual) {
            restaurar(r.estoque, ordem.categoria(), antes);
         }
         throw erro;
      }
   }

   private void gravarDados() throws IOException {
      this.gravarDados(false);
   }

   private void gravarDados(boolean duravel) throws IOException {
      if (!this.dadosCarregados) {
         throw new IOException("dados.yml precisa ser carregado antes de gravar");
      }
      YamlConfiguration y = new YamlConfiguration();
      y.set("relogio.deslocamento", this.deslocamento);
      y.set("ultimoPagamentoHut", this.ultimoPagamentoHut);
      y.set("ultimoMovimentoManual", this.ultimoMovimentoManual);
      this.recibosContratos.forEach((id, premio) -> premio.gravar(y.createSection("recibosContratos." + id)));
      if (!this.experienciaOficios.isEmpty()) y.createSection("experienciaOficios", this.experienciaOficios);
      if (!this.recibosCargas.isEmpty()) {
         y.createSection("recibosCargas", this.recibosCargas);
      }
      if (!this.restosCargas.isEmpty()) {
         y.createSection("restosCargas", this.restosCargas);
      }
      if (this.depositoPendente != null) {
         this.depositoPendente.gravar(y.createSection("depositoPendente"));
      }

      for (Dados.Jogador jogador : this.jogadores.values()) {
         String string = "jogadores." + jogador.id + ".";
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
         ProgressoYaml.salvar(y.createSection(string + "aventura"), jogador.aventura);
         y.set(string + "armaRecebida", jogador.armaRecebida);
      }

      for (Dados.Reino reino : this.reinos.values()) {
         String string = "reinos." + reino.id + ".";
         y.set(string + "nome", reino.nome);
         y.set(string + "dono", reino.dono == null ? null : reino.dono.toString());
         y.set(string + "membros", reino.membros.stream().map(UUID::toString).toList());
         y.set(string + "nivel", reino.nivel);
         if (reino.raioExtra > 0) {
            y.set(string + "raioExtra", reino.raioExtra);
         }

         y.set(string + "obraAutomatica", reino.obraAutomatica);
         y.set(string + "pedidoObra", reino.pedidoObra);
         y.set(string + "ampliacaoAlvo", reino.ampliacaoAlvo);
         y.set(string + "patrulhasEtapa", reino.patrulhasEtapa);
         y.set(string + "ampliacaoProgresso", reino.ampliacaoProgresso);
         y.createSection(string + "objetivosBase", reino.objetivosBase);
         y.set(string + "cultivoMarinho", reino.cultivoMarinho);
         y.set(string + "obraPagaAte", reino.obraPagaAte);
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
         reino.tiposMadeira.forEach((k, v) -> y.set(string + "tiposMadeira." + k, v));
         if (reino.mercadorPos != null) {
            y.set(string + "mercadorPos", reino.mercadorPos);
         }

         if (reino.bauEstoque != null) {
            y.set(string + "bauEstoque", reino.bauEstoque);
         }

         reino.migrarBairroLegado();
         if (!reino.bairrosCidadaos.isEmpty()) {
            reino.bairrosCidadaos.forEach((nomeBairro, zona) -> y.set(string + "bairrosCidadaos." + nomeBairro, zona));
         }

         if (reino.rocaComunitaria != null) {
            y.set(string + "rocaComunitaria", reino.rocaComunitaria);
         }

         if (!reino.casasPrivadas.isEmpty()) {
            y.set(string + "casasPrivadas", new ArrayList<>(reino.casasPrivadas));
         }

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
         reino.moradores.forEach((indice, morador) -> {
            String chave = string + "moradores." + indice + ".";
            y.set(chave + "uuid", morador.uuid().toString());
            var cama = morador.cama();
            if (cama != null) y.set(chave + "cama", List.of(cama.x(), cama.y(), cama.z()));
         });
         y.set(string + "pedreira", reino.pedreira);
         y.set(string + "pedreiraFundo", reino.pedreiraFundo);
         if (!reino.trabalhoFora.isEmpty()) {
            y.set(string + "trabalhoFora", new ArrayList<>(reino.trabalhoFora));
         }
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
         LinkedHashMap<String, Object> m = new LinkedHashMap<>();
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

         ArrayList<LinkedHashMap<String, Object>> hs = new ArrayList<>();

         for (Dados.Herdeiro h : casamento.herdeiros) {
            LinkedHashMap<String, Object> hm = new LinkedHashMap<>(
               Map.of(
                  "nome",
                  h.nome(),
                  "raca",
                  h.raca().name(),
                  "traco",
                  h.traco(),
                  "nascido",
                  h.nascido(),
                  "sexo",
                  String.valueOf(h.sexo()),
                  "bastardo",
                  h.bastardo()
               )
            );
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
         LinkedHashMap<String, Object> mx = new LinkedHashMap<>();
         mx.put("id", e.id);
         mx.put("origem", e.origem);
         mx.put("alvo", e.alvo);
         mx.put("chegou", e.chegou);
         mx.put("ultimaAcao", e.ultimaAcao);
         mx.put("acoes", e.acoes);
         mx.put("duplo", e.duplo);
         if (e.mandante != null) {
            mx.put("mandante", e.mandante.toString());
         }

         arrayList.add(mx);
      }

      y.set("espioes", arrayList);

      File arquivo = new File(this.pasta, "dados.yml");
      if (!duravel && this.recibosContratos.isEmpty() && this.recibosCargas.isEmpty() && this.depositoPendente == null && this.ultimoPagamentoHut == null && this.ultimoMovimentoManual == null) {
         ArquivoAtomico.salvar(y, arquivo);
      } else {
         ArquivoDuravel.salvar(y, arquivo);
      }
   }

   private static <E extends Enum<E>> E enumOu(Class<E> c, String s) {
      if (s == null) {
         return null;
      } else {
         try {
            return Enum.valueOf(c, s);
         } catch (IllegalArgumentException var3) {
            return null;
         }
      }
   }
}
