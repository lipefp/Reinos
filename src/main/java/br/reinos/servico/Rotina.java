package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;

public final class Rotina {
   private final ReinosPlugin p;
   private final Random rnd = new Random();
   private final Map<UUID, Rotina.Estado> estados = new HashMap<>();
   private final HabitatCidadao habitat;

   public Rotina(ReinosPlugin p) {
      this.p = p;
      this.habitat = new HabitatCidadao(p);
   }

   public void iniciar() {
      Bukkit.getScheduler().runTaskTimer(this.p, this::tique, 60L, 20L);
      Bukkit.getScheduler().runTaskTimer(this.p, this.habitat::tiqueNado, 61L, 1L);
   }

   private void devolverIA(Entity e) {
      Dados.Reino r = this.reinoDe(e);
      if (e instanceof Mob m && (r == null || this.p.vida.racaDo(r) != Raca.TRITAO)) {
         m.setAware(true);
      }
   }

   public void desligar() {
      this.habitat.desligar();
   }

   public void preparar(Villager v, Raca raca) {
      this.habitat.atributos(v, raca);
      v.setHealth(v.getAttribute(Attribute.MAX_HEALTH).getValue());
   }

   public Location localSubmerso(Dados.Reino r, Location perto) {
      return this.habitat.localSubmerso(r, perto);
   }

   boolean recuperarProfundidade(Dados.Reino r, Mob morador) {
      return this.habitat.recuperarProfundidade(r, morador);
   }

   void recuperarMercador(Dados.Reino r, Mob mercador, Location centro) {
      if (!HabitatCidadao.agua(mercador.getLocation().getBlock())) {
         mercador.setGravity(true);
      } else if (mercador.getLocation().getBlockY() < r.y - 12) {
         Location posto = this.habitat.postoNoNivelDaVila(r, mercador, centro, false);
         if (posto != null && mercador.teleport(posto)) {
            mercador.setGravity(!HabitatCidadao.submerso(posto));
         }
      }
   }

   public Location nascimento(Dados.Reino r, Location normal) {
      Raca raça = this.p.vida.racaDo(r);
      if (raça == Raca.TRITAO) {
         return this.habitat.localSubmerso(r, this.p.vida.centro(r));
      } else {
         return HabitatCidadao.temeSol(raça) && HabitatCidadao.diaSolar(normal.getWorld()) ? this.habitat.localAbrigo(r, normal) : normal;
      }
   }

   public boolean moverNaAgua(Mob m, Location alvo) {
      return this.habitat.irNaAgua(m, alvo);
   }

   public boolean moverParaPostoSubmerso(Mob m, Location alvo, Predicate<Location> posto) {
      return this.habitat.irParaPosto(m, alvo, posto);
   }

   boolean moverTritao(Dados.Reino reino, Mob m, Location alvo, int margem, Predicate<Location> posto) {
      return this.habitat.irParaTritao(m, reino, alvo, margem, posto);
   }

   public boolean moverEmObra(Dados.Reino r, Mob m, Location alvo) {
      if (!this.podeTrabalhar(m)) {
         return false;
      } else if (this.p.vida.racaDo(r) != Raca.TRITAO) {
         return m.getPathfinder().moveTo(alvo, 0.65);
      } else {
         Location destino = this.habitat.localSubmerso(r, alvo);
         return destino != null && this.habitat.irNaAgua(m, destino);
      }
   }

   public void pararNaAgua(Mob m) {
      this.habitat.pararNado(m);
   }

   public boolean ativa() {
      return !"desligada".equalsIgnoreCase(this.p.getConfig().getString("cidadaos.rotina", "horario"));
   }

   private boolean livre() {
      return "livre".equalsIgnoreCase(this.p.getConfig().getString("cidadaos.rotina", "horario"));
   }

   public static boolean noturno(Raca r) {
      return r == Raca.ELFO_SOMBRIO || r == Raca.MORTO_VIVO || r == Raca.LICANTROPO || r == Raca.VAMPIRO;
   }

   private static int jeito(UUID u) {
      return Math.floorMod(u.hashCode(), 1000);
   }

   public static double hora(World w, UUID u) {
      double h = (w.getTime() + 6000L) % 24000L / 1000.0;
      h += (jeito(u) % 90 - 45) / 60.0;
      return (h + 24.0) % 24.0;
   }

