package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.colonia.Hut;
import br.reinos.colonia.ProgressoHut;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Ampliacao;
import br.reinos.regras.Regras;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

public final class MateriaisObras {
   private static final int INTERVALO_VISTORIA = 100;
   private final ReinosPlugin p;
   private final Map<String, Integer> proximoCiclo = new HashMap<>();
   private final Map<String, Integer> aceleracao = new HashMap<>();
   private final Map<UUID, Integer> proximaVistoria = new HashMap<>();
   private final Map<String, String> situacaoServicos = new HashMap<>();

   public MateriaisObras(ReinosPlugin p) {
      this.p = p;
   }

   public boolean emAmpliacao(Dados.Reino r) {
      return r != null && r.ampliacaoAlvo > 0 && r.ampliacaoAlvo == r.nivel + 1;
   }

   public boolean estaAcelerada(Dados.Reino r) {
      if (!this.emAmpliacao(r)) {
         return false;
      }
      int a = this.aceleracao.getOrDefault(r.id, 1);
      return a > 1 || a == -1;
   }

   public boolean estaInstantanea(Dados.Reino r) {
      return this.emAmpliacao(r) && this.aceleracao.getOrDefault(r.id, 1) == -1;
   }

   public boolean acelerar(Dados.Reino r, int multiplicador, boolean instantaneo) {
      if (!this.emAmpliacao(r)) {
         return false;
      }
      if (instantaneo) {
         this.aceleracao.put(r.id, -1);
         this.concluirAmpliacao(r);
         return true;
      }
      if (this.estaAcelerada(r)) {
         return false;
      }
      this.aceleracao.put(r.id, Math.max(2, multiplicador));
      return true;
   }

   private void concluirAmpliacao(Dados.Reino r) {
      int falta = Math.max(1, Ampliacao.trabalhoNecessario(r.ampliacaoAlvo) - r.ampliacaoProgresso);
      Ampliacao.trabalhar(r, falta);
      this.finalizarAmpliacaoSePronta(r);
      this.p.armazem.salvar();
   }

   private void finalizarAmpliacaoSePronta(Dados.Reino r) {
      if (Ampliacao.pronta(r)) {
         this.aceleracao.remove(r.id);
         if (this.p.evolucao != null) this.p.evolucao.registrarNovaEtapa(r);
         Reinos.R res = this.p.reinos.evoluir(r);
         if (res.ok()) {
            this.avisar(r, res.msg() + " Próxima etapa exige novas construções, objetivos e obra.");
            if (this.automatica(r) && !r.aldeiaReal) {
               this.p.construtor.construir(r, null);
            }
         }
      }
   }

   public record ResultadoServicosObra(int somados, int progressoAtual, int meta, boolean concluiuAmpliacao) {}

   public static ResultadoServicosObra aplicarServicosDeObra(Dados.Reino r, int blocos, int divisor,
                                                            int minimo, int maximo, long agora) {
      if (r == null || r.npc || r.ampliacaoAlvo <= 0 || r.ampliacaoAlvo != r.nivel + 1 || blocos <= 0) {
         return new ResultadoServicosObra(0, r == null ? 0 : r.ampliacaoProgresso, 0, false);
      }
      int antes = r.ampliacaoProgresso;
      int meta = Ampliacao.trabalhoNecessario(r.ampliacaoAlvo);
      Ampliacao.trabalhar(r, Evolucao.calcularServicosPorObra(blocos, divisor, minimo, maximo));
      int atual = r.ampliacaoProgresso;
      boolean pronta = Ampliacao.pronta(r);
      // Em jogo a finalizacao passa por Reinos.evoluir, com os efeitos da nova etapa.
      if (pronta && agora > 0) Ampliacao.concluir(r, agora);
      return new ResultadoServicosObra(atual - antes, atual, meta, pronta);
   }

   public ResultadoServicosObra registrarServicosDeObra(Dados.Reino r, String nome, int blocos) {
      if (!this.emAmpliacao(r) || r.npc || blocos <= 0) {
         return new ResultadoServicosObra(0, r == null ? 0 : r.ampliacaoProgresso, 0, false);
      }
      var config = this.p.getConfig();
      String chave = "evolucao.servicos-por-obra.";
      var resultado = aplicarServicosDeObra(r, blocos, config.getInt(chave + "blocos-por-servico", 8),
         config.getInt(chave + "minimo", 15), config.getInt(chave + "maximo", 30), 0L);
      if (resultado.somados() > 0) {
         this.avisar(r, nome + " somou " + resultado.somados() + " serviços à ampliação ("
            + resultado.progressoAtual() + "/" + resultado.meta() + ").");
         this.finalizarAmpliacaoSePronta(r);
         this.p.armazem.salvar();
      }
      return resultado;
   }

