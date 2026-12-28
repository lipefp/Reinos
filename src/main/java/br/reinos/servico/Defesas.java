package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.dados.ArquivoAtomico;
import br.reinos.modelo.Dados;
import br.reinos.regras.PosicaoBloco;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.joml.Matrix4f;

public final class Defesas implements Listener {
   private final ReinosPlugin p;
   private final File arquivo;
   private final Map<PosicaoBloco, Defesas.Defesa> defesas = new HashMap<>();
   private final Map<PosicaoBloco, BlockDisplay> capas = new HashMap<>();
   private boolean sujo;
   private int passo;

   public Defesas(ReinosPlugin p) {
      this.p = p;
      this.arquivo = new File(p.getDataFolder(), "defesas.yml");
      YamlConfiguration y = YamlConfiguration.loadConfiguration(this.arquivo);

      for (String k : y.getKeys(false)) {
         try {
            ConfigurationSection s = y.getConfigurationSection(k);
            if (s != null) {
               Defesas.Defesa d = new Defesas.Defesa(s.getString("reino"));
               d.camuflagem = s.getString("camuflagem");
               d.armadilha = s.getString("armadilha");
               d.proxima = s.getLong("proxima");
               this.defesas.put(PosicaoBloco.ler(k), d);
            }
         } catch (RuntimeException var7) {
            p.getLogger().warning("Defesa inválida preservada em backup: " + k);
         }
      }
   }

