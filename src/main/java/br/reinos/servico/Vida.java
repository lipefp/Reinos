package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Moradias;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Raider;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Vindicator;
import org.bukkit.entity.Villager.Profession;
import org.bukkit.entity.Villager.Type;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.generator.structure.Structure;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.StructureSearchResult;

public final class Vida implements Listener {
   private final ReinosPlugin p;
   public final NamespacedKey kReino;
   public final NamespacedKey kPapel;
   public final NamespacedKey kIndice;
   private final NamespacedKey kCama;
   public final NamespacedKey kProfissao;
   public final NamespacedKey kRaid;
   public final NamespacedKey kEspiao;
   private final Random rnd = new Random();
   public final Map<String, Vida.Raid> raids = new LinkedHashMap<>();
   private static final String[] NOMES = new String[]{
      "Borin",
      "Hilde",
      "Tomas",
      "Maren",
      "Gunnar",
      "Ylva",
      "Ragnar",
      "Sigrid",
      "Olaf",
      "Ingrid",
      "Bram",
      "Lena",
      "Edric",
      "Nessa",
      "Halvar",
      "Tove",
      "Ulric",
      "Wenna",
      "Joran",
      "Kaia"
   };
   private static final Set<String> PAPEIS_DE_MORADOR = Set.of("cidadao", "guarda", "mercador", "rei");
   private static final Structure[] ALDEIAS = new Structure[]{
      Structure.VILLAGE_PLAINS, Structure.VILLAGE_TAIGA, Structure.VILLAGE_SAVANNA, Structure.VILLAGE_DESERT, Structure.VILLAGE_SNOWY
   };

   public Vida(ReinosPlugin p) {
      this.p = p;
      this.kReino = new NamespacedKey(p, "reino");
      this.kPapel = new NamespacedKey(p, "papel");
      this.kIndice = new NamespacedKey(p, "indice");
      this.kCama = new NamespacedKey(p, "moradia_cama");
      this.kProfissao = new NamespacedKey(p, "profissao");
      this.kRaid = new NamespacedKey(p, "raid");
      this.kEspiao = new NamespacedKey(p, "espiao");
   }

   private static String s(PersistentDataContainer c, NamespacedKey k) {
      return c.get(k, PersistentDataType.STRING);
   }

   public String reinoDe(Entity e) {
      return s(e.getPersistentDataContainer(), this.kReino);
   }

   public String papel(Entity e) {
      return s(e.getPersistentDataContainer(), this.kPapel);
   }

   public String profissao(Entity e) {
      return s(e.getPersistentDataContainer(), this.kProfissao);
   }

   public boolean ehEspiao(Entity e) {
      return e.getPersistentDataContainer().has(this.kEspiao, PersistentDataType.STRING);
   }

   private void marcarEspioes(Dados.Reino r, List<Entity> cid) {
      long t = this.p.armazem.agora();
      List<String> ativos = this.p.armazem.espioesEm(r.id).stream().filter(e -> t >= e.chegou && !e.duplo).map(e -> e.id).toList();
      HashMap<String, Entity> usados = new HashMap<>();

      for (Entity e2 : cid) {
         String id = s(e2.getPersistentDataContainer(), this.kEspiao);
         if (id != null) {
            if (ativos.contains(id) && !usados.containsKey(id)) {
               usados.put(id, e2);
            } else {
               e2.getPersistentDataContainer().remove(this.kEspiao);
            }
         }
      }

      for (String id : ativos) {
         Entity e3;
         if (!usados.containsKey(id) && !cid.isEmpty() && !this.ehEspiao(e3 = cid.get(Math.floorMod(id.hashCode(), cid.size())))) {
            e3.getPersistentDataContainer().set(this.kEspiao, PersistentDataType.STRING, id);
         }
      }
   }

   public Location centro(Dados.Reino r) {
      World w = r.mundo == null ? null : Bukkit.getWorld(r.mundo);
      return w == null ? null : new Location(w, r.x + 0.5, r.y, r.z + 0.5);
   }