   public static Map<String, Integer> receita(int alvo) {
      return alvo <= 1 ? Map.of("madeira", 32, "pedra", 16, "comida", 16) : Regras.recursosParaNivel(alvo);
   }

   public static Map<String, Integer> faltam(Dados.Reino r, int alvo) {
      Map<String, Integer> falta = new TreeMap<>();
      receita(alvo).forEach((k, v) -> {
         int n = v - r.estoque.getOrDefault(k, 0);
         if (n > 0) {
            falta.put(k, n);
         }
      });
      return falta;
   }

   public Map<String, Integer> faltamComBau(Dados.Reino r, int alvo) {
      Map<String, Integer> falta = new TreeMap<>();
      receita(alvo).forEach((k, v) -> {
         int tem = this.p.estoqueBau != null ? this.p.estoqueBau.totalDisponivel(r, k) : r.estoque.getOrDefault(k, 0);
         int n = v - tem;
         if (n > 0) {
            falta.put(k, n);
         }
      });
      return falta;
   }

   public static boolean pagarInicial(Dados.Reino r) {
      if (r.obraPagaAte >= r.nivel) {
         return false;
      } else if (!faltam(r, r.nivel).isEmpty()) {
         return false;
      } else {
         receita(r.nivel).forEach((k, v) -> r.estoque.merge(k, -v, Integer::sum));
         r.obraPagaAte = r.nivel;
         return true;
      }
   }

   public void solicitar(Dados.Reino r, boolean proximo) {
      if (!r.npc) {
         if (r.casasConstruidas > 0 && this.p.construtor.temProjeto(r)) {
            r.obraPagaAte = Math.max(r.obraPagaAte, r.nivel);
         }

         r.obraAutomatica = true;
         r.pedidoObra = Math.max(r.ampliacaoAlvo, proximo ? r.nivel + 1 : r.nivel);
         this.p.armazem.salvar();
      }
   }

   public String estado(Dados.Reino r) {
      if (r.ampliacaoAlvo > 0) {
         return "Ampliação para "
            + Regras.nomeNivel(r.ampliacaoAlvo)
            + ": "
            + r.ampliacaoProgresso
            + "/"
            + Ampliacao.trabalhoNecessario(r.ampliacaoAlvo)
            + " serviços dos cidadãos; materiais já pagos. "
            + this.condicaoSocial(r) + ". "
            + this.situacaoServicos.getOrDefault(r.id, "Aguardando vistoria.");
      } else if (!this.automatica(r)) {
         return "Construções + objetivo do estágio + materiais + obra dos cidadãos. " + this.condicaoSocial(r) + ". /reino requisitos";
      } else if (this.p.construtor.emObra(r)) {
         return "Construindo: " + this.p.construtor.estado(r);
      } else if (!r.obraAutomatica) {
         return "Use /reino construir para iniciar o projeto da aldeia.";
      } else {
         int alvo = r.pedidoObra > 0 ? r.pedidoObra : r.nivel;
         return r.obraPagaAte >= alvo
            ? "Projeto pago. " + this.p.construtor.estado(r) + ". Para ampliar: /reino evoluir."
            : "Projeto " + Regras.nomeNivel(alvo) + "; exige " + receita(alvo) + "; falta entregar " + faltam(r, alvo) + ". /reino depositar";
      }
   }

   public void tique() {
      int agora = Bukkit.getCurrentTick();
      if (agora % INTERVALO_VISTORIA < 5) {
         this.proximaVistoria.keySet().removeIf(id -> Bukkit.getEntity(id) == null);
         this.situacaoServicos.keySet().removeIf(id -> !this.emAmpliacao(this.p.armazem.reinos.get(id)));
         this.proximoCiclo.keySet().retainAll(this.p.armazem.reinos.keySet());
      }
      for (Dados.Reino r : new ArrayList<>(this.p.armazem.reinos.values())) {
         if (!r.npc && (r.obraAutomatica || this.emAmpliacao(r))
            && agora - this.proximoCiclo.getOrDefault(r.id, agora) >= 0) {
            this.proximoCiclo.put(r.id, agora + INTERVALO_VISTORIA);
            this.processar(r);
         }
      }
   }