   private static PosicaoBloco pos(Block b) {
      return new PosicaoBloco(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
   }

   private Block bloco(PosicaoBloco b) {
      World w = Bukkit.getWorld(b.mundo());
      return w != null && w.isChunkLoaded(b.x() >> 4, b.z() >> 4) ? w.getBlockAt(b.x(), b.y(), b.z()) : null;
   }

   private Dados.Reino dono(Block b) {
      return this.p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
   }

   private boolean podeInstalar(Player pl, Block b) {
      Dados.Reino r = this.dono(b);
      Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
      return meu != null && r == meu && !this.p.noSpawnProtegido(b.getLocation()) && this.p.aventura.jogando(pl);
   }

   private void retirar(PosicaoBloco pos) {
      this.defesas.remove(pos);
      BlockDisplay capa = this.capas.remove(pos);
      if (capa != null) {
         capa.remove();
      }

      this.sujo = true;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void instalar(PlayerInteractEvent e) {
      if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getHand() == EquipmentSlot.HAND && e.getClickedBlock() != null) {
         Player pl = e.getPlayer();
         String id = this.p.itensSistemas.id(e.getItem());
         if (id != null && (id.equals("lente_camuflagem") || id.startsWith("armadilha_"))) {
            e.setCancelled(true);
            Block b = e.getClickedBlock();
            if (this.podeInstalar(pl, b) && !b.getType().isAir() && !b.isLiquid()) {
               Dados.Reino r = this.dono(b);
               PosicaoBloco chave = pos(b);
               if (!this.defesas.containsKey(chave)
                  && this.defesas.values().stream().filter(dx -> Objects.equals(dx.reino, r.id)).count()
                     >= Math.max(1, this.p.getConfig().getInt("defesas.maximo-por-reino", 64))) {
                  pl.sendMessage("Limite de defesas/camuflagens do reino atingido.");
               } else {
                  Defesas.Defesa d = this.defesas.getOrDefault(chave, new Defesas.Defesa(r.id));
                  if (id.equals("lente_camuflagem")) {
                     ItemStack off = pl.getInventory().getItemInOffHand();
                     if (!off.getType().isOccluding() || !off.getType().isSolid() || !off.getType().isBlock() || this.p.itensSistemas.id(off) != null) {
                        pl.sendMessage("Segure um bloco sólido e opaco na mão secundária, como pedra ou tábuas.");
                        return;
                     }

                     d.camuflagem = off.getType().createBlockData().getAsString();
                     off.subtract(1);
                     pl.getInventory().setItemInOffHand(off);
                     BlockDisplay anterior = this.capas.remove(chave);
                     if (anterior != null) {
                        anterior.remove();
                     }

                     pl.sendMessage("Camuflagem aplicada. O bloco real e seu conteúdo foram preservados. /reino camuflagem remover");
                  } else {
                     if (!b.getType().isSolid() || !b.getRelative(BlockFace.UP).isPassable()) {
                        pl.sendMessage("A armadilha precisa de piso sólido com espaço acima.");
                        return;
                     }

                     if (d.armadilha != null) {
                        pl.sendMessage("Este piso já tem uma armadilha. Use /reino defesas remover mirando nele.");
                        return;
                     }

                     d.armadilha = id;
                     ItemStack usado = pl.getInventory().getItemInMainHand();
                     usado.subtract(1);
                     pl.getInventory().setItemInMainHand(usado);
                     pl.sendMessage("Defesa armada. Não atinge moradores/aliados; jogadores neutros estão protegidos pelas regras de guerra. /reino defesas");
                  }

                  this.defesas.put(chave, d);
                  this.sujo = true;
                  this.salvar();
               }
            } else {
               pl.sendMessage("Instale num bloco do seu próprio reino, fora do spawn.");
            }
         }
      }
   }

   private boolean inimigo(Defesas.Defesa d, LivingEntity alvo) {
      Dados.Reino r = this.p.armazem.reinos.get(d.reino);
      if (r == null || !alvo.isValid() || alvo.isDead() || alvo.isInvulnerable() || alvo instanceof Mannequin || alvo instanceof ArmorStand) {
         return false;
      } else if (alvo instanceof Player pl) {
         return pl.getGameMode() != GameMode.CREATIVE && pl.getGameMode() != GameMode.SPECTATOR && !this.p.reinos.temAcesso(pl.getUniqueId(), r)
            ? this.p.combate.entreReinos(r, this.p.armazem.reinoDe(pl.getUniqueId()))
            : false;
      } else {
         UUID invocador = Invocacoes.dono(alvo);
         if (invocador != null) {
            return this.p.combate.entreReinos(r, this.p.armazem.reinoDe(invocador));
         } else if (alvo instanceof Tameable t && t.getOwner() != null) {
            return this.p.combate.entreReinos(r, this.p.armazem.reinoDe(t.getOwner().getUniqueId()));
         } else {
            String reino = this.p.vida.reinoDe(alvo);
            return reino != null
               ? this.p.combate.entreReinos(r, this.p.armazem.reinos.get(reino))
               : alvo instanceof Enemy && this.p.getConfig().getBoolean("defesas.contra-monstros", true);
         }
      }
   }

   public void tique() {
      this.passo++;
      long agora = System.currentTimeMillis();

      label104:
      for (Entry<PosicaoBloco, Defesas.Defesa> entrada : new ArrayList<>(this.defesas.entrySet())) {
         PosicaoBloco pos = entrada.getKey();
         Defesas.Defesa d = entrada.getValue();
         Block b = this.bloco(pos);
         BlockDisplay capa = this.capas.get(pos);
         if (b == null) {
            if (capa != null) {
               capa.remove();
               this.capas.remove(pos);
            }
         } else if (!b.getType().isAir() && !b.isLiquid() && Objects.equals(d.reino, this.dono(b) == null ? null : this.dono(b).id)) {
            if (d.camuflagem != null && (capa == null || !capa.isValid())) {
               try {
                  BlockData aparencia = Bukkit.createBlockData(d.camuflagem);
                  BlockDisplay visual = b.getWorld().spawn(b.getLocation(), BlockDisplay.class, v -> {
                     v.setBlock(aparencia);
                     v.setPersistent(false);
                     v.setInvulnerable(true);
                     v.setViewRange(0.75F);
                     v.setTransformationMatrix(new Matrix4f().translate(-0.001F, -0.001F, -0.001F).scale(1.002F));
                  });
                  this.capas.put(pos, visual);
               } catch (IllegalArgumentException var18) {
                  d.camuflagem = null;
                  this.sujo = true;
               }
            }

            if (d.armadilha != null && d.proxima <= agora) {
               for (Entity en : b.getWorld().getNearbyEntities(b.getLocation().add(0.5, 1.0, 0.5), 0.85, 0.7, 0.85)) {
                  if (en instanceof LivingEntity alvo && this.inimigo(d, alvo)) {
                     d.proxima = agora + 10000L;
                     this.sujo = true;
                     String var12 = d.armadilha;
                     switch (var12) {
                        case "armadilha_laco":
                           alvo.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 8));
                           b.getWorld().playSound(b.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1.0F, 0.7F);
                           continue label104;
                        case "armadilha_estacas":
                           alvo.damage(4.0);
                           b.getWorld().playSound(b.getLocation(), Sound.BLOCK_POINTED_DRIPSTONE_HIT, 1.0F, 0.8F);
                           continue label104;
                        case "armadilha_alarme":
                           Dados.Reino reino = this.p.armazem.reinos.get(d.reino);
                           if (reino != null) {
                              for (UUID id : reino.membros) {
                                 Player membro = Bukkit.getPlayer(id);
                                 if (membro != null) {
                                    membro.sendMessage(
                                       Component.text("⚠ Alarme: invasor em " + b.getX() + ", " + b.getY() + ", " + b.getZ(), NamedTextColor.RED)
                                    );
                                    if (!this.p.sons.alerta(membro)) {
                                       membro.playSound(membro.getLocation(), Sound.BLOCK_BELL_USE, 1.0F, 1.0F);
                                    }
                                 }
                              }
                           }
                        default:
                           continue label104;
                     }
                  }
               }
            }
         } else {
            this.retirar(pos);
         }
      }