   public static Rotina.Fase faseNaHora(double h) {
      if (h >= 6.0 && h < 7.0) {
         return Rotina.Fase.LAZER;
      } else if (h >= 7.0 && h < 12.0) {
         return Rotina.Fase.TRABALHO;
      } else if (h >= 12.0 && h < 13.0) {
         return Rotina.Fase.PAUSA;
      } else if (h >= 13.0 && h < 17.0) {
         return Rotina.Fase.TRABALHO;
      } else {
         return h >= 17.0 && h < 20.0 ? Rotina.Fase.LAZER : Rotina.Fase.CASA;
      }
   }

   @SuppressWarnings("unchecked")
   private static boolean cicloDiaAtivo(World w) {
      if (w == null) {
         return true;
      }
      for (String nome : new String[]{"advance_time", "doDaylightCycle"}) {
         GameRule<?> regra = GameRule.getByName(nome);
         if (regra != null && regra.getType() == Boolean.class) {
            Boolean valor = w.getGameRuleValue((GameRule<Boolean>)regra);
            if (valor != null) {
               return valor;
            }
         }
      }
      return true;
   }

   public static Rotina.Fase resolverFase(
      boolean modoLivre,
      boolean cicloDiaAtivo,
      double horaMundo,
      boolean noturno,
      long agoraMs,
      int jeito,
      boolean tarefaEmAndamento
   ) {
      if (modoLivre || !cicloDiaAtivo) {
         long ciclo = (agoraMs / 1000L + jeito * 7L) % 480L;
         Rotina.Fase f = ciclo < 360L ? Rotina.Fase.TRABALHO : Rotina.Fase.LAZER;
         return f == Rotina.Fase.LAZER && tarefaEmAndamento ? Rotina.Fase.TRABALHO : f;
      } else {
         double h = noturno ? (horaMundo + 12.0) % 24.0 : horaMundo;
         Rotina.Fase f = faseNaHora(h);
         if (f == Rotina.Fase.TRABALHO && !tarefaEmAndamento && (agoraMs / 60000L + jeito) % 8L == 0L) {
            return Rotina.Fase.LAZER;
         }
         return f;
      }
   }

   public Rotina.Fase fase(Entity e, Raca raca) {
      UUID u = e.getUniqueId();
      boolean tarefaAtiva = this.p.trabalho != null && this.p.trabalho.ocupado(u);
      return resolverFase(
         this.livre(),
         cicloDiaAtivo(e.getWorld()),
         hora(e.getWorld(), u),
         noturno(raca),
         System.currentTimeMillis(),
         jeito(u),
         tarefaAtiva
      );
   }

   private Dados.Reino reinoDe(Entity e) {
      String id = this.p.vida.reinoDe(e);
      return id == null ? null : this.p.armazem.reinos.get(id);
   }

   public boolean podeTrabalhar(Entity e) {
      if (!this.habitat.podeTrabalhar(e)) {
         return false;
      } else if (this.ativa() && "cidadao".equals(this.p.vida.papel(e))) {
         Dados.Reino r = this.reinoDe(e);
         return r == null ? true : this.fase(e, this.p.vida.racaDo(r)) == Rotina.Fase.TRABALHO;
      } else {
         return true;
      }
   }

   public String descricao(Entity e) {
      Dados.Reino r = this.reinoDe(e);
      if (r != null && this.ativa()) {
         Raca raca = this.p.vida.racaDo(r);
         Rotina.Fase f = this.fase(e, raca);
         Rotina.Estado s = this.estados.get(e.getUniqueId());

         return switch (f) {
            case TRABALHO -> "No expediente, trabalhando para o reino.";
            case PAUSA -> "Na pausa do almoço.";
            case LAZER -> s != null && s.atividade == Rotina.Atividade.CONVERSAR
               ? "De folga, conversando."
               : (s != null && s.atividade == Rotina.Atividade.NADAR ? "De folga, nadando." : "De folga, passeando.");
            case CASA -> noturno(raca) ? "Descansando longe do sol (vive à noite)." : "Em casa, descansando.";
         };
      } else {
         return "Trabalhando para o reino.";
      }
   }

