package br.reinos.modelo;

import br.reinos.regras.Moradias;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.AmbienteBase;
import br.reinos.servico.VariacaoBase;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Dados {
   private Dados() {
   }

   public static String chave(String a, String b) {
      return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
   }

   public static final class Casamento {
      public final UUID a;
      public final UUID b;
      public final String nobreNpc;
      public final long desde;
      public long ultimoHerdeiro;
      public boolean intrigasA;
      public boolean intrigasB;
      public UUID casoDe;
      public String casoReino;
      public String casoNobre;
      public long casoDesde;
      public long casoUltimo;
      public final List<Dados.Herdeiro> herdeiros = new ArrayList<>();

      public boolean intrigasLigadas() {
         return this.intrigasA && (this.b == null || this.intrigasB);
      }

      public Casamento(UUID a, UUID b, String nobreNpc, long desde) {
         this.a = a;
         this.b = b;
         this.nobreNpc = nobreNpc;
         this.desde = desde;
      }

      public boolean envolve(UUID u) {
         return this.a.equals(u) || u.equals(this.b);
      }

      public UUID outro(UUID u) {
         return this.a.equals(u) ? this.b : this.a;
      }
   }

   public static final class Espiao {
      public final String id;
      public final String origem;
      public final String alvo;
      public final long chegou;
      public long ultimaAcao;
      public int acoes;
      public boolean duplo;
      public UUID mandante;

      public Espiao(String id, String origem, String alvo, long chegou) {
         this.id = id;
         this.origem = origem;
         this.alvo = alvo;
         this.chegou = chegou;
      }
   }

   public record Herdeiro(String nome, Raca raca, String traco, long nascido, char sexo, boolean bastardo, String reino) {
      public Herdeiro(String nome, Raca raca, String traco, long nascido, char sexo) {
         this(nome, raca, traco, nascido, sexo, false, null);
      }
   }

   public static final class Jogador {
      public final UUID id;
      public String nome;
      public Raca raca;
      public char sexo = 'M';
      public int variacao = 1;
      public Classe classe;
      public long classeTrocadaEm;
      public double sangue = 100.0;
      public String reino;
      public long ultimoLogin;
      public long divorciadoEm;
      public boolean traidor;
      public double coroas;
      public boolean coroasIniciaisRecebidas;
      public final Progresso aventura = new Progresso();
      public boolean armaRecebida;

      public Jogador(UUID id, String nome) {
         this.id = id;
         this.nome = nome;
      }

      public boolean escolheuOrigem() {
         return this.raca != null && this.classe != null;
      }

      public String titulo(Dados.Reino r) {
         Object base = this.raca == null ? "" : "[" + this.raca.nome(this.sexo) + "] ";
         if (r != null) {
            base = (String)base + "[" + Regras.nomeNivel(r.nivel) + "] ";
         }

         return (String)base;
      }
   }

   public record VinculoMorador(UUID uuid, Moradias.Ponto cama) {}

   public static final class Reino {
      public boolean obraAutomatica;
      public int pedidoObra;
      public int obraPagaAte;
      public int ampliacaoAlvo;
      public int ampliacaoProgresso;
      public int patrulhasEtapa;
      public final Map<String, Integer> objetivosBase = new LinkedHashMap<>();
      public String cultivoMarinho;
      public final String id;
      public String nome;
      public UUID dono;
      public final Set<UUID> membros = new LinkedHashSet<>();
      public final Set<UUID> convites = new HashSet<>();
      public int nivel = 1;
      public int raioExtra;
      public AmbienteBase ambienteBase = AmbienteBase.PADRAO;
      public int versaoProjeto = 1;
      public Long sementeBase;
      public VariacaoBase variacaoBase = VariacaoBase.TRADICIONAL;
      public long fundadoEm;
      public long nivelDesde;
      public long ultimaProducao;
      public String mundo;
      public int x;
      public int y;
      public int z;
      public final Map<String, Integer> estoque = new LinkedHashMap<>();
      public final Map<String, Double> producao = new LinkedHashMap<>();
      public boolean npc;
      public Raca racaNpc;
      public double tesouro;
      public long ultimoImposto;
      public Mundo.Personalidade personalidade;
      public String nomeRei;
      public char sexoRei = 'M';
      public long ultimaDeriva;
      public long ultimaSaturacao;
      public final Map<String, Integer> reputacao = new LinkedHashMap<>();
      public final Map<String, Double> saturacao = new LinkedHashMap<>();
      public String missaoCat;
      public int missaoQtd;
      public int missaoRecompensa;
      public int lealdade = 70;
      public double taxa = 1.0;
      public int cotaVila = 50;
      public final Map<String, Integer> reservaCidadaos = new LinkedHashMap<>();
      /** De que árvore veio a madeira ainda não guardada. Só escolhe o item; a quantidade continua em estoque. */
      public final Map<String, Integer> tiposMadeira = new LinkedHashMap<>();
      public String mercadorPos;
      public String bauEstoque;
      public String bairroCidadaos;
      public final Map<String, String> bairrosCidadaos = new LinkedHashMap<>();
      public String rocaComunitaria;
      public final List<String> casasPrivadas = new ArrayList<>();
      public long ultimaLealdade;
      public long ultimoConsumo;
      public long festaAte;
      public long raidPerdidaEm;
      public long raidVencidaEm;
      public long protecaoEspioesAte;
      public long ultimaIntriga;
      public final List<Dados.Rumor> rumores = new ArrayList<>();
      public boolean aldeiaReal;
      public int casasConstruidas = -1;
      public final Map<Integer, VinculoMorador> moradores = new LinkedHashMap<>();
      public String pedreira;
      public int pedreiraFundo;
      public final Set<String> trabalhoFora = new LinkedHashSet<>();

      public static String normalizarNomeBairro(String nome) {
         if (nome == null) {
            return "";
         }
         String limpo = nome.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "_").replaceAll("[^a-z0-9_-]", "");
         return limpo.length() > 24 ? limpo.substring(0, 24) : limpo;
      }

      public void migrarBairroLegado() {
         if (this.bairroCidadaos != null && !this.bairroCidadaos.isBlank()) {
            if (this.bairrosCidadaos.isEmpty()) {
               this.bairrosCidadaos.put("principal", this.bairroCidadaos.trim());
            }
            this.bairroCidadaos = null;
         }
      }

      public Map<String, String> todosBairrosCidadaos() {
         if (!this.bairrosCidadaos.isEmpty()) {
            return this.bairrosCidadaos;
         }
         if (this.bairroCidadaos != null && !this.bairroCidadaos.isBlank()) {
            Map<String, String> legado = new LinkedHashMap<>();
            legado.put("principal", this.bairroCidadaos.trim());
            return legado;
         }
         return Map.of();
      }

      public void rumor(long t, String texto) {
         this.rumores.add(new Dados.Rumor(t, texto));

         while (this.rumores.size() > 15) {
            this.rumores.remove(0);
         }
      }

      public Reino(String id, String nome) {
         this.id = id;
         this.nome = nome;
      }

      public int cidadaos() {
         return Regras.cidadaosPorNivel(this.nivel);
      }

      public int raioBase() {
         if (this.npc) {
            return Regras.raioTerritorio(this.nivel);
         } else {
            int[] t = new int[]{0, 35, 45, 55, 70, 85};
            return this.nivel < t.length ? t[Math.max(0, this.nivel)] : 85 + (this.nivel - 5) * 15;
         }
      }

      public int raio() {
         return this.raioBase() + Math.max(0, this.raioExtra);
      }
   }

   public record Rumor(long quando, String texto) {
   }

   public static final class Tratado {
      public Mundo.Relacao relacao = Mundo.Relacao.NEUTRO;
      public long desde;
      public long tregaAte;
   }
}