      if (this.sujo && this.passo % 6 == 0) {
         this.salvar();
      }
   }

   public void comando(Player pl, String modo, String acao) {
      Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
      if (r == null) {
         pl.sendMessage("Você não tem reino.");
      } else if ("remover".equalsIgnoreCase(acao)) {
         Block b = pl.getTargetBlockExact(5);
         if (b != null && this.podeInstalar(pl, b)) {
            PosicaoBloco pos = pos(b);
            Defesas.Defesa d = this.defesas.get(pos);
            if (d != null) {
               if ("camuflagem".equals(modo)) {
                  d.camuflagem = null;
                  BlockDisplay capa = this.capas.remove(pos);
                  if (capa != null) {
                     capa.remove();
                  }
               } else if (d.armadilha != null) {
                  ItensSistemas.entregar(pl, this.p.itensSistemas.criar(d.armadilha));
                  d.armadilha = null;
               }

               if (d.armadilha == null && d.camuflagem == null) {
                  this.retirar(pos);
               }

               this.sujo = true;
               this.salvar();
               pl.sendMessage("Removido sem alterar o bloco original.");
            }
         }
      } else {
         pl.sendMessage(
            "Defesas de "
               + r.nome
               + ": "
               + this.defesas.values().stream().filter(d -> Objects.equals(d.reino, r.id) && d.armadilha != null).count()
               + " armadilhas; "
               + this.defesas.values().stream().filter(d -> Objects.equals(d.reino, r.id) && d.camuflagem != null).count()
               + " camuflagens. Recarga: 10s por armadilha."
         );

         for (Entry<PosicaoBloco, Defesas.Defesa> entrada : this.defesas.entrySet()) {
            if (Objects.equals(entrada.getValue().reino, r.id)) {
               Block b = this.bloco(entrada.getKey());
               if (b != null && pl.getWorld().equals(b.getWorld()) && pl.getLocation().distanceSquared(b.getLocation()) < 2304.0) {
                  pl.spawnParticle(Particle.END_ROD, b.getLocation().add(0.5, 1.1, 0.5), 3, 0.2, 0.1, 0.2);
                  pl.sendMessage(b.getX() + "," + b.getY() + "," + b.getZ() + ": " + Objects.toString(entrada.getValue().armadilha, "camuflagem"));
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void quebrar(BlockBreakEvent e) {
      PosicaoBloco pos = pos(e.getBlock());
      Defesas.Defesa d = this.defesas.get(pos);
      if (d != null) {
         if (d.armadilha != null) {
            ItensSistemas.entregar(e.getPlayer(), this.p.itensSistemas.criar(d.armadilha));
         }

         this.retirar(pos);
         this.salvar();
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void explosao(EntityExplodeEvent e) {
      e.blockList().forEach(b -> {
         if (this.defesas.containsKey(pos(b))) {
            this.retirar(pos(b));
         }
      });
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void explosao(BlockExplodeEvent e) {
      e.blockList().forEach(b -> {
         if (this.defesas.containsKey(pos(b))) {
            this.retirar(pos(b));
         }
      });
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void pistao(BlockPistonExtendEvent e) {
      if (e.getBlocks().stream().anyMatch(b -> this.defesas.containsKey(pos(b)))) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void pistao(BlockPistonRetractEvent e) {
      if (e.getBlocks().stream().anyMatch(b -> this.defesas.containsKey(pos(b)))) {
         e.setCancelled(true);
      }
   }

   public void salvar() {
      if (this.sujo) {
         YamlConfiguration y = new YamlConfiguration();
         this.defesas.forEach((pos, d) -> {
            String k = pos.chave() + ".";
            y.set(k + "reino", d.reino);
            y.set(k + "camuflagem", d.camuflagem);
            y.set(k + "armadilha", d.armadilha);
            y.set(k + "proxima", d.proxima);
         });

         try {
            ArquivoAtomico.salvar(y, this.arquivo);
            this.sujo = false;
         } catch (IOException var3) {
            this.p.getLogger().severe("Falha ao salvar defesas: " + var3.getMessage());
         }
      }
   }

   public void desligar() {
      this.salvar();
      this.capas.values().forEach(Entity::remove);
      this.capas.clear();
   }

   private static final class Defesa {
      final String reino;
      String camuflagem;
      String armadilha;
      long proxima;

      Defesa(String reino) {
         this.reino = reino;
      }
   }
}