   private void tique() {
      long agora = System.currentTimeMillis();
      Set<UUID> vistos = new HashSet<>();

      for (Dados.Reino r : this.p.armazem.reinos.values()) {
         Location c = this.p.vida.centro(r);
         if (c != null && c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) {
            Raca raca = this.p.vida.racaDo(r);
            List<Entity> cid = this.p.vida.entidades(r, "cidadao");

            for (Entity e : cid) {
               if (e instanceof Villager v) {
                  vistos.add(v.getUniqueId());
                  if (this.habitat.priorizar(r, v, raca)) {
                     this.estados.remove(v.getUniqueId());
                  } else if (raca == Raca.TRITAO && !this.p.construtor.ocupadoEmObra(v.getUniqueId())
                     && !this.p.trabalho.ocupado(v.getUniqueId()) && !this.p.trabalho.temCargaColheita(v)
                     && this.recuperarProfundidade(r, v)) {
                     this.estados.remove(v.getUniqueId());
                  } else if (this.ativa()) {
                     if (this.p.construtor.ocupadoEmObra(v.getUniqueId()) || this.p.trabalho.ocupado(v.getUniqueId())) {
                        this.devolverIA(v);
                        this.estados.remove(v.getUniqueId());
                     } else {
                        Rotina.Fase f = this.fase(v, raca);
                        if (v.isSleeping() && f != Rotina.Fase.CASA) {
                           v.wakeup();
                        }

                        if (v.isSleeping()) {
                           this.devolverIA(v);
                           this.estados.remove(v.getUniqueId());
                        } else if (f == Rotina.Fase.TRABALHO) {
                           this.devolverIA(v);
                           this.estados.remove(v.getUniqueId());
                        } else {
                           Rotina.Estado s = this.estados.get(v.getUniqueId());
                           if (s == null || s.chegou && agora > s.ate || faseMudou(s, f)) {
                              this.devolverIA(v);
                              s = this.planejar(r, raca, v, f, cid);
                              this.estados.put(v.getUniqueId(), s);
                           }

                           this.seguir(r, raca, v, s, agora);
                        }
                     }
                  }
               }
            }
         }
      }

      this.estados.keySet().retainAll(vistos);
   }

   private static boolean faseMudou(Rotina.Estado s, Rotina.Fase f) {
      return s.fase != f;
   }

   private Rotina.Estado planejar(Dados.Reino r, Raca raca, Villager v, Rotina.Fase f, List<Entity> cid) {
      Rotina.Estado s = new Rotina.Estado();
      s.fase = f;
      Location c = this.p.vida.centro(r);
      World w = c.getWorld();
      long agora = System.currentTimeMillis();
      int indice = v.getPersistentDataContainer().getOrDefault(this.p.vida.kIndice, PersistentDataType.INTEGER, 0);
      if (f == Rotina.Fase.CASA && !r.npc) {
         var cama = this.p.vida.cama(r, v);
         Location acesso = this.p.evolucao.acessoAoLeito(r, cama);
         if (acesso != null) {
            s.atividade = Rotina.Atividade.DESCANSAR;
            s.alvo = acesso;
            s.cama = new Location(w, cama.x(), cama.y(), cama.z());
            s.permanencia = 120000L;
            return s;
         }
      }
      if (raca == Raca.TRITAO) {
         s.atividade = Rotina.Atividade.NADAR;
         Location perto = v.getLocation().clone().add(this.rnd.nextInt(13) - 6, 0.0, this.rnd.nextInt(13) - 6);
         s.alvo = this.habitat.postoNoNivelDaVila(r, v, perto, true);
         s.permanencia = 15000L;
         return s;
      } else {
         switch (f) {
            case PAUSA:
               s.atividade = Rotina.Atividade.ALMOCAR;
               s.alvo = this.perto(w, c, 5);
               s.permanencia = 15000L + this.rnd.nextInt(20000);
               break;
            case CASA:
               s.atividade = Rotina.Atividade.DESCANSAR;
               s.alvo = this.casa(r, indice);
               s.permanencia = 120000L;
               break;
            default:
               Entity amigo = this.parceiroLivre(v, cid);
               if (amigo != null && this.rnd.nextInt(3) == 0 && raca != Raca.TRITAO) {
                  s.atividade = Rotina.Atividade.CONVERSAR;
                  s.parceiro = amigo.getUniqueId();
                  s.alvo = amigo.getLocation();
                  s.permanencia = 10000L + this.rnd.nextInt(10000);
               } else {
                  Location l = this.lugarPreferido(r, raca, v);
                  boolean agua = l != null && l.getBlock().getType() == Material.WATER;
                  s.atividade = agua ? Rotina.Atividade.NADAR : Rotina.Atividade.PASSEAR;
                  s.alvo = l == null ? this.perto(w, c, 8) : l;
                  s.permanencia = 8000L + this.rnd.nextInt(17000);
               }
         }

         if (s.alvo == null) {
            s.alvo = c.clone().add(0.0, 1.0, 0.0);
         }

         return s;
      }
   }

