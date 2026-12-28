package br.reinos.servico;

import br.reinos.dados.Armazem;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Ampliacao;
import br.reinos.regras.EconomiaVila;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;

public final class Reinos {
   private final Armazem a;
   private final Map<UUID, Entry<UUID, Long>> pedidos = new HashMap<>();
   private final Random rnd = new Random();
   public boolean umaRacaPorReino = true;

   public Reinos(Armazem a) {
      this.a = a;
   }

   private static String slug(String nome) {
      return nome.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
   }

   public Dados.Reino reinoDaRaca(Raca r) {
      if (r == null) {
         return null;
      } else {
         for (Dados.Reino o : this.a.reinos.values()) {
            if (!o.npc && o.dono != null) {
               Dados.Jogador d = this.a.jogadores.get(o.dono);
               if (d != null && d.raca == r) {
                  return o;
               }
            }
         }

         return null;
      }
   }

   public Reinos.R validarFundacao(UUID dono, String nomeJogador, String nome, String mundo, int x, int y, int z) {
      Dados.Jogador j = this.a.jogador(dono, nomeJogador);
      if (j.reino != null) {
         return Reinos.R.erro("Você já faz parte de um reino.");
      } else {
         Dados.Reino mesmaRaca = this.umaRacaPorReino ? this.reinoDaRaca(j.raca) : null;
         if (mesmaRaca == null) {
            if (nome != null && !nome.isBlank() && nome.length() <= 24) {
               String id = slug(nome);
               if (!id.isEmpty() && !this.a.reinos.containsKey(id)) {
                  for (Dados.Reino o : this.a.reinos.values()) {
                     if (o.mundo != null && o.mundo.equals(mundo) && Math.hypot(o.x - x, o.z - z) < o.raio() + 32) {
                        return Reinos.R.erro("Muito perto do território de " + o.nome + ".");
                     }
                  }

                  return Reinos.R.ok("Local disponível.");
               } else {
                  return Reinos.R.erro("Já existe um reino com esse nome.");
               }
            } else {
               return Reinos.R.erro("Escolha um nome de até 24 letras.");
            }
         } else {
            Dados.Jogador soberano = this.a.jogadores.get(mesmaRaca.dono);
            return Reinos.R.erro(
               "Já existe o reino da raça "
                  + j.raca.masculino
                  + ": "
                  + mesmaRaca.nome
                  + (soberano != null && soberano.nome != null ? " (soberano " + soberano.nome + ")" : "")
                  + ". Cada raça tem um só reino: peça um convite e use /reino entrar "
                  + mesmaRaca.id
                  + ", ou escolha outra raça."
            );
         }
      }
   }

   public Reinos.R fundar(UUID dono, String nomeJogador, String nome, String mundo, int x, int y, int z) {
      Reinos.R validacao = this.validarFundacao(dono, nomeJogador, nome, mundo, x, y, z);
      if (!validacao.ok()) {
         return validacao;
      } else {
         Dados.Jogador j = this.a.jogador(dono, nomeJogador);
         String id = slug(nome);
         long t = this.a.agora();
         Dados.Reino r = new Dados.Reino(id, nome.trim());
         r.sementeBase = UUID.randomUUID().getMostSignificantBits();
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
         return Reinos.R.ok("O reino " + r.nome + " foi fundado. Uma moradia pronta permite receber o primeiro cidadão.");
      }
   }

   public void produzir(Dados.Reino r) {
      long t = this.a.agora();
      double prodMult = r.npc ? 1.0 : EconomiaVila.multiplicadorProdutividade(r.lealdade);
      int cota = r.npc ? 100 : EconomiaVila.limitarCota(r.cotaVila);
      Regras.producao(r.nivel, r.cidadaos(), r.ultimaProducao, t).forEach((k, v) -> {
         double total = v * prodMult;
         EconomiaVila.Divisao div = EconomiaVila.dividir(total, cota);
         r.producao.merge(k, div.paraVila(), Double::sum);
         int pCid = (int)Math.floor(div.paraCidadao());
         if (!r.npc && pCid > 0) {
            r.reservaCidadaos.merge(k, pCid, Integer::sum);
         }
      });
      Map<String, Double> teto = Regras.producao(r.nivel, r.cidadaos(), 0L, 172800000L);
      r.producao.replaceAll((k, v) -> Math.min(v, teto.getOrDefault(k, v)));
      r.ultimaProducao = t;
      if (r.ultimoImposto <= 0L) {
         r.ultimoImposto = t;
      }

      long dt = Math.max(0L, Math.min(t - r.ultimoImposto, 172800000L));
      double taxaHora = r.npc ? Mundo.impostoPorHora(r.cidadaos(), r.nivel) : EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
      r.tesouro += taxaHora * dt / 3600000.0;
      r.ultimoImposto = t;
   }

