package br.reinos.servico;

import br.reinos.dados.Armazem;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class Diplomacia {
   private final Armazem a;
   private final Random rnd;
   private final Map<String, String> propostas = new HashMap<>();
   private static final String[] NOMES_REINO = new String[]{
      "Valdoria", "Khazrim", "Brennar", "Ulthar", "Grakmor", "Sylvanor", "Morvath", "Ostrega", "Tharnis", "Elderan"
   };
   private static final String[] NOMES_REI = new String[]{"Aldric", "Brunhilda", "Corvin", "Dagna", "Eldrin", "Freya", "Gorm", "Hilda", "Ivar", "Jorunn"};
   public double protecaoNovatoDias = 3.0;

   public Diplomacia(Armazem a, Random rnd) {
      this.a = a;
      this.rnd = rnd;
   }

   public Dados.Reino criarNpc(String nome, Raca raca, Mundo.Personalidade p, String mundo, int x, int y, int z) {
      String id = nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
      Dados.Reino r = new Dados.Reino(id, nome);
      r.sementeBase = UUID.randomUUID().getMostSignificantBits();
      r.versaoProjeto = PlantaAldeia.versaoNova(raca);
      r.npc = true;
      r.racaNpc = raca;
      r.personalidade = p;
      int i = this.rnd.nextInt(NOMES_REI.length);
      r.nomeRei = NOMES_REI[i];
      r.sexoRei = (char)(i % 2 == 0 ? 77 : 70);
      long t;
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
      for (int k = 0; k < NOMES_REINO.length; k++) {
         String n = NOMES_REINO[(i + k) % NOMES_REINO.length];
         if (!this.a.reinos.containsKey(n.toLowerCase(Locale.ROOT))) {
            return n;
         }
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
      } else {
         Dados.Jogador d = r.dono == null ? null : this.a.jogadores.get(r.dono);
         return d == null ? null : d.raca;
      }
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
      if (qtd > 0 && npc.personalidade != Mundo.Personalidade.BARBARO) {
         if (jog != null && this.relacao(npc, jog) == Mundo.Relacao.GUERRA) {
            return 0.0;
         } else {
            this.atualizarMercado(npc);
            int rep = jog == null ? 0 : this.rep(npc, jog);
            double sat = npc.saturacao.getOrDefault(cat, 0.0);
            double valor = Mundo.valorVenda(cat, qtd, rep, npc.personalidade, sat);
            if (valor <= 0.0) {
               return 0.0;
            } else {
               npc.saturacao.put(cat, sat + qtd);
               if (jog != null) {
                  this.mudarRep(npc, jog, Mundo.repPorComercio(valor, npc.personalidade));
               }

               return Math.floor(valor * 100.0) / 100.0;
            }
         }
      } else {
         return 0.0;
      }
   }

   public double custoCompra(Dados.Reino npc, Dados.Reino jog, String cat, int qtd) {
      if (npc.personalidade == Mundo.Personalidade.BARBARO) {
         return 0.0;
      } else {
         return jog != null && this.relacao(npc, jog) == Mundo.Relacao.GUERRA ? 0.0 : Math.ceil(this.cotacaoCompra(npc, jog, cat) * qtd * 100.0) / 100.0;
      }
   }

   public Reinos.R venderDoEstoque(Dados.Reino jog, Dados.Reino npc, String cat, int qtd) {
      int tem = jog.estoque.getOrDefault(cat, 0);
      if (tem < qtd) {
         return Reinos.R.erro("O estoque só tem " + tem + " de " + cat + ".");
      } else {
         double v = this.vender(npc, jog, cat, qtd);
         if (v <= 0.0) {
            return Reinos.R.erro(npc.nome + " não comercia com você agora.");
         } else {
            jog.estoque.put(cat, tem - qtd);
            jog.tesouro += v;
            return Reinos.R.ok("Vendeu " + qtd + " de " + cat + " para " + npc.nome + " por " + fmt(v) + " coroas. Reputação: " + this.rep(npc, jog) + ".");
         }
      }
   }

   public Reinos.R comprarParaEstoque(Dados.Reino jog, Dados.Reino npc, String cat, int qtd) {
      double custo = this.custoCompra(npc, jog, cat, qtd);
      if (custo <= 0.0) {
         return Reinos.R.erro(npc.nome + " não vende para você agora.");
      } else if (jog.tesouro < custo) {
         return Reinos.R.erro("O tesouro tem " + fmt(jog.tesouro) + " coroas; precisa de " + fmt(custo) + ".");
      } else {
         jog.tesouro -= custo;
         jog.estoque.merge(cat, qtd, Integer::sum);
         this.mudarRep(npc, jog, Mundo.repPorComercio(custo, npc.personalidade));
         return Reinos.R.ok("Comprou " + qtd + " de " + cat + " de " + npc.nome + " por " + fmt(custo) + " coroas.");
      }
   }

   public Reinos.R presente(Dados.Reino jog, Dados.Reino npc, int coroas) {
      if (coroas <= 0) {
         return Reinos.R.erro("Valor inválido.");
      } else if (jog.tesouro < coroas) {
         return Reinos.R.erro("O tesouro não tem " + coroas + " coroas.");
      } else {
         jog.tesouro -= coroas;
         npc.tesouro += coroas;
         int d = Mundo.repPorPresente(coroas);
         this.mudarRep(npc, jog, d);
         return Reinos.R.ok(this.titulo(npc) + " de " + npc.nome + " agradece o presente. Reputação +" + d + " (agora " + this.rep(npc, jog) + ").");
      }
   }

   public Reinos.R pagar(Dados.Reino de, Dados.Reino para, int coroas) {
      if (coroas > 0 && !(de.tesouro < coroas)) {
         de.tesouro -= coroas;
         para.tesouro += coroas;
         if (para.npc) {
            this.mudarRep(para, de, Mundo.repPorPresente(coroas));
         }

         return Reinos.R.ok(de.nome + " pagou " + coroas + " coroas a " + para.nome + ".");
      } else {
         return Reinos.R.erro("O tesouro não tem " + coroas + " coroas.");
      }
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
      npc.missaoRecompensa = (int)Math.round(Mundo.PRECO_BASE.get(c) * qtd * 1.5);
   }

   public Reinos.R cumprirMissao(Dados.Reino jog, Dados.Reino npc) {
      if (npc.missaoCat == null) {
         return Reinos.R.erro("Nenhuma missão.");
      } else if (this.relacao(jog, npc) == Mundo.Relacao.GUERRA) {
         return Reinos.R.erro("Em guerra ninguém aceita sua ajuda.");
      } else {
         int tem = jog.estoque.getOrDefault(npc.missaoCat, 0);
         if (tem < npc.missaoQtd) {
            return Reinos.R.erro("Missão: entregar " + npc.missaoQtd + " de " + npc.missaoCat + ". O estoque tem " + tem + ".");
         } else {
            jog.estoque.put(npc.missaoCat, tem - npc.missaoQtd);
            jog.tesouro = jog.tesouro + npc.missaoRecompensa;
            this.mudarRep(npc, jog, 15);
            String m = "Missão cumprida para " + npc.nome + ": +" + npc.missaoRecompensa + " coroas e +15 de reputação (agora " + this.rep(npc, jog) + ").";
            this.novaMissao(npc);
            return Reinos.R.ok(m);
         }
      }
   }

   private void declarar(Dados.Reino x, Dados.Reino y) {
      Dados.Tratado t = this.a.tratado(x.id, y.id);
      t.relacao = Mundo.Relacao.GUERRA;
      t.desde = this.a.agora();
   }

   /** Motivo para a guerra não poder começar agora, ou null. Não muda nada. */
   public String impedimentoGuerra(Dados.Reino de, Dados.Reino alvo) {
      if (de == alvo) {
         return "Não dá para declarar guerra a si mesmo.";
      } else if (this.relacao(de, alvo) == Mundo.Relacao.GUERRA) {
         return "Vocês já estão em guerra.";
      } else {
         Dados.Tratado t = this.a.tratados.get(Dados.chave(de.id, alvo.id));
         if (t != null && t.relacao == Mundo.Relacao.TREGUA && this.a.agora() < t.tregaAte) {
            return "Há uma trégua até daqui a " + Regras.duracao(t.tregaAte - this.a.agora()) + ".";
         } else {
            for (Dados.Casamento c : this.a.casamentos) {
               if (c.b != null && (this.a.reinoDe(c.a) == de && this.a.reinoDe(c.b) == alvo || this.a.reinoDe(c.a) == alvo && this.a.reinoDe(c.b) == de)) {
                  return "Os soberanos são casados. Divórcio antes da guerra.";
               }
            }

            return null;
         }
      }
   }

   public Reinos.R declararGuerra(Dados.Reino de, Dados.Reino alvo) {
      String motivo = this.impedimentoGuerra(de, alvo);
      if (motivo != null) {
         return Reinos.R.erro(motivo);
      }

      this.declarar(de, alvo);
      if (alvo.npc) {
         this.mudarRep(alvo, de, -30);
      }

      return Reinos.R.ok(de.nome + " declarou guerra a " + alvo.nome + "!");
   }

   public Reinos.R pedirPazNpc(Dados.Reino jog, Dados.Reino npc, boolean pagar) {
      if (this.relacao(jog, npc) != Mundo.Relacao.GUERRA) {
         return Reinos.R.erro("Vocês não estão em guerra.");
      } else {
         int rep = this.rep(npc, jog);
         if (!Mundo.aceitaPazGratis(npc.personalidade, rep)) {
            int custo = Mundo.custoPaz(npc.nivel, npc.personalidade);
            if (!pagar) {
               return Reinos.R.erro(this.titulo(npc) + " só aceita paz com tributo de " + custo + " coroas. Use pagar.");
            }

            if (jog.tesouro < custo) {
               return Reinos.R.erro("O tributo é " + custo + " coroas; o tesouro tem " + fmt(jog.tesouro) + ".");
            }

            jog.tesouro -= custo;
            npc.tesouro += custo;
         }

         this.tregua(jog, npc);
         this.mudarRep(npc, jog, 15);
         return Reinos.R.ok("Paz com " + npc.nome + ". Trégua de 3 dias.");
      }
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
         return Reinos.R.erro(
            this.titulo(npc) + " recusa. " + (npc.personalidade == Mundo.Personalidade.BARBARO ? "Bárbaros não fazem alianças." : "Reputação " + rep + "/60.")
         );
      } else {
         Dados.Tratado t = this.a.tratado(jog.id, npc.id);
         t.relacao = Mundo.Relacao.ALIANCA;
         t.desde = this.a.agora();
         return Reinos.R.ok(npc.nome + " agora é aliado de " + jog.nome + "!");
      }
   }

   public String propostaRecebida(Dados.Reino quem, Dados.Reino de) {
      return quem != null && de != null ? this.propostas.get(de.id + ">" + quem.id) : null;
   }

   public String propostaEnviada(Dados.Reino de, Dados.Reino para) {
      return de != null && para != null ? this.propostas.get(de.id + ">" + para.id) : null;
   }

   public Reinos.R propor(Dados.Reino de, Dados.Reino para, String tipo) {
      if (de == para) {
         return Reinos.R.erro("Escolha outro reino.");
      } else if (tipo.equals("paz") && this.relacao(de, para) != Mundo.Relacao.GUERRA) {
         return Reinos.R.erro("Vocês não estão em guerra.");
      } else if (tipo.equals("alianca") && this.relacao(de, para) == Mundo.Relacao.GUERRA) {
         return Reinos.R.erro("Façam a paz primeiro.");
      } else if (tipo.equals("alianca") && this.relacao(de, para) == Mundo.Relacao.ALIANCA) {
         return Reinos.R.erro("Já são aliados.");
      } else {
         this.propostas.put(de.id + ">" + para.id, tipo);
         return Reinos.R.ok("Proposta de " + (tipo.equals("paz") ? "paz" : "aliança") + " enviada a " + para.nome + ".");
      }
   }

   public Reinos.R aceitar(Dados.Reino quem, Dados.Reino de) {
      String tipo = this.propostas.remove(de.id + ">" + quem.id);
      if (tipo == null) {
         return Reinos.R.erro("Nenhuma proposta de " + de.nome + ".");
      } else if (tipo.equals("paz")) {
         this.tregua(quem, de);
         return Reinos.R.ok("Paz entre " + de.nome + " e " + quem.nome + ". Trégua de 3 dias.");
      } else {
         Dados.Tratado t = this.a.tratado(quem.id, de.id);
         t.relacao = Mundo.Relacao.ALIANCA;
         t.desde = this.a.agora();
         return Reinos.R.ok(de.nome + " e " + quem.nome + " agora são aliados!");
      }
   }

   public Reinos.R romperAlianca(Dados.Reino de, Dados.Reino com) {
      if (this.relacao(de, com) != Mundo.Relacao.ALIANCA) {
         return Reinos.R.erro("Vocês não são aliados.");
      } else {
         this.a.tratado(de.id, com.id).relacao = Mundo.Relacao.NEUTRO;
         if (com.npc) {
            this.mudarRep(com, de, -25);
         }

         return Reinos.R.ok(de.nome + " rompeu a aliança com " + com.nome + ".");
      }
   }

   public List<Diplomacia.Evento> tique(Set<String> raidsPermitidas) {
      ArrayList<Diplomacia.Evento> ev = new ArrayList<>();
      long t = this.a.agora();
      List<Dados.Reino> js = this.jogadores();
      int[] niveis = js.stream().mapToInt(r -> r.nivel).toArray();

      for (Dados.Tratado tr : this.a.tratados.values()) {
         if (tr.relacao == Mundo.Relacao.TREGUA && t >= tr.tregaAte) {
            tr.relacao = Mundo.Relacao.NEUTRO;
         }
      }

      for (Dados.Reino npc : this.npcs()) {
         int novoNivel = Mundo.nivelNpc(npc.fundadoEm, t, npc.personalidade);
         if (novoNivel > npc.nivel) {
            npc.nivel = novoNivel;
            npc.nivelDesde = t;
            ev.add(new Diplomacia.Evento(npc.nome + " cresceu e agora é " + Regras.nomeNivel(novoNivel) + ".", null, null));
         }

         this.atualizarMercado(npc);
         double dias = (t - npc.ultimaDeriva) / 8.64E7;
         npc.ultimaDeriva = t;

         for (Dados.Reino j : js) {
            int antes = this.rep(npc, j);
            double diasJ = Math.max(0.0, Math.min(dias, (t - j.fundadoEm) / 8.64E7));
            npc.reputacao.put(j.id, Mundo.deriva(antes, npc.personalidade, diasJ, Mundo.disparou(j.nivel, niveis)));
            boolean novato = t - j.fundadoEm < (long)(this.protecaoNovatoDias * 8.64E7);
            Dados.Tratado trx = this.a.tratados.get(Dados.chave(npc.id, j.id));
            Mundo.Relacao rel = trx == null ? Mundo.Relacao.NEUTRO : trx.relacao;
            long trega = trx == null ? 0L : trx.tregaAte;
            if (!novato && Mundo.declaraGuerra(npc.personalidade, this.rep(npc, j), npc.nivel, j.nivel, rel, trega, t)) {
               this.declarar(npc, j);
               ev.add(new Diplomacia.Evento(this.titulo(npc) + " de " + npc.nome + " declarou guerra a " + j.nome + "!", null, null));
            }

            if (!novato
               && this.relacao(npc, j) == Mundo.Relacao.GUERRA
               && raidsPermitidas.contains(j.id)
               && dias > 0.0
               && this.rnd.nextDouble() < Math.min(1.0, Mundo.raidsPorDia(npc.personalidade) * dias)) {
               ev.add(new Diplomacia.Evento("Uma raid de " + npc.nome + " está chegando em " + j.nome + "!", npc.id, j.id));
            }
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