   private Entity parceiroLivre(Villager v, List<Entity> cid) {
      List<Entity> l = new ArrayList<>();

      for (Entity e : cid) {
         if (e != v && e instanceof Villager o && !o.isSleeping() && !this.p.construtor.ocupadoEmObra(o.getUniqueId())) {
            Rotina.Estado s = this.estados.get(e.getUniqueId());
            if (s != null && e.getLocation().distanceSquared(v.getLocation()) < 1600.0) {
               l.add(e);
            }
         }
      }

      return l.isEmpty() ? null : l.get(this.rnd.nextInt(l.size()));
   }

   private Location casa(Dados.Reino r, int indice) {
      List<Location> portas = this.p.evolucao.locaisDeObra(r);
      if (portas.isEmpty()) {
         this.p.evolucao.examinar(r, ex -> {});
         return this.p.vida.centro(r);
      } else {
         Location porta = portas.get(Math.floorMod(indice, portas.size()));
         boolean pequena = Evolucao.racaPequena(this.p.vida.racaDo(r));
         Location segura = Evolucao.pontoSeguroPertoDePorta(
            porta.getWorld(), porta.getBlockX(), porta.getBlockY(), porta.getBlockZ(), pequena
         );
         return segura != null ? segura : porta;
      }
   }

   private Location perto(World w, Location c, int raio) {
      for (int t = 0; t < 12; t++) {
         int x = c.getBlockX() + this.rnd.nextInt(raio * 2 + 1) - raio;
         int z = c.getBlockZ() + this.rnd.nextInt(raio * 2 + 1) - raio;
         Location l = this.chao(w, x, z);
         if (l != null) {
            return l;
         }
      }

      return c.clone();
   }

   private Location chao(World w, int x, int z) {
      if (!w.isChunkLoaded(x >> 4, z >> 4)) {
         return null;
      } else {
         int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
         Material m = w.getBlockAt(x, y, z).getType();
         return m != Material.WATER && m != Material.LAVA && m.isSolid() ? new Location(w, x + 0.5, y + 1, z + 0.5) : null;
      }
   }