   public Map<String, Integer> recolherParaEstoque(Dados.Reino r) {
      this.produzir(r);
      LinkedHashMap<String, Integer> entrou = new LinkedHashMap<>();
      r.producao.replaceAll((k, v) -> {
         int inteiro = (int)Math.floor(v);
         if (inteiro > 0) {
            r.estoque.merge(k, inteiro, Integer::sum);
            entrou.put(k, inteiro);
         }

         return v - inteiro;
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

   public Reinos.R evoluir(Dados.Reino r) {
      if (!r.npc) {
         return !Ampliacao.concluir(r, this.a.agora())
            ? Reinos.R.erro("A ampliação precisa ser concluída pelos cidadãos. Use /reino evoluir e /reino requisitos.")
            : Reinos.R.ok(r.nome + " agora é " + Regras.nomeNivel(r.nivel) + "!");
      } else {
         this.recolherParaEstoque(r);
         Regras.Avaliacao av = Regras.avaliarEvolucao(r.nivel, r.nivelDesde, this.a.agora(), this.a.maiorNivel(), r.estoque);
         int alvo = r.nivel + 1;
         switch (av.bloqueio()) {
            case TEMPO:
               return Reinos.R.erro(
                  "Ainda falta "
                     + Regras.duracao(av.faltaMs())
                     + " para "
                     + r.nome
                     + " virar "
                     + Regras.nomeNivel(alvo)
                     + "."
                     + (av.faltaRecursos().isEmpty() ? "" : " Recursos que faltam: " + av.faltaRecursos())
               );
            case RECURSOS:
               return Reinos.R.erro("Faltam recursos para virar " + Regras.nomeNivel(alvo) + ": " + av.faltaRecursos());
            default:
               Regras.recursosParaNivel(alvo).forEach((k, v) -> r.estoque.merge(k, -v, Integer::sum));
               r.nivel = alvo;
               r.nivelDesde = this.a.agora();
               return Reinos.R.ok(r.nome + " agora é " + Regras.nomeNivel(alvo) + "! Cidadãos: " + r.cidadaos() + ", território: " + r.raio() + " blocos.");
         }
      }
   }

   public Reinos.R expandir(UUID quem, int blocos, double custoPorBloco, int raioMax, boolean gratis) {
      Dados.Reino r = this.a.reinoDe(quem);
      if (r == null) {
         return Reinos.R.erro("Você não tem reino.");
      } else if (!quem.equals(r.dono) && !gratis) {
         return Reinos.R.erro("Só o soberano pode expandir o território do reino.");
      } else if (blocos >= 1 && blocos <= 100) {
         int atual = r.raio();
         int novo = atual + blocos;
         if (novo > raioMax) {
            return Reinos.R.erro("Limite máximo de raio do servidor: " + raioMax + " blocos (atual: " + atual + ").");
         } else {
            for (Dados.Reino o : this.a.reinos.values()) {
               if (o != r && o.mundo != null && o.mundo.equals(r.mundo)) {
                  double d = Math.hypot(o.x - r.x, o.z - r.z);
                  if (d < novo + o.raio() + 8) {
                     int maxLivre = Math.max(0, (int)Math.floor(d - o.raio() - 8.0) - atual);
                     return Reinos.R.erro("Essa expansão encostaria no território de " + o.nome + " (máximo livre nessa direção: +" + maxLivre + " blocos).");
                  }
               }
            }

            double custo = gratis ? 0.0 : blocos * Math.max(0.0, custoPorBloco);
            if (custo > 0.0) {
               Dados.Jogador j = this.a.jogadores.get(quem);
               double pessoal = j == null ? 0.0 : j.coroas;
               if (pessoal + r.tesouro + 1.0E-6 < custo) {
                  return Reinos.R.erro(
                     "Faltam coroas: precisa de "
                        + Diplomacia.fmt(custo)
                        + " coroas (você: "
                        + Diplomacia.fmt(pessoal)
                        + " + tesouro: "
                        + Diplomacia.fmt(r.tesouro)
                        + ")."
                  );
               }

               double doJogador = Math.min(pessoal, custo);
               if (j != null) {
                  j.coroas -= doJogador;
               }

               double doTesouro = custo - doJogador;
               if (doTesouro > 0.0) {
                  r.tesouro = Math.max(0.0, r.tesouro - doTesouro);
               }
            }

            r.raioExtra += blocos;
            return Reinos.R.ok(
               r.nome
                  + " expandido em +"
                  + blocos
                  + " blocos! Novo raio: "
                  + r.raio()
                  + " blocos"
                  + (custo > 0.0 ? " (-" + Diplomacia.fmt(custo) + " coroas)." : " (grátis).")
            );
         }
      } else {
         return Reinos.R.erro("Informe entre 1 e 100 blocos de raio por expansão.");
      }
   }

   public Reinos.R convidar(UUID dono, UUID alvo) {
      Dados.Reino r = this.a.reinoDe(dono);
      if (r != null && dono.equals(r.dono)) {
         r.convites.add(alvo);
         return Reinos.R.ok("Convite enviado.");
      } else {
         return Reinos.R.erro("Só o soberano pode convidar.");
      }
   }

   public Reinos.R entrar(UUID u, String nome, String reinoId) {
      Dados.Jogador j = this.a.jogador(u, nome);
      if (j.reino != null) {
         return Reinos.R.erro("Saia do seu reino antes.");
      } else {
         Dados.Reino r = this.a.reinos.get(reinoId);
         if (r == null) {
            return Reinos.R.erro("Reino não encontrado.");
         } else if (!r.convites.remove(u)) {
            return Reinos.R.erro("Você não foi convidado por " + r.nome + ".");
         } else {
            r.membros.add(u);
            j.reino = r.id;
            return Reinos.R.ok("Você agora faz parte de " + r.nome + ".");
         }
      }
   }

   public Reinos.R sair(UUID u) {
      Dados.Jogador j = this.a.jogadores.get(u);
      Dados.Reino r = this.a.reinoDe(u);
      if (r == null) {
         return Reinos.R.erro("Você não está em um reino.");
      } else if (u.equals(r.dono) && r.membros.size() > 1) {
         return Reinos.R.erro("Passe a coroa antes de sair (/reino coroa <jogador>).");
      } else {
         r.membros.remove(u);
         j.reino = null;
         if (r.membros.isEmpty()) {
            this.a.reinos.remove(r.id);
         }

         return Reinos.R.ok("Você deixou " + r.nome + ".");
      }
   }

   public boolean aliados(Dados.Reino x, Dados.Reino y) {
      if (x == null || y == null) {
         return false;
      } else if (x == y) {
         return true;
      } else if (this.a.relacao(x.id, y.id) == Mundo.Relacao.ALIANCA) {
         return true;
      } else {
         for (Dados.Casamento c : this.a.casamentos) {
            if (c.b != null) {
               Dados.Reino ra = this.a.reinoDe(c.a);
               Dados.Reino rb = this.a.reinoDe(c.b);
               if (ra == x && rb == y || ra == y && rb == x) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public boolean casados(UUID x, UUID y) {
      Dados.Casamento c = this.a.casamentoDe(x);
      return c != null && y.equals(c.outro(x));
   }

   public boolean temAcesso(UUID u, Dados.Reino dono) {
      if (dono == null) {
         return true;
      } else {
         Dados.Reino meu = this.a.reinoDe(u);
         if (meu != dono && !this.aliados(dono, meu)) {
            for (UUID m : dono.membros) {
               if (this.casados(u, m)) {
                  return true;
               }
            }

            return false;
         } else {
            return true;
         }
      }
   }

   public boolean mesmoLado(UUID x, UUID y) {
      if (this.casados(x, y)) {
         return true;
      } else {
         Dados.Reino rx = this.a.reinoDe(x);
         Dados.Reino ry = this.a.reinoDe(y);
         return rx != null && this.aliados(rx, ry);
      }
   }

   public Dados.Reino reinoEm(String mundo, int x, int z) {
      Dados.Reino melhor = null;
      double md = Double.MAX_VALUE;

      for (Dados.Reino r : this.a.reinos.values()) {
         double d;
         if (r.mundo != null && r.mundo.equals(mundo) && (d = Math.hypot(r.x - x, r.z - z)) <= r.raio() && d < md) {
            md = d;
            melhor = r;
         }
      }

      return melhor;
   }

   public Reinos.R pedir(UUID de, UUID para) {
      if (de.equals(para)) {
         return Reinos.R.erro("Você não pode se casar consigo mesmo.");
      } else if (this.a.casamentoDe(de) != null) {
         return Reinos.R.erro("Você já é casado.");
      } else if (this.a.casamentoDe(para) != null) {
         return Reinos.R.erro("Essa pessoa já é casada.");
      } else {
         Dados.Jogador jd = this.a.jogadores.get(de);
         if (jd != null && !Regras.podeCasarDeNovo(jd.divorciadoEm, this.a.agora())) {
            return Reinos.R.erro("Você se divorciou há pouco. Espere " + Regras.duracao(259200000L - (this.a.agora() - jd.divorciadoEm)) + ".");
         } else {
            this.pedidos.put(para, Map.entry(de, this.a.agora()));
            return Reinos.R.ok("Pedido feito! A outra pessoa tem 2 minutos para responder com /casar aceitar.");
         }
      }
   }

   public Reinos.R aceitar(UUID quem) {
      Entry<UUID, Long> p = this.pedidos.remove(quem);
      if (p != null && this.a.agora() - p.getValue() <= 120000L) {
         Dados.Jogador jq = this.a.jogadores.get(quem);
         if (jq != null && !Regras.podeCasarDeNovo(jq.divorciadoEm, this.a.agora())) {
            return Reinos.R.erro("Você se divorciou há pouco tempo.");
         } else if (this.a.casamentoDe(quem) == null && this.a.casamentoDe(p.getKey()) == null) {
            this.a.casamentos.add(new Dados.Casamento(p.getKey(), quem, null, this.a.agora()));
            Dados.Reino r1 = this.a.reinoDe(p.getKey());
            Dados.Reino r2 = this.a.reinoDe(quem);
            String alianca = r1 != null && r2 != null && r1 != r2 ? " Os reinos " + r1.nome + " e " + r2.nome + " agora são aliados." : "";
            return Reinos.R.ok("Casamento realizado!" + alianca);
         } else {
            return Reinos.R.erro("Alguém já se casou nesse meio-tempo.");
         }
      } else {
         return Reinos.R.erro("Nenhum pedido de casamento válido para você.");
      }
   }

   public Reinos.R recusar(UUID quem) {
      return this.pedidos.remove(quem) != null ? Reinos.R.ok("Pedido recusado.") : Reinos.R.erro("Nenhum pedido pendente.");
   }

   public Reinos.R casarComNobre(UUID u) {
      if (this.a.casamentoDe(u) != null) {
         return Reinos.R.erro("Você já é casado.");
      } else {
         Dados.Reino r = this.a.reinoDe(u);
         if (r != null && r.nivel >= 3) {
            Dados.Jogador j = this.a.jogadores.get(u);
            if (j != null && !Regras.podeCasarDeNovo(j.divorciadoEm, this.a.agora())) {
               return Reinos.R.erro("Você se divorciou há pouco tempo.");
            } else {
               Raca raca = Raca.values()[this.rnd.nextInt(Raca.values().length)];
               String[] nomes = new String[]{"Aldren", "Bryna", "Corvin", "Dália", "Eluan", "Fenna", "Garrick", "Helna", "Isolde", "Jorvik"};
               String nobre = nomes[this.rnd.nextInt(nomes.length)] + ", nobre " + raca.masculino.toLowerCase(Locale.ROOT);
               this.a.casamentos.add(new Dados.Casamento(u, null, nobre, this.a.agora()));
               return Reinos.R.ok("Casamento arranjado com " + nobre + ". A paz com o reino dele está selada.");
            }
         } else {
            return Reinos.R.erro("Casamentos arranjados exigem um reino de nível Cidade ou mais.");
         }
      }
   }

   public Reinos.R divorciar(UUID u) {
      Dados.Casamento c = this.a.casamentoDe(u);
      if (c == null) {
         return Reinos.R.erro("Você não é casado.");
      } else {
         this.a.casamentos.remove(c);
         long t;
         this.a.jogador(c.a, "?").divorciadoEm = t = this.a.agora();
         if (c.b != null) {
            this.a.jogador(c.b, "?").divorciadoEm = t;
         }

         return Reinos.R.ok("Divórcio feito. A aliança acabou, e há 3 dias de espera para casar de novo.");
      }
   }

   public Reinos.R herdeiro(UUID u) {
      Dados.Casamento c = this.a.casamentoDe(u);
      if (c == null) {
         return Reinos.R.erro("Herdeiros vêm de um casamento.");
      } else {
         long t = this.a.agora();
         if (!Regras.podeTerHerdeiro(c.desde, c.ultimoHerdeiro, t)) {
            long falta = Math.max(172800000L - (t - c.desde), c.ultimoHerdeiro <= 0L ? 0L : 604800000L - (t - c.ultimoHerdeiro));
            return Reinos.R.erro("Ainda não. Falta " + Regras.duracao(falta) + ".");
         } else {
            Dados.Jogador pa = this.a.jogadores.get(c.a);
            Dados.Jogador pb = c.b == null ? null : this.a.jogadores.get(c.b);
            Raca ra = pa != null && pa.raca != null ? pa.raca : Raca.HUMANO;
            Raca rb = pb != null && pb.raca != null ? pb.raca : ra;
            boolean primeiro = this.rnd.nextBoolean();
            Raca raca = primeiro ? ra : rb;
            Raca outra = primeiro ? rb : ra;
            String traco = raca == outra ? "puro sangue" : "traço " + outra.masculino.toLowerCase(Locale.ROOT);
            char sexo = (char)(this.rnd.nextBoolean() ? 77 : 70);
            String[] stringArray;
            if (sexo == 'M') {
               String[] stringArray2 = new String[]{"Tomas", "Bren", "Kael", "Otto", "Ravi", null};
               stringArray = stringArray2;
               stringArray2[5] = "Lúcio";
            } else {
               String[] stringArray3 = new String[]{"Lia", "Maren", "Tessa", "Yara", "Nadia", null};
               stringArray = stringArray3;
               stringArray3[5] = "Íris";
            }

            Dados.Herdeiro h = new Dados.Herdeiro(stringArray[this.rnd.nextInt(stringArray.length)], raca, traco, t, sexo);
            c.herdeiros.add(h);
            c.ultimoHerdeiro = t;
            return Reinos.R.ok("Nasceu " + h.nome() + ", " + raca.nome(sexo).toLowerCase(Locale.ROOT) + " (" + traco + "). Vira adulto em 14 dias.");
         }
      }
   }

   public String regente(Dados.Reino r) {
      if (r.dono == null) {
         return null;
      } else {
         Dados.Jogador d = this.a.jogadores.get(r.dono);
         if (d != null && this.a.agora() - d.ultimoLogin >= 864000000L) {
            Dados.Casamento c = this.a.casamentoDe(r.dono);
            if (c == null) {
               return null;
            } else {
               for (Dados.Herdeiro h : c.herdeiros) {
                  if (Regras.faseVida(h.nascido(), this.a.agora()) == Regras.FaseVida.ADULTO) {
                     return h.nome();
                  }
               }

               return null;
            }
         } else {
            return null;
         }
      }
   }

   public record R(boolean ok, String msg) {
      static Reinos.R ok(String m) {
         return new Reinos.R(true, m);
      }

      static Reinos.R erro(String m) {
         return new Reinos.R(false, m);
      }
   }
}