   public boolean automatica(Dados.Reino r) {
      return r.npc || this.p.getConfig().getBoolean("construcoes.aldeia-automatica", false);
   }

   public String condicaoSocial(Dados.Reino r) {
      int precisa = Math.min(Ampliacao.populacao(r.nivel + 1), Math.max(1, this.p.getConfig().getInt("cidadaos.fisicos-maximo", 10)));
      int presentes = this.p.vida.entidades(r, "cidadao").size() + this.p.vida.entidades(r, "guarda").size();
      return "Habitantes presentes " + presentes + "/" + precisa + "; lealdade " + r.lealdade + "/" + Ampliacao.lealdade(r.nivel + 1);
   }

   private boolean povoPronto(Dados.Reino r) {
      int precisa = Math.min(Ampliacao.populacao(r.nivel + 1), Math.max(1, this.p.getConfig().getInt("cidadaos.fisicos-maximo", 10)));
      return r.lealdade >= Ampliacao.lealdade(r.nivel + 1) && this.p.vida.entidades(r, "cidadao").size() + this.p.vida.entidades(r, "guarda").size() >= precisa;
   }

   private void processar(Dados.Reino r) {
      if (!this.p.construtor.emObra(r)) {
         if (this.automatica(r) && !r.aldeiaReal && r.ampliacaoAlvo == 0) {
            if (r.obraPagaAte < r.nivel) {
               if (!pagarInicial(r)) {
                  return;
               }

               this.p.armazem.salvar();
            }

            if (this.p.construtor.precisaConstruir(r) || !this.p.construtor.temProjeto(r)) {
               this.p.construtor.construir(r, null);
               return;
            }
         }

         if (r.pedidoObra > r.nivel || this.emAmpliacao(r)) {
            if (this.p.evolucao == null || !this.p.evolucao.liberado(r)) {
               this.situacaoServicos.put(r.id, "Aguardando a verificação das construções e da missão da etapa.");
               return;
            }
            if (!this.povoPronto(r)) {
               this.situacaoServicos.put(r.id, "Aguardando a população e a lealdade mínimas.");
               return;
            }
            if (r.ampliacaoAlvo == 0) {
               this.p.reinos.recolherParaEstoque(r);
               int alvo = r.nivel + 1;
               if (this.p.estoqueBau != null && this.p.estoqueBau.temBau(r) && this.faltamComBau(r, alvo).isEmpty()) {
                  receita(alvo).forEach((k, v) -> {
                     int faltaNoVirtual = v - r.estoque.getOrDefault(k, 0);
                     if (faltaNoVirtual > 0) {
                        int tirado = this.p.estoqueBau.retirar(r, k, faltaNoVirtual);
                        if (tirado > 0) {
                           r.estoque.merge(k, tirado, Integer::sum);
                        }
                     }
                  });
               }

               if (!Ampliacao.iniciar(r)) {
                  return;
               }

               this.p.armazem.salvar();
               this.avisar(r, "Materiais pagos. Cidadãos iniciaram os acabamentos e a vistoria das construções. O avanço fica salvo.");
            }

            if (r.ampliacaoAlvo == r.nivel + 1) {
               List<Location> locais = this.p.evolucao.locaisDeObra(r);
               if (locais.isEmpty()) {
                  this.situacaoServicos.put(r.id, "Nenhuma porta de moradia em vistoria. Aguardando exame do reino.");
                  this.p.evolucao.examinar(r, ex -> {});
               } else {
                  boolean tritao = this.p.vida.racaDo(r) == Raca.TRITAO;
                  int unidades = 0;
                  int indice = 0;
                  int aCaminho = 0;
                  int intervalo = INTERVALO_VISTORIA;

                  for (Entity e : this.p.vida.entidades(r, "cidadao")) {
                     if (!(e instanceof Mob m) || !m.isValid() || m.isDead()
                        || this.p.construtor.ocupadoEmObra(m.getUniqueId()) || !this.p.rotina.podeTrabalhar(m)
                        || tritao && this.p.trabalho.temCargaColheita(m)) {
                        continue;
                     }
                     if (indice >= 2) {
                        break;
                     }
                     UUID id = m.getUniqueId();
                     int inicial = r.ampliacaoProgresso / 4 + indice++;
                     int escolha = tritao ? this.proximaVistoria.getOrDefault(id, inicial) : inicial;
                     Location alvo = locais.get(Math.floorMod(escolha, locais.size()));
                     if (!alvo.getWorld().isChunkLoaded(alvo.getBlockX() >> 4, alvo.getBlockZ() >> 4)) {
                        if (tritao) {
                           this.proximaVistoria.put(id, escolha + 1);
                        }
                        continue;
                     }

                     boolean chegou;
                     if (tritao) {
                        Location bloco = alvo.toBlockLocation();
                        NavegacaoTritao navegacao = new NavegacaoTritao(this.p, r, m, 0);
                        chegou = navegacao.dentro(m.getLocation()) && podeVistoriar(m.getLocation(), m.getEyeHeight(), alvo, bloco);
                        if (!chegou) {
                           double altura = m.getEyeHeight();
                           if (!this.p.rotina.moverTritao(r, m, bloco, 0, posto -> podeVistoriar(posto, altura, alvo, bloco))) {
                              this.proximaVistoria.put(id, escolha + 1);
                              continue;
                           }
                        } else {
                           this.proximaVistoria.put(id, escolha + 1);
                        }
                     } else {
                        chegou = m.getLocation().distanceSquared(alvo) <= 9.0;
                     }

                     int espera = INTERVALO_VISTORIA;
                     if (chegou && this.p.huts != null) {
                        Hut posto = this.p.huts.posto(r, m, Hut.Tipo.CONSTRUTOR);
                        if (posto != null) {
                           espera = ProgressoHut.Beneficios.de(posto.tipo(), posto.nivel())
                              .intervaloVistoriaTicks(posto.tipo(), INTERVALO_VISTORIA);
                           intervalo = Math.min(intervalo, espera);
                        }
                     }
                     this.p.trabalho.esquecer(id);
                     this.p.construtor.reservar(id);
                     Bukkit.getScheduler().runTaskLater(this.p, () -> this.p.construtor.liberar(id), espera - 1L);
                     if (!chegou) {
                        aCaminho++;
                        if (!tritao) {
                           m.getPathfinder().moveTo(alvo, 0.65);
                        }
                        continue;
                     }

                     m.getPathfinder().stopPathfinding();
                     if (tritao) {
                        this.p.rotina.pararNaAgua(m);
                     }
                     m.lookAt(alvo);
                     m.swingMainHand();
                     this.p.corpos.balancar(m);
                     m.getWorld().playSound(alvo, Sound.BLOCK_WOOD_HIT, 0.3F, 1.1F);
                     unidades++;
                  }

                  String situacao = unidades > 0 ? "Vistorias realizadas no último ciclo: " + unidades + "."
                     : aCaminho > 0 ? "Cidadãos a caminho das construções."
                     : indice > 0 ? "Nenhum posto de vistoria alcançável neste ciclo."
                     : "Sem cidadãos disponíveis para vistoria neste horário.";
                  this.situacaoServicos.put(r.id, situacao);

                  if (unidades != 0) {
                     this.proximoCiclo.put(r.id, Bukkit.getCurrentTick() + intervalo);
                     int acel = this.aceleracao.getOrDefault(r.id, 1);
                     if (acel == -1) {
                        this.concluirAmpliacao(r);
                        return;
                     }

                     if (acel > 1) {
                        unidades *= acel;
                     }

                     Ampliacao.trabalhar(r, unidades);
                     this.finalizarAmpliacaoSePronta(r);
                     this.p.armazem.salvar();
                  }
               }
            }
         }
      }
   }

   private static boolean podeVistoriar(Location posto, double altura, Location alvo, Location bloco) {
      return posto.distanceSquared(alvo) <= 4.0 && Trabalho.acessoAoAlvo(posto.clone().add(0, altura, 0), bloco);
   }

   private void avisar(Dados.Reino r, String msg) {
      for (UUID id : r.membros) {
         Player pl = this.p.getServer().getPlayer(id);
         if (pl != null) {
            pl.sendMessage(msg);
         }
      }
   }
}