   private Location lugarPreferido(Dados.Reino r, Raca raca, Villager v) {
      Location c = this.p.vida.centro(r);
      World w = c.getWorld();
      double raio = Math.max(8.0, r.raio() * 0.75);
      boolean dia = w.isDayTime();
      Location melhor = null;
      double nota = -1.0E9;

      for (int t = 0; t < 14; t++) {
         double a = this.rnd.nextDouble() * Math.PI * 2.0;
         double d = Math.sqrt(this.rnd.nextDouble()) * raio;
         int x = (int)Math.floor(c.getX() + Math.cos(a) * d);
         int z = (int)Math.floor(c.getZ() + Math.sin(a) * d);
         if (w.isChunkLoaded(x >> 4, z >> 4)) {
            int topo = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Block b = w.getBlockAt(x, topo, z);
            boolean agua = b.getType() == Material.WATER;
            if (b.getType() != Material.LAVA) {
               Location l;
               if (agua) {
                  if (raca != Raca.TRITAO) {
                     continue;
                  }

                  int fundo = topo;

                  while (fundo > w.getMinHeight() && w.getBlockAt(x, fundo - 1, z).getType() == Material.WATER) {
                     fundo--;
                  }

                  if (topo - fundo < 1) {
                     continue;
                  }

                  l = new Location(w, x + 0.5, fundo + Math.min(1, topo - fundo), z + 0.5);
               } else {
                  if (!b.getType().isSolid()) {
                     continue;
                  }

                  l = new Location(w, x + 0.5, topo + 1, z + 0.5);
               }

               double n = this.rnd.nextDouble() * 2.0 - d / raio;

               n = switch (raca) {
                  case TRITAO -> n + (agua ? 8.0 : -2.0);
                  case ANAO -> n + (pedra(l) * 0.6 - (l.getY() > r.y + 6 ? 1 : 0));
                  case ELFO, FADA -> n + natureza(l) * 0.5;
                  case DRACONIANO -> n + (perto(l, Material.CAMPFIRE, Material.LAVA, Material.FURNACE) ? 3.0 : 0.0);
                  case ELFO_SOMBRIO, MORTO_VIVO -> n + (dia ? (coberto(l) ? 5 : -3) : natureza(l) * 0.2);
                  case LICANTROPO -> n + (dia ? (coberto(l) ? 3 : 0) : natureza(l) * 0.4 + d / raio * 2.0);
                  case ORC, MEIO_GIGANTE -> n + (2.0 - d / raio * 3.0);
                  case GOBLIN -> n + (perto(l, Material.CHEST, Material.BARREL, Material.COMPOSTER) ? 3.0 : 0.0);
                  default -> n + (1.5 - d / raio * 2.0);
               };
               if (n > nota) {
                  nota = n;
                  melhor = l;
               }
            }
         }
      }

      if (raca == Raca.ANAO && r.pedreira != null && this.rnd.nextInt(3) == 0) {
         String[] xyz = r.pedreira.split(",");

         try {
            Location q = this.chao(w, Integer.parseInt(xyz[0]) + this.rnd.nextInt(5) - 2, Integer.parseInt(xyz[2]) + this.rnd.nextInt(5) - 2);
            if (q != null) {
               return q;
            }
         } catch (RuntimeException var25) {
         }
      }

      return melhor;
   }