   private boolean carregado(Location c) {
      return c != null && c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4);
   }

   private Location chao(Location c, double raio) {
      for (int tent = 0; tent < 40; tent++) {
         double r = tent < 20 ? raio : raio * 2.0;
         double ang = this.rnd.nextDouble() * Math.PI * 2.0;
         double d = this.rnd.nextDouble() * r;
         int x = (int)Math.floor(c.getX() + Math.cos(ang) * d);
         int z = (int)Math.floor(c.getZ() + Math.sin(ang) * d);
         Location l = this.seco(c.getWorld(), x, z);
         if (l != null) {
            return l;
         }
      }

      for (int k = 1; k <= 32; k++) {
         for (int dx = -k; dx <= k; dx++) {
            for (int dz = -k; dz <= k; dz++) {
               Location l;
               if (Math.max(Math.abs(dx), Math.abs(dz)) == k && (l = this.seco(c.getWorld(), c.getBlockX() + dx, c.getBlockZ() + dz)) != null) {
                  return l;
               }
            }
         }
      }

      return c.clone().add(0.0, 1.0, 0.0);
   }

   private Location seco(World w, int x, int z) {
      if (!w.isChunkLoaded(x >> 4, z >> 4)) {
         return null;
      } else {
         int y = w.getHighestBlockYAt(x, z);
         Material m = w.getBlockAt(x, y, z).getType();
         return m != Material.WATER && m != Material.LAVA && !m.name().endsWith("LEAVES") && m.isSolid() ? new Location(w, x + 0.5, y + 1, z + 0.5) : null;
      }
   }

   public Raca racaDo(Dados.Reino r) {
      if (r.npc) {
         return r.racaNpc;
      } else {
         Dados.Jogador d = r.dono == null ? null : this.p.armazem.jogadores.get(r.dono);
         return d != null && d.raca != null ? d.raca : Raca.HUMANO;
      }
   }

   public void escalar(LivingEntity le, double escala) {
      AttributeInstance at = le.getAttribute(Attribute.SCALE);
      if (at != null) {
         NamespacedKey k = new NamespacedKey(this.p, "raca");
         at.getModifiers().stream().filter(m -> m.getKey().equals(k)).forEach(at::removeModifier);
         if (escala != 1.0) {
            at.addModifier(new AttributeModifier(k, escala - 1.0, Operation.ADD_NUMBER));
         }
      }
   }

   private void ajustarPassagem(LivingEntity morador, Raca raca) {
      double escala = this.p.corpos != null && this.p.corpos.ativo() ? br.reinos.regras.PassagemPorta.escala(raca.escala) : raca.escala;
      AttributeInstance atual = morador.getAttribute(Attribute.SCALE);
      if (atual != null && Math.abs(atual.getValue() - escala) > 1.0E-6) this.escalar(morador, escala);
   }

   private static Profession prof(Regras.Profissao pr) {
      return switch (pr) {
         case LENHADOR -> Profession.FLETCHER;
         case COLETOR -> Profession.SHEPHERD;
         case FAZENDEIRO -> Profession.FARMER;
         case CACADOR -> Profession.LEATHERWORKER;
         case MINERADOR -> Profession.MASON;
         case FERREIRO -> Profession.ARMORER;
         case GUARDA -> Profession.NONE;
      };
   }

   private static Type tipo(Raca r) {
      return switch (r) {
         case ANAO, MEIO_GIGANTE -> Type.TAIGA;
         case ELFO, FADA -> Type.JUNGLE;
         case ELFO_SOMBRIO, MORTO_VIVO -> Type.SWAMP;
         case ORC, GOBLIN -> Type.SAVANNA;
         case DRACONIANO -> Type.DESERT;
         case TRITAO -> Type.SNOW;
         default -> Type.PLAINS;
      };
   }

   public int cidadaosFisicos(Dados.Reino r) {
      int base = Math.min(r.cidadaos(), this.p.getConfig().getInt("cidadaos.fisicos-maximo", 10));
      boolean exigir = this.p.getConfig().getBoolean("cidadaos.exigir-casa", true);
      int casas = this.p.evolucao != null ? this.p.evolucao.casasParaCidadaos(r) : Math.max(0, r.casasConstruidas);
      return Evolucao.limiteCidadaosPorCasas(base, r.npc, exigir, casas);
   }

   public List<Entity> entidades(Dados.Reino r, String papel) {
      Location c = this.centro(r);
      if (c == null) {
         return List.of();
      } else {
         int margem = this.p.trabalho != null ? this.p.trabalho.margemExterna() : Trabalho.MARGEM_EXTERNA_PADRAO;
         double raio = Trabalho.raioBuscaEntidades(r.raio(), margem);
         ArrayList<Entity> l = new ArrayList<>();

         for (Entity e : c.getWorld().getNearbyEntities(c, raio, 128.0, raio)) {
            if (r.id.equals(this.reinoDe(e)) && (papel == null || papel.equals(this.papel(e)))) {
               l.add(e);
            }
         }

         return l;
      }
   }

   /** Remove moradores de reinos que não existem mais; o corpo visual sai junto no próximo tique. */
   private void dispensarOrfaos() {
      for (World w : Bukkit.getWorlds()) {
         for (Villager v : w.getEntitiesByClass(Villager.class)) {
            String reino = this.reinoDe(v);
            String papel = this.papel(v);
            if (reino != null && papel != null && PAPEIS_DE_MORADOR.contains(papel) && !this.p.armazem.reinos.containsKey(reino)) {
               v.remove();
            }
         }
      }
   }

   private void atualizarMoradias(Dados.Reino reino, World mundo, List<Entity> residentes) {
      if (reino.npc || this.p.evolucao == null) return;
      var ocupadas = new HashSet<Moradias.Ponto>();
      reino.moradores.replaceAll((indice, vinculo) -> {
         var cama = vinculo.cama();
         if (cama == null) return vinculo;
         if (!this.camaPresenteOuDescarregada(reino, mundo, cama)) {
            return new Dados.VinculoMorador(vinculo.uuid(), null);
         }
         ocupadas.add(cama);
         return vinculo;
      });
      // O YAML antigo ignora o registro de moradores, mas preserva o PDC das entidades do mundo.
      for (Entity residente : residentes) {
         var dados = residente.getPersistentDataContainer();
         int indice = dados.getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1);
         int[] pos = dados.get(this.kCama, PersistentDataType.INTEGER_ARRAY);
         if (indice < 0 || pos == null || pos.length != 3 || reino.moradores.containsKey(indice)) continue;
         var cama = new Moradias.Ponto(pos[0], pos[1], pos[2]);
         if (this.camaPresenteOuDescarregada(reino, mundo, cama) && ocupadas.add(cama)) {
            reino.moradores.put(indice, new Dados.VinculoMorador(residente.getUniqueId(), cama));
         }
      }
      var livres = this.p.evolucao.leitos(reino).stream().map(Moradias.Leito::cama)
         .filter(cama -> !ocupadas.contains(cama) && this.p.evolucao.acessoAoLeito(reino, cama) != null)
         .iterator();
      for (Entity residente : residentes) {
         int indice = residente.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1);
         if (indice < 0) continue;
         var vinculo = reino.moradores.get(indice);
         if (vinculo != null && (!vinculo.uuid().equals(residente.getUniqueId()) || vinculo.cama() != null)) continue;
         var cama = livres.hasNext() ? livres.next() : null;
         this.gravarCama(residente, cama);
         reino.moradores.put(indice, new Dados.VinculoMorador(residente.getUniqueId(), cama));
      }
   }

   private boolean camaPresenteOuDescarregada(Dados.Reino reino, World mundo, Moradias.Ponto cama) {
      if (cama.y() < mundo.getMinHeight() || cama.y() >= mundo.getMaxHeight()
         || Math.hypot(cama.x() - (double)reino.x, cama.z() - (double)reino.z) > reino.raio()) return false;
      return !mundo.isChunkLoaded(cama.x() >> 4, cama.z() >> 4)
         || mundo.getBlockAt(cama.x(), cama.y(), cama.z()).getBlockData() instanceof Bed b && b.getPart() == Bed.Part.HEAD;
   }

   private void gravarCama(Entity morador, Moradias.Ponto cama) {
      var dados = morador.getPersistentDataContainer();
      if (cama == null) dados.remove(this.kCama);
      else dados.set(this.kCama, PersistentDataType.INTEGER_ARRAY, new int[]{cama.x(), cama.y(), cama.z()});
   }

   public Moradias.Ponto cama(Dados.Reino reino, Entity morador) {
      int indice = morador.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1);
      var vinculo = reino.moradores.get(indice);
      return vinculo != null && vinculo.uuid().equals(morador.getUniqueId()) ? vinculo.cama() : null;
   }

   private void liberarMorador(Entity morador) {
      Dados.Reino reino = this.p.armazem.reinos.get(this.reinoDe(morador));
      if (reino == null) return;
      int indice = morador.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1);
      var vinculo = reino.moradores.get(indice);
      if (vinculo != null && vinculo.uuid().equals(morador.getUniqueId())) reino.moradores.remove(indice);
   }

   public void sincronizar() {
      this.dispensarOrfaos();
      for (Dados.Reino r : new ArrayList<>(this.p.armazem.reinos.values())) {
         Location c = this.centro(r);
         if (this.carregado(c)) {
            int alvo = this.cidadaosFisicos(r);
            ArrayList<Entity> cid = new ArrayList<>();
            ArrayList<Entity> guardas = new ArrayList<>();
            ArrayList<Entity> rei = new ArrayList<>();
            ArrayList<Entity> mercadores = new ArrayList<>();

            for (Entity e : this.entidades(r, null)) {
               String pa = this.papel(e);
               if ("cidadao".equals(pa)) {
                  cid.add(e);
               } else if ("guarda".equals(pa)) {
                  guardas.add(e);
               } else if ("mercador".equals(pa)) {
                  mercadores.add(e);
               } else if ("rei".equals(pa)) {
                  rei.add(e);
               }
            }

            int qtdGuardas = 0;
            int qtdCid = alvo;

            for (int i = 0; i < alvo; i++) {
               if (Regras.profissaoDoCidadao(i, r.nivel) == Regras.Profissao.GUARDA) {
                  qtdGuardas++;
               }
            }

            int minGuardas = Math.max(0, this.p.getConfig().getInt("cidadaos.guardas-minimo", 2));
            int extrasQuartel = this.p.monumentos != null ? this.p.monumentos.guardasExtras(r) : 0;
            int alvoGuardas = Math.max(qtdGuardas, Math.min(4, minGuardas + Math.max(0, (r.nivel - 1) / 2))) + extrasQuartel;
            guardas.removeIf(ex -> {
               if (ex instanceof IronGolem) {
                  ex.remove();
                  return true;
               } else {
                  return false;
               }
            });
            HashSet<Integer> existentes = new HashSet<>();

            for (Entity ex : cid) {
               int idx = ex.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1);
               if (idx >= 0) existentes.add(idx);
               if (this.profissao(ex) == null) {
                  String nome = ex.customName() == null ? "" : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(ex.customName());
                  String inferida = Trabalho.resolverProfissao(null, nome);
                  if (inferida == null && idx >= 0) {
                     Regras.Profissao pr = Regras.profissaoDoCidadao(idx, r.nivel);
                     if (pr == Regras.Profissao.GUARDA) {
                        pr = idx % 3 == 0 ? Regras.Profissao.FAZENDEIRO : (idx % 3 == 1 ? Regras.Profissao.LENHADOR : Regras.Profissao.COLETOR);
                     }
                     inferida = pr.name();
                  }
                  if (inferida != null) {
                     ex.getPersistentDataContainer().set(this.kProfissao, PersistentDataType.STRING, inferida);
                  }
               }
            }

            HashSet<Integer> guardasExist = new HashSet<>();

            for (Entity ex : guardas) {
               guardasExist.add(ex.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, -1));
            }

            boolean escaneandoCasas = !r.npc && this.p.evolucao != null && this.p.evolucao.examinando(r);
            if (!escaneandoCasas) {
               int limiteExistentes = r.npc ? qtdCid
                  : Math.min(r.cidadaos(), this.p.getConfig().getInt("cidadaos.fisicos-maximo", 10));
               while (cid.size() > limiteExistentes) {
                  Entity removido = cid.remove(cid.size() - 1);
                  this.liberarMorador(removido);
                  removido.remove();
               }
            }

            while (guardas.size() > alvoGuardas) {
               guardas.remove(guardas.size() - 1).remove();
            }

            this.atualizarMoradias(r, c.getWorld(), cid);
            existentes.addAll(r.moradores.keySet());
            int criados = Math.max(cid.size(), existentes.size());

            for (int ix = 0; ix < alvo && criados < qtdCid; ix++) {
               if (!existentes.contains(ix)) {
                  Regras.Profissao pr = Regras.profissaoDoCidadao(ix, r.nivel);
                  if (pr == Regras.Profissao.GUARDA) {
                     pr = ix % 3 == 0 ? Regras.Profissao.FAZENDEIRO : (ix % 3 == 1 ? Regras.Profissao.LENHADOR : Regras.Profissao.COLETOR);
                  }

                  if (this.criarCidadao(r, ix, pr, c)) criados++;
               }
            }

            int gCriados = guardas.size();

            for (int g = 0; g < alvoGuardas && gCriados < alvoGuardas; g++) {
               int idxG = 100 + g;
               if (!guardasExist.contains(idxG)) {
                  this.criarGuarda(r, idxG, c);
                  gCriados++;
               }
            }

            if (r.npc && rei.isEmpty()) {
               this.criarRei(r, c);
            }

            if (!r.npc) {
               while (mercadores.size() > 1) {
                  mercadores.remove(mercadores.size() - 1).remove();
               }

               if (mercadores.isEmpty()) {
                  this.criarMercador(r, c);
               }

               this.marcarEspioes(r, cid);
            }

            for (Entity ex : this.entidades(r, null)) {
               String pa = this.papel(ex);
               if (ex instanceof Mob mob && ("cidadao".equals(pa) || "rei".equals(pa) || "mercador".equals(pa) || "guarda".equals(pa))) {
                  if ("cidadao".equals(pa) || "guarda".equals(pa)) this.ajustarPassagem(mob, this.racaDo(r));
                  this.p.corpos.vestir(mob, r, pa, ex.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, 0));
                  if ("mercador".equals(pa) && this.racaDo(r) == Raca.TRITAO && this.p.rotina != null
                     && (r.mercadorPos == null || r.mercadorPos.isBlank())) {
                     this.p.rotina.recuperarMercador(r, mob, c);
                  }
               }
            }

            double lim = r.raio();

            for (Entity exx : this.entidades(r, null)) {
               String paMob = this.papel(exx);
               if (!"raid".equals(paMob) && !"mercador".equals(paMob) && !"rei".equals(paMob) && exx instanceof Mob m) {
                  double d = Math.hypot(exx.getLocation().getX() - c.getX(), exx.getLocation().getZ() - c.getZ());
                  boolean trabFora = this.p.trabalho != null && this.p.trabalho.trabalhandoFora(exx.getUniqueId());
                  double limEfetivo = trabFora ? lim + this.p.trabalho.margemExterna() + 6.0 : lim;
                  boolean tritaoLonge = this.racaDo(r) == Raca.TRITAO && d > limEfetivo;
                  if (tritaoLonge || d > limEfetivo + 24.0 || exx.isInWater() && !(exx instanceof IronGolem) && this.racaDo(r) != Raca.TRITAO) {
                     Location retorno = this.pontoNoCentro(r, c);
                     if (retorno != null) {
                        m.teleport(retorno);
                     }
                  } else if (d > limEfetivo) {
                     Location retorno = this.chao(c, lim * 0.4);
                     if (this.p.rotina != null) {
                        this.p.rotina.moverEmObra(r, m, retorno);
                     } else {
                        m.getPathfinder().moveTo(retorno, 0.6);
                     }
                  }
               }
            }
         }
      }
   }

   public Location pontoNoCentro(Dados.Reino r, Location c) {
      if (c != null && c.getWorld() != null) {
         if (this.racaDo(r) == Raca.TRITAO) {
            World w = c.getWorld();

            int x = c.getBlockX(), z = c.getBlockZ();
            for (int dy : new int[]{0, 1, 2}) {
               int y = c.getBlockY() + dy;
               if (y <= w.getMinHeight() || y >= w.getMaxHeight() - 1) continue;
               Block b = w.getBlockAt(x, y, z);
               if (b.isPassable() && b.getRelative(0, 1, 0).isPassable()
                  && (HabitatCidadao.submerso(b.getLocation())
                     || b.getType().isAir() && b.getRelative(0, -1, 0).getType().isSolid())) {
                  return new Location(w, x + .5, y + .015625, z + .5);
               }
            }
         }

         Location l = this.chao(c, 3.0);
         return l != null ? l : c.clone().add(0.5, 1.0, 0.5);
      } else {
         return null;
      }
   }

   // A reunião não deve escolher a primeira coluna de água sob um piso sólido.
   // Cada posto é validado com as dimensões do próprio morador.
   private int reunirTritoes(Dados.Reino r, Location centro) {
      List<Mob> moradores = new ArrayList<>();
      for (Entity e : this.entidades(r, null)) {
         if (e instanceof Mob m && m.isValid() && !m.isDead()
            && ("cidadao".equals(this.papel(m)) || "guarda".equals(this.papel(m)))) {
            moradores.add(m);
         }
      }
      List<Location> livres = new ArrayList<>();
      int x = centro.getBlockX(), z = centro.getBlockZ();
      for (int dy : new int[]{0, 1, 2}) {
         for (int raio = 0; raio <= 6; raio++) {
            for (int dx = -raio; dx <= raio; dx++) {
               for (int dz = -raio; dz <= raio; dz++) {
                  if (Math.max(Math.abs(dx), Math.abs(dz)) == raio) {
                     livres.add(new Location(centro.getWorld(), x + dx + .5,
                        centro.getBlockY() + dy + .015625, z + dz + .5));
                  }
               }
            }
         }
      }
      int movidos = 0;
      for (Mob m : moradores) {
         NavegacaoTritao nav = new NavegacaoTritao(this.p, r, m, 0);
         for (Location l : livres) {
            if (!nav.postoSeguro(l)) continue;
            // Não posicionar sob o nível da plataforma.
            boolean separado = false;
            for (int y = l.getBlockY() + 1; y <= centro.getBlockY() + 1; y++) {
               if (!l.getWorld().getBlockAt(l.getBlockX(), y, l.getBlockZ()).isPassable()) {
                  separado = true;
                  break;
               }
            }
            if (separado || moradores.stream().anyMatch(outro -> outro != m
               && outro.getLocation().distanceSquared(l) < 1.0)) continue;
            if (m.teleport(l)) {
               m.getPathfinder().stopPathfinding();
               this.p.trabalho.replanejarAposReuniao(m.getUniqueId());
               this.p.rotina.replanejarAposReuniao(m);
               movidos++;
            }
            break;
         }
      }
      return movidos;
   }

   public int reunirNoCentro(Dados.Reino r) {
      if (r == null) {
         return 0;
      } else {
         Location c = this.centro(r);
         if (c != null && c.getWorld() != null) {
            c.getWorld().getChunkAt(c.getBlockX() >> 4, c.getBlockZ() >> 4);
            if (this.racaDo(r) == Raca.TRITAO) {
               return this.reunirTritoes(r, c);
            }
            int removidos = 0;

            for (Entity en : new ArrayList<>(c.getWorld().getEntities())) {
               if (r.id.equals(this.reinoDe(en))) {
                  String pa = this.papel(en);
                  if ("cidadao".equals(pa) || "guarda".equals(pa) || "mercador".equals(pa)) {
                     this.liberarMorador(en);
                     en.remove();
                     removidos++;
                  }
               }
            }

            int alvo = this.cidadaosFisicos(r);
            if (r.npc || !this.p.getConfig().getBoolean("cidadaos.exigir-casa", true)) {
               alvo = Math.max(1, alvo);
            }

            Location centroSeguro = this.pontoNoCentro(r, c);

            for (int i = 0; i < alvo; i++) {
               if (r.moradores.containsKey(i)) continue;
               Regras.Profissao pr = Regras.profissaoDoCidadao(i, r.nivel);
               if (pr == Regras.Profissao.GUARDA) {
                  pr = i % 3 == 0 ? Regras.Profissao.FAZENDEIRO : (i % 3 == 1 ? Regras.Profissao.LENHADOR : Regras.Profissao.COLETOR);
               }

               Location l = centroSeguro.clone().add((this.rnd.nextDouble() - 0.5) * 3.0, 0.0, (this.rnd.nextDouble() - 0.5) * 3.0);
               Villager criado = this.criarCidadaoEm(r, i, pr, l);
               if (criado.isValid() && !r.npc) r.moradores.put(i, new Dados.VinculoMorador(criado.getUniqueId(), null));
            }

            int minGuardas = Math.max(0, this.p.getConfig().getInt("cidadaos.guardas-minimo", 2));
            int extrasQuartel = this.p.monumentos != null ? this.p.monumentos.guardasExtras(r) : 0;
            int alvoGuardas = Math.min(4, minGuardas + Math.max(0, (r.nivel - 1) / 2)) + extrasQuartel;

            for (int g = 0; g < alvoGuardas; g++) {
               Location l = centroSeguro.clone().add((this.rnd.nextDouble() - 0.5) * 3.0, 0.0, (this.rnd.nextDouble() - 0.5) * 3.0);
               this.criarGuardaEm(r, 100 + g, l);
            }

            if (!r.npc) {
               this.criarMercador(r, centroSeguro);
            }

            for (Entity e : this.entidades(r, null)) {
               String pa = this.papel(e);
               if (e instanceof Mob mob && ("cidadao".equals(pa) || "mercador".equals(pa) || "guarda".equals(pa))) {
                  this.p.corpos.vestir(mob, r, pa, e.getPersistentDataContainer().getOrDefault(this.kIndice, PersistentDataType.INTEGER, 0));
               }
            }

            return alvo + alvoGuardas;
         } else {
            return 0;
         }
      }
   }

   private void marcar(Entity e, Dados.Reino r, String papel, int indice) {
      PersistentDataContainer pdc = e.getPersistentDataContainer();
      pdc.set(this.kReino, PersistentDataType.STRING, r.id);
      pdc.set(this.kPapel, PersistentDataType.STRING, papel);
      pdc.set(this.kIndice, PersistentDataType.INTEGER, indice);
   }

   private boolean criarCidadao(Dados.Reino r, int i, Regras.Profissao pr, Location c) {
      Moradias.Ponto cama = null;
      Location casa = null;
      if (!r.npc && this.p.evolucao != null) {
         Set<Moradias.Ponto> ocupadas = new HashSet<>();
         r.moradores.values().forEach(vinculo -> ocupadas.add(vinculo.cama()));
         for (var leito : this.p.evolucao.leitos(r)) {
            if (ocupadas.contains(leito.cama())) continue;
            casa = this.p.evolucao.acessoAoLeito(r, leito.cama());
            if (casa != null) {
               cama = leito.cama();
               break;
            }
         }
      }
      if (casa == null && !r.npc && this.p.getConfig().getBoolean("cidadaos.exigir-casa", true)) return false;
      Location l = casa != null ? casa : this.pontoNoCentro(r, c);
      if (l == null) l = c.clone().add(0.5, 1.0, 0.5);
      Villager criado = this.criarCidadaoEm(r, i, pr, l);
      if (criado.isValid() && !r.npc) {
         this.gravarCama(criado, cama);
         r.moradores.put(i, new Dados.VinculoMorador(criado.getUniqueId(), cama));
      }
      return criado.isValid();
   }

   private Villager criarCidadaoEm(Dados.Reino r, int i, Regras.Profissao pr, Location l) {
      Raca raca = this.racaDo(r);
      return l.getWorld().spawn(l, Villager.class, v -> {
         this.marcar(v, r, "cidadao", i);
         v.getPersistentDataContainer().set(this.kProfissao, PersistentDataType.STRING, pr.name());
         if (this.p.rotina != null) {
            this.p.rotina.preparar(v, raca);
         }

         v.setProfession(prof(pr));
         v.setVillagerType(tipo(raca));
         v.setVillagerLevel(Math.min(5, r.nivel));
         v.setRecipes(List.of());
         v.setPersistent(true);
         v.setRemoveWhenFarAway(false);
         v.customName(Component.text(NOMES[(i + r.id.hashCode() & 2147483647) % NOMES.length] + " · " + pr.nome(), NamedTextColor.YELLOW));
         v.setCustomNameVisible(true);
         this.escalar(v, raca.escala);
      });
   }

   private void criarGuarda(Dados.Reino r, int indice, Location c) {
      Location nascimento = this.pontoNoCentro(r, c);
      if (nascimento == null) {
         nascimento = c.clone().add(0.5, 1.0, 0.5);
      }

      this.criarGuardaEm(r, indice, nascimento);
   }

   private void criarGuardaEm(Dados.Reino r, int indice, Location nascimento) {
      Raca raca = this.racaDo(r);
      nascimento.getWorld().spawn(nascimento, Villager.class, g -> {
         this.marcar(g, r, "guarda", indice);
         if (this.p.rotina != null) {
            this.p.rotina.preparar(g, raca);
         }

         AttributeInstance maxHp = g.getAttribute(Attribute.MAX_HEALTH);
         if (maxHp != null) {
            maxHp.setBaseValue(40.0 + Math.max(0.0, (double)raca.vidaExtra));
            g.setHealth(maxHp.getValue());
         }

         g.setProfession(Profession.WEAPONSMITH);
         g.setVillagerType(tipo(raca));
         g.setVillagerLevel(Math.min(5, Math.max(2, r.nivel)));
         g.setRecipes(List.of());
         g.setPersistent(true);
         g.setRemoveWhenFarAway(false);
         String nome = NOMES[(indice + r.id.hashCode() & 2147483647) % NOMES.length];
         g.customName(Component.text("⛨ Guarda · " + nome, NamedTextColor.AQUA));
         g.setCustomNameVisible(true);
         if (g.getEquipment() != null) {
            g.getEquipment().setItemInMainHand(new ItemStack(r.nivel >= 4 ? Material.DIAMOND_SWORD : Material.IRON_SWORD));
         }

         this.escalar(g, raca.escala);
      });
   }

   private void criarRei(Dados.Reino r, Location c) {
      c.getWorld().spawn(c.clone().add(0.0, 1.0, 0.0), Villager.class, v -> {
         this.marcar(v, r, "rei", -1);
         v.setProfession(Profession.CLERIC);
         v.setVillagerType(tipo(r.racaNpc));
         v.setVillagerLevel(5);
         v.setRecipes(List.of());
         v.setPersistent(true);
         v.setRemoveWhenFarAway(false);
         v.setAI(false);
         v.setInvulnerable(true);
         v.customName(Component.text("♔ " + this.p.diplomacia.titulo(r) + " de " + r.nome, NamedTextColor.GOLD));
         v.setCustomNameVisible(true);
         this.escalar(v, r.racaNpc.escala);
      });
   }

   private Location localMercador(Dados.Reino r, Location c) {
      if (r.mercadorPos != null && !r.mercadorPos.isBlank()) {
         try {
            String[] parts = r.mercadorPos.split(",");
            if (parts.length >= 3) {
               return new Location(c.getWorld(), Double.parseDouble(parts[0]) + 0.5, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]) + 0.5);
            }
         } catch (RuntimeException var5) {
         }
      }

      Raca raca = this.racaDo(r);
      if (raca == Raca.TRITAO && this.p.rotina != null) {
         Location sub = this.p.rotina.localSubmerso(r, c);
         if (sub != null) {
            return sub;
         }
      }

      Location l = this.seco(c.getWorld(), c.getBlockX() + 2, c.getBlockZ() + 2);
      return l != null ? l : c.clone().add(0.0, 1.0, 0.0);
   }

   private void criarMercador(Dados.Reino r, Location c) {
      Raca raca = this.racaDo(r);
      Location l = this.localMercador(r, c);
      if (l != null && l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
         c.getWorld().spawn(l, Villager.class, v -> {
            this.marcar(v, r, "mercador", 99);
            v.setProfession(Profession.CARTOGRAPHER);
            v.setVillagerType(tipo(raca));
            v.setVillagerLevel(5);
            v.setRecipes(List.of());
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setAI(false);
            v.setInvulnerable(true);
            v.customName(Component.text("⚖ Mercador de " + r.nome, NamedTextColor.GOLD));
            v.setCustomNameVisible(true);
            this.escalar(v, raca.escala);
         });
      }
   }

   public void posicionarMercador(Dados.Reino r, Location l) {
      r.mercadorPos = l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ();
      List<Entity> existentes = this.entidades(r, "mercador");
      Location destino = new Location(l.getWorld(), l.getBlockX() + 0.5, l.getBlockY(), l.getBlockZ() + 0.5, l.getYaw(), 0.0F);
      if (existentes.isEmpty()) {
         this.criarMercador(r, this.centro(r));
      } else {
         for (int i = 1; i < existentes.size(); i++) {
            existentes.get(i).remove();
         }

         Entity mercador = existentes.get(0);
         if (mercador.teleport(destino) && this.racaDo(r) == Raca.TRITAO) {
            mercador.setGravity(true);
         }
      }

      this.p.armazem.salvar();
   }

   public int passear() {
      int movidos = 0;
      if (this.p.rotina != null && this.p.rotina.ativa()) {
         return 0;
      } else {
         for (Dados.Reino r : this.p.armazem.reinos.values()) {
            Location c = this.centro(r);
            if (this.carregado(c) && this.racaDo(r) != Raca.TRITAO && (!HabitatCidadao.temeSol(this.racaDo(r)) || !HabitatCidadao.diaSolar(c.getWorld()))) {
               double raio = Math.max(5.0, r.raio() * 0.6);

               for (Entity e : this.entidades(r, "cidadao")) {
                  Villager v;
                  if (e instanceof Villager
                     && !(v = (Villager)e).isSleeping()
                     && !(this.rnd.nextDouble() > 0.5)
                     && !this.p.construtor.ocupadoEmObra(v.getUniqueId())
                     && !this.p.trabalho.ocupado(v.getUniqueId())
                     && v.getPathfinder().moveTo(this.chao(c, raio), 0.55)) {
                     movidos++;
                  }
               }
            }
         }

         return movidos;
      }
   }

   private static Raca racaDaAldeia(Structure s) {
      if (s == Structure.VILLAGE_TAIGA) {
         return Raca.ANAO;
      } else if (s == Structure.VILLAGE_SAVANNA) {
         return Raca.ORC;
      } else if (s == Structure.VILLAGE_DESERT) {
         return Raca.DRACONIANO;
      } else {
         return s == Structure.VILLAGE_SNOWY ? Raca.ELFO : Raca.HUMANO;
      }
   }

   public void garantirNpcs(World w, Consumer<Dados.Reino> aoCriar) {
      this.proximoNpc(w, this.p.diplomacia.npcs().size(), 0, 0, aoCriar);
   }

   private void proximoNpc(World w, int i, int tentativas, int extra, Consumer<Dados.Reino> aoCriar) {
      int quer = this.p.getConfig().getInt("npc.quantidade", 4);
      if (this.p.diplomacia.npcs().size() < quer && tentativas <= quer * 10) {
         int dist = this.p.getConfig().getInt("npc.distancia", 700);
         Mundo.Personalidade[] ordem = new Mundo.Personalidade[]{
            Mundo.Personalidade.MERCADOR, Mundo.Personalidade.EXPANSIONISTA, Mundo.Personalidade.BARBARO, Mundo.Personalidade.MISTICO
         };
         double ang = (Math.PI * 2) * i / quer + 0.3;
         Location alvo = w.getSpawnLocation().clone().add(Math.cos(ang) * (dist + extra), 0.0, Math.sin(ang) * (dist + extra));
         StructureSearchResult melhor = null;
         Structure tipo = null;

         for (Structure st : ALDEIAS) {
            StructureSearchResult res = w.locateNearestStructure(alvo, st, 12, false);
            if (res != null && (melhor == null || res.getLocation().distanceSquared(alvo) < melhor.getLocation().distanceSquared(alvo))) {
               melhor = res;
               tipo = st;
            }
         }

         if (melhor != null && melhor.getLocation().distance(alvo) > dist * 0.6) {
            melhor = null;
         }

         if (melhor != null) {
            for (Dados.Reino o : this.p.armazem.reinos.values()) {
               if (o.mundo != null && o.mundo.equals(w.getName()) && Math.hypot(o.x - melhor.getLocation().getX(), o.z - melhor.getLocation().getZ()) < 200.0) {
                  melhor = null;
                  break;
               }
            }
         }

         if (melhor == null) {
            tipo = null;
         }

         Location loc = melhor != null ? melhor.getLocation() : this.terraFirme(alvo);

         for (Dados.Reino ox : this.p.armazem.reinos.values()) {
            if (ox.mundo != null && ox.mundo.equals(w.getName()) && Math.hypot(ox.x - loc.getX(), ox.z - loc.getZ()) < 250.0) {
               Bukkit.getScheduler().runTaskLater(this.p, () -> this.proximoNpc(w, i + 1, tentativas + 1, 0, aoCriar), 5L);
               return;
            }
         }

         Structure tipoF = tipo;
         boolean achou = melhor != null;
         w.getChunkAtAsync(loc.getBlockX() >> 4, loc.getBlockZ() >> 4, true)
            .thenAccept(
               ch -> {
                  int bx = -1;
                  int bz = -1;
                  int by = 0;
                  double md = Double.MAX_VALUE;

                  for (int dx = 0; dx < 16; dx++) {
                     for (int dz = 0; dz < 16; dz++) {
                        int x = (ch.getX() << 4) + dx;
                        int z;
                        int yy;
                        Material m = w.getBlockAt(x, yy = w.getHighestBlockYAt(x, z = (ch.getZ() << 4) + dz), z).getType();
                        double d;
                        if (m != Material.WATER
                           && m != Material.LAVA
                           && !m.name().contains("ICE")
                           && !m.name().endsWith("LEAVES")
                           && m != Material.BUBBLE_COLUMN
                           && (d = Math.hypot(x - loc.getX(), z - loc.getZ())) < md) {
                           md = d;
                           bx = x;
                           bz = z;
                           by = yy;
                        }
                     }
                  }

                  if (md == Double.MAX_VALUE) {
                     Bukkit.getScheduler().runTaskLater(this.p, () -> this.proximoNpc(w, i, tentativas + 1, extra + 96, aoCriar), 5L);
                  } else {
                     loc.setX(bx);
                     loc.setZ(bz);
                     Raca raca = this.racaVariada(tipoF == null ? Raca.HUMANO : racaDaAldeia(tipoF));
                     HashSet<Mundo.Personalidade> usadas = new HashSet<>();

                     for (Dados.Reino oxx : this.p.diplomacia.npcs()) {
                        usadas.add(oxx.personalidade);
                     }

                     Mundo.Personalidade pers = ordem[this.p.diplomacia.npcs().size() % ordem.length];

                     for (Mundo.Personalidade cand : ordem) {
                        if (!usadas.contains(cand)) {
                           pers = cand;
                           break;
                        }
                     }

                     Dados.Reino r = this.p.diplomacia.criarNpc(this.p.diplomacia.nomeLivre(i), raca, pers, w.getName(), loc.getBlockX(), by, loc.getBlockZ());
                     r.aldeiaReal = achou;
                     if (!achou) {
                        r.ambienteBase = AmbienteBase.detectar(loc.getBlock().getBiome().getKey().toString());
                        this.p
                           .construtor
                           .construir(r, () -> this.p.getLogger().info("Aldeia de " + r.nome + " construída (" + r.casasConstruidas + " casas)."));
                     }

                     this.p
                        .getLogger()
                        .info(
                           "Reino NPC "
                              + r.nome
                              + " ("
                              + raca.masculino
                              + ", "
                              + r.personalidade.nome
                              + ") em "
                              + r.x
                              + ","
                              + r.y
                              + ","
                              + r.z
                              + (achou ? " - aldeia " + tipoF.getKey().getKey() : " - sem aldeia por perto")
                        );
                     this.p.armazem.salvar();
                     if (aoCriar != null) {
                        aoCriar.accept(r);
                     }

                     Bukkit.getScheduler().runTaskLater(this.p, () -> this.proximoNpc(w, i + 1, tentativas + 1, 0, aoCriar), 20L);
                  }
               }
            )
            .exceptionally(ex -> {
               this.p.getLogger().log(Level.SEVERE, "Falha ao criar reino NPC", ex);
               return null;
            });
      } else {
         if (this.p.diplomacia.npcs().size() < quer) {
            this.p.getLogger().warning("Só foi possível criar " + this.p.diplomacia.npcs().size() + " reinos NPC.");
         }
      }
   }

   private Location terraFirme(Location c) {
      World w = c.getWorld();

      for (int raio = 0; raio <= 640; raio += 32) {
         int passos = raio == 0 ? 1 : Math.max(8, raio / 16);

         for (int k = 0; k < passos; k++) {
            double ang = (Math.PI * 2) * k / passos;
            int x = (int)(c.getX() + Math.cos(ang) * raio);
            int z;
            String b = w.getComputedBiome(x, 64, z = (int)(c.getZ() + Math.sin(ang) * raio)).getKey().getKey();
            if (!b.contains("ocean") && !b.contains("river") && !b.contains("beach") && !b.contains("swamp")) {
               return new Location(w, x, 64.0, z);
            }
         }
      }

      return c;
   }

   private Raca racaVariada(Raca preferida) {
      HashSet<Raca> usadas = new HashSet<>();

      for (Dados.Reino o : this.p.diplomacia.npcs()) {
         usadas.add(o.racaNpc);
      }

      if (!usadas.contains(preferida)) {
         return preferida;
      } else {
         for (Raca r : new Raca[]{Raca.ANAO, Raca.ORC, Raca.ELFO, Raca.GOBLIN, Raca.DRACONIANO, Raca.HUMANO, Raca.TRITAO, Raca.ELFO_SOMBRIO, Raca.MORTO_VIVO}) {
            if (!usadas.contains(r)) {
               return r;
            }
         }

         return preferida;
      }
   }

   public String iniciarRaid(Dados.Reino npc, Dados.Reino alvo) {
      Location c = this.centro(alvo);
      if (!this.carregado(c)) {
         return null;
      } else {
         String id = npc.id + "->" + alvo.id + "@" + System.currentTimeMillis();
         Vida.Raid raid = new Vida.Raid(id, npc.id, alvo.id, System.currentTimeMillis());
         double lim = alvo.raio();
         Location cn = this.centro(npc);
         double ang = cn == null ? this.rnd.nextDouble() * Math.PI * 2.0 : Math.atan2(cn.getZ() - c.getZ(), cn.getX() - c.getX());
         Location borda = c.clone().add(Math.cos(ang) * lim, 0.0, Math.sin(ang) * lim);
         borda.setY(c.getWorld().getHighestBlockYAt(borda) + 1);
         int n = Mundo.tamanhoRaid(npc.nivel);
         long t0 = this.p.armazem.agora();
         boolean portao = this.p.armazem.espioesEm(alvo.id).stream().anyMatch(e -> e.origem.equals(npc.id) && t0 >= e.chegou && !e.duplo);
         if (portao) {
            n += 2;
            alvo.rumor(t0, "Durante a raid, alguém abriu o portão por dentro.");
         }

         for (int k = 0; k < n; k++) {
            Class<? extends Mob> cls = k % 3 == 0 ? Pillager.class : Vindicator.class;
            Mob m = c.getWorld().spawn(borda.clone().add(this.rnd.nextDouble() * 4.0 - 2.0, 0.0, this.rnd.nextDouble() * 4.0 - 2.0), cls, mob -> {
               this.marcar(mob, npc, "raid", -1);
               mob.getPersistentDataContainer().set(this.kRaid, PersistentDataType.STRING, id);
               mob.customName(Component.text("Saqueador de " + npc.nome, NamedTextColor.RED));
               mob.setCustomNameVisible(true);
               mob.setPersistent(true);
               if (mob instanceof Raider rd) {
                  rd.setPatrolLeader(false);
               }
            });
            raid.mobs.add(m.getUniqueId());
            m.getPathfinder().moveTo(c, 1.0);
         }

         this.raids.put(id, raid);
         for (UUID membro : alvo.membros) {
            Player defensor = Bukkit.getPlayer(membro);
            if (defensor != null) {
               this.p.sons.alerta(defensor);
            }
         }

         Bukkit.broadcast(
            Component.text(
               "⚔ Raid! " + n + " saqueadores de " + npc.nome + " atacam " + alvo.nome + "!" + (portao ? " Um traidor abriu o portão por dentro!" : ""),
               NamedTextColor.RED
            )
         );
         return id;
      }
   }

   public void conferirRaids() {
      for (Vida.Raid raid : new ArrayList<>(this.raids.values())) {
         raid.mobs.removeIf(u -> {
            Entity e = Bukkit.getEntity(u);
            return e == null || e.isDead();
         });
         Dados.Reino alvo = this.p.armazem.reinos.get(raid.alvo);
         Dados.Reino npc = this.p.armazem.reinos.get(raid.npc);
         if (alvo == null || npc == null) {
            this.raids.remove(raid.id);
         } else if (raid.mobs.isEmpty()) {
            this.raids.remove(raid.id);
            int premio = 20 * Mundo.tamanhoRaid(npc.nivel);
            alvo.tesouro += premio;
            alvo.raidVencidaEm = this.p.armazem.agora();
            Bukkit.broadcast(Component.text("⛨ " + alvo.nome + " repeliu a raid de " + npc.nome + "! +" + premio + " coroas ao tesouro.", NamedTextColor.GREEN));
         } else if (System.currentTimeMillis() - raid.inicio > this.p.getConfig().getLong("guerra.duracao-raid-segundos", 600L) * 1000L) {
            this.raids.remove(raid.id);
            LinkedHashMap levado = new LinkedHashMap();
            alvo.estoque.replaceAll((k, v) -> {
               int l = v / 10;
               if (l > 0) {
                  levado.put(k, l);
               }

               return v - l;
            });
            alvo.raidPerdidaEm = this.p.armazem.agora();

            for (UUID u2 : raid.mobs) {
               Entity e = Bukkit.getEntity(u2);
               if (e != null) {
                  e.remove();
               }
            }

            Bukkit.broadcast(Component.text("☠ Os saqueadores de " + npc.nome + " fugiram com " + levado + " de " + alvo.nome + ".", NamedTextColor.DARK_RED));
         } else {
            Location c = this.centro(alvo);

            for (UUID u2x : raid.mobs) {
               Entity entity = Bukkit.getEntity(u2x);
               Mob m;
               if (entity instanceof Mob && (m = (Mob)entity).getTarget() == null && c != null) {
                  Player perto = null;
                  double md = 64.0;

                  for (Player pl : c.getWorld().getPlayers()) {
                     if (alvo.membros.contains(pl.getUniqueId()) && pl.getLocation().distance(m.getLocation()) < md) {
                        md = pl.getLocation().distance(m.getLocation());
                        perto = pl;
                     }
                  }

                  if (perto != null) {
                     m.setTarget(perto);
                  } else {
                     m.getPathfinder().moveTo(c, 1.0);
                  }
               }
            }
         }
      }
   }

   public Set<String> reinosComDefensores() {
      HashSet<String> s = new HashSet<>();

      for (Player player : Bukkit.getOnlinePlayers()) {
         Dados.Reino r = this.p.armazem.reinoDe(player.getUniqueId());
         Location c = r == null ? null : this.centro(r);
         if (c != null && c.getWorld().equals(player.getWorld()) && player.getLocation().distance(c) <= r.raio() + 16) {
            s.add(r.id);
         }
      }

      return s;
   }

   // Guardas nao participam da rotina de respiracao dos trabalhadores.
   @EventHandler(ignoreCancelled = true)
   public void protegerGuardaTritao(EntityDamageEvent evento) {
      if (evento.getCause() != EntityDamageEvent.DamageCause.DROWNING
         || !(evento.getEntity() instanceof Mob guarda) || !"guarda".equals(this.papel(guarda))) {
         return;
      }
      String id = this.reinoDe(guarda);
      Dados.Reino reino = id == null ? null : this.p.armazem.reinos.get(id);
      if (reino != null && this.racaDo(reino) == Raca.TRITAO) {
         evento.setCancelled(true);
         guarda.setRemainingAir(guarda.getMaximumAir());
      }
   }

   @EventHandler
   public void interagir(PlayerInteractEntityEvent e) {
      Entity en = e.getRightClicked();
      if (this.papel(en) != null) {
         e.setCancelled(true);
         if (e.getHand() == EquipmentSlot.HAND) {
            this.interagirCom(e.getPlayer(), en);
         }
      }
   }

   public void interagirCom(Player pl, Entity en) {
      String pa = this.papel(en);
      if (pa != null) {
         Dados.Reino r = this.p.armazem.reinos.get(this.reinoDe(en));
         if (r != null) {
            if ("rei".equals(pa)) {
               this.p.menus.abrirDiplomacia(pl, r);
            } else if ("mercador".equals(pa)) {
               if (this.p.mercadorVila != null) {
                  this.p.mercadorVila.abrirLoja(pl, r);
               }
            } else if ("guarda".equals(pa)) {
               String st = this.p.guardas != null ? this.p.guardas.status(en) : "Patrulhando a vila.";
               double hp = en instanceof LivingEntity le ? le.getHealth() : 40.0;
               Component nomeExibir = (Component)(en.customName() != null ? en.customName() : Component.text("Guarda", NamedTextColor.AQUA));
               pl.sendMessage(
                  Component.text("» ", NamedTextColor.AQUA)
                     .append(nomeExibir)
                     .append(Component.text(" de " + r.nome + " (" + (int)Math.ceil(hp / 2.0) + " ❤) — " + st, NamedTextColor.GRAY))
               );
            } else if ("cidadao".equals(pa) && en.customName() != null) {
               if (this.p.eventos != null && this.p.eventos.clicouCidadao(pl, en, r)) {
                  return;
               }

               TextComponent var10001 = Component.text("» ", NamedTextColor.GOLD).append(en.customName());
               String var10004 = this.p.rotina == null ? "Trabalhando para o reino." : this.p.rotina.descricao(en);
               pl.sendMessage(var10001.append(Component.text(" de " + r.nome + " (" + this.racaDo(r).masculino + "). " + var10004, NamedTextColor.GRAY)));
               Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
               boolean olhoTreinado = j != null && (j.classe == Classe.LADINO || j.classe == Classe.ASSASSINO);
               if (olhoTreinado && r.membros.contains(pl.getUniqueId())) {
                  if (this.ehEspiao(en) && this.rnd.nextDouble() < 0.6) {
                     this.p.intrigas.encontrar(pl.getUniqueId(), r);
                     en.setGlowing(true);
                     pl.sendMessage(
                        Component.text(
                           "Seu olho treinado percebeu: esse cidadão é um espião! Decida: /reino espiao prender | expulsar | executar | duplo",
                           NamedTextColor.RED
                        )
                     );
                  } else {
                     pl.sendMessage(Component.text("Você observa com atenção... parece inofensivo.", NamedTextColor.DARK_GRAY));
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void dano(EntityDamageByEntityEvent e) {
      String pa = this.papel(e.getEntity());
      if (pa != null && !"raid".equals(pa)) {
         Dados.Reino dono = this.p.armazem.reinos.get(this.reinoDe(e.getEntity()));
         Player atk = e.getDamager() instanceof Player playerx
            ? playerx
            : (e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player ? player : null);
         if (atk == null) {
            Entity agressor = e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Entity autor ? autor : e.getDamager();
            UUID invocador = Invocacoes.dono(agressor);
            if (invocador != null) {
               atk = Bukkit.getPlayer(invocador);
            }
         }

         if (atk != null) {
            Dados.Reino meu = this.p.armazem.reinoDe(atk.getUniqueId());
            if (dono == null || meu == null || this.p.armazem.relacao(meu.id, dono.id) != Mundo.Relacao.GUERRA) {
               e.setCancelled(true);
            }
         } else {
            Entity agressor = e.getDamager();
            if (agressor instanceof Projectile proj && proj.getShooter() instanceof Entity atirador) {
               agressor = atirador;
            }

            String papelAgressor = this.papel(agressor);
            if (!"raid".equals(papelAgressor)) {
               e.setCancelled(true);
            } else {
               String origem = this.reinoDe(agressor);
               if (dono == null || origem == null || this.p.armazem.relacao(origem, dono.id) != Mundo.Relacao.GUERRA) {
                  e.setCancelled(true);
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void alvo(EntityTargetLivingEntityEvent e) {
      if ("guarda".equals(this.papel(e.getEntity())) && e.getTarget() != null) {
         Dados.Reino dono = this.p.armazem.reinos.get(this.reinoDe(e.getEntity()));
         if (e.getTarget() instanceof Player pl) {
            Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
            if (dono == null || meu == null || this.p.armazem.relacao(meu.id, dono.id) != Mundo.Relacao.GUERRA) {
               e.setCancelled(true);
            }
         } else if (this.papel(e.getTarget()) != null && !"raid".equals(this.papel(e.getTarget()))) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler
   public void transformar(EntityTransformEvent e) {
      if (this.papel(e.getEntity()) != null) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void morte(EntityDeathEvent e) {
      if (this.papel(e.getEntity()) != null && !"raid".equals(this.papel(e.getEntity()))) {
         e.getDrops().clear();
      }
   }

   @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
   public void liberarAposMorte(EntityDeathEvent evento) {
      if ("cidadao".equals(this.papel(evento.getEntity()))) this.liberarMorador(evento.getEntity());
   }

   @EventHandler
   public void reproduzir(EntityBreedEvent e) {
      if (this.papel(e.getMother()) != null || this.papel(e.getFather()) != null) {
         e.setCancelled(true);
      }
   }

   public void limpar() {
      for (Vida.Raid raid : this.raids.values()) {
         for (UUID u : raid.mobs) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) {
               e.remove();
            }
         }
      }

      this.raids.clear();
   }

   public static final class Raid {
      public final String id;
      public final String npc;
      public final String alvo;
      public final long inicio;
      public final Set<UUID> mobs = new HashSet<>();

      Raid(String id, String npc, String alvo, long inicio) {
         this.id = id;
         this.npc = npc;
         this.alvo = alvo;
         this.inicio = inicio;
      }
   }
}