   private static int pedra(Location l) {
      int n = 0;

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            for (int dy = -1; dy <= 1; dy++) {
               Material m = l.clone().add(dx, dy, dz).getBlock().getType();
               if (Tag.BASE_STONE_OVERWORLD.isTagged(m) || m == Material.COBBLESTONE || m.name().endsWith("_ORE")) {
                  n++;
               }
            }
         }
      }

      return Math.min(n, 12);
   }

   private static int natureza(Location l) {
      int n = 0;

      for (int dx = -3; dx <= 3; dx++) {
         for (int dz = -3; dz <= 3; dz++) {
            for (int dy = 0; dy <= 5; dy++) {
               Material m = l.clone().add(dx, dy, dz).getBlock().getType();
               if (Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || Tag.FLOWERS.isTagged(m)) {
                  n++;
               }
            }
         }
      }

      return Math.min(n, 16);
   }

   private static boolean coberto(Location l) {
      for (int dy = 2; dy <= 8; dy++) {
         if (l.clone().add(0.0, dy, 0.0).getBlock().getType().isOccluding()) {
            return true;
         }
      }

      return false;
   }

   private static boolean perto(Location l, Material... ms) {
      Set<Material> s = Set.of(ms);

      for (int dx = -4; dx <= 4; dx++) {
         for (int dz = -4; dz <= 4; dz++) {
            for (int dy = -1; dy <= 2; dy++) {
               if (s.contains(l.clone().add(dx, dy, dz).getBlock().getType())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void seguir(Dados.Reino r, Raca raca, Villager v, Rotina.Estado s, long agora) {
      if (s.atividade == Rotina.Atividade.CONVERSAR && s.parceiro != null) {
         Entity o = Bukkit.getEntity(s.parceiro);
         if (o == null || !o.isValid() || o instanceof Villager ov && ov.isSleeping()) {
            s.ate = 0L;
            s.chegou = true;
            return;
         }

         s.alvo = o.getLocation();
      }

      if (s.alvo != null && s.alvo.getWorld().equals(v.getWorld())) {
         double d = v.getLocation().distance(s.alvo);
         double chegada = s.cama != null ? 0.85 : s.atividade == Rotina.Atividade.CONVERSAR ? 2.2 : 1.6;
         if (d <= chegada) {
            if (!s.chegou) {
               if (s.cama != null && raca != Raca.TRITAO
                  && s.cama.getWorld().isChunkLoaded(s.cama.getBlockX() >> 4, s.cama.getBlockZ() >> 4)
                  && s.cama.getBlock().getBlockData() instanceof Bed cama && !cama.isOccupied()
                  && v.getLocation().distanceSquared(s.cama.clone().add(0.5, 0, 0.5)) <= 4.0) {
                  v.sleep(s.cama);
               }
               s.chegou = true;
               s.ate = agora + s.permanencia;
            }

            v.getPathfinder().stopPathfinding();
            if (raca == Raca.TRITAO) {
               this.habitat.pararNado(v);
            }

            if (s.atividade == Rotina.Atividade.CONVERSAR && s.parceiro != null) {
               if (Bukkit.getEntity(s.parceiro) instanceof Mob om) {
                  v.lookAt(om);
                  om.lookAt(v);
                  if (this.rnd.nextInt(6) == 0) {
                     v.getWorld().spawnParticle(Particle.NOTE, v.getEyeLocation().add(0.0, 0.6, 0.0), 1);
                  }
               }
            } else if (this.rnd.nextInt(8) == 0) {
               v.setRotation(v.getLocation().getYaw() + (this.rnd.nextFloat() - 0.5F) * 90.0F, 0.0F);
            }
         } else {
            if (d < s.melhor - 0.5) {
               s.melhor = d;
               s.ultimoProgresso = agora;
            }

            if (agora >= s.proximaRota) {
               s.proximaRota = agora + 3000L;
               if (raca == Raca.TRITAO) {
                  this.moverTritao(r, v, s.alvo, 0, s.cama == null ? HabitatCidadao::submerso : local -> true);
               } else if (!v.getPathfinder().hasPath() || s.parceiro != null) {
                  v.getPathfinder().moveTo(s.alvo, s.atividade == Rotina.Atividade.CONVERSAR ? 0.55 : 0.5);
               }
            }

            if (agora - s.ultimoProgresso > 12000L) {
               s.ate = 0L;
               s.chegou = true;
            }
         }
      } else {
         s.ate = 0L;
         s.chegou = true;
      }
   }

   public boolean emDeslocamento(UUID id) {
      Rotina.Estado s = this.estados.get(id);
      return s != null && !s.chegou;
   }

   public boolean nadando(Entity e) {
      Rotina.Estado s = this.estados.get(e.getUniqueId());
      return e.isInWater()
         && e instanceof Villager v
         && v.getEyeLocation().getBlock().getType() == Material.WATER
         && (s == null || s.atividade == Rotina.Atividade.NADAR || s.atividade == null);
   }

   public String diagnostico(Entity e) {
      Rotina.Estado s = this.estados.get(e.getUniqueId());
      Dados.Reino r = this.reinoDe(e);
      Location l = e.getLocation();
      return String.format(
         Locale.ROOT,
         "%s h=%.1f fase=%s ativ=%s agua=%s olhoAgua=%s pos=%d,%d,%d alvo=%s chegou=%s",
         e.getName(),
         hora(e.getWorld(), e.getUniqueId()),
         r == null ? "-" : this.fase(e, this.p.vida.racaDo(r)),
         s == null ? "-" : s.atividade,
         e.isInWater(),
         e instanceof Villager v && v.getEyeLocation().getBlock().getType() == Material.WATER,
         l.getBlockX(),
         l.getBlockY(),
         l.getBlockZ(),
         s != null && s.alvo != null ? s.alvo.getBlockX() + "," + s.alvo.getBlockY() + "," + s.alvo.getBlockZ() : "-",
         s != null && s.chegou
      );
   }

   public String atividade(Entity e) {
      Rotina.Estado s = this.estados.get(e.getUniqueId());
      return s == null ? "-" : s.atividade.name();
   }

   public static enum Atividade {
      PASSEAR,
      CONVERSAR,
      DESCANSAR,
      NADAR,
      ALMOCAR;
   }

   private static final class Estado {
      Rotina.Atividade atividade;
      Location alvo;
      Location cama;
      Rotina.Fase fase;
      long proximaRota;
      long ate;
      long permanencia;
      boolean chegou;
      long ultimoProgresso = System.currentTimeMillis();
      double melhor = Double.MAX_VALUE;
      UUID parceiro;
   }

   public static enum Fase {
      TRABALHO,
      PAUSA,
      LAZER,
      CASA;
   }
}
