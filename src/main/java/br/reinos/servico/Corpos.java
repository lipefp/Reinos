/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.profile.PlayerTextures;

public final class Corpos
implements Listener {
    private final ReinosPlugin p;
    public final NamespacedKey kCorpo;
    public final NamespacedKey kDono;
    public final NamespacedKey kSkin;
    private final Map<UUID, UUID> pares = new HashMap<UUID, UUID>();
    private final Map<UUID, UUID> donos = new HashMap<UUID, UUID>();

    public Corpos(ReinosPlugin p) {
        this.p = p;
        this.kCorpo = new NamespacedKey(p, "corpo");
        this.kDono = new NamespacedKey(p, "dono");
        this.kSkin = new NamespacedKey(p, "skin");
    }

    public boolean ativo() {
        return this.p.getConfig().getBoolean("cidadaos.corpo-da-raca", true);
    }

    public static String skinCidadao(Raca r, boolean mulher, int variacao) {
        return "reinos_" + r.chave() + "_" + (mulher ? "f" : "m") + "_v0" + (1 + Math.floorMod(variacao, 4));
    }

    public static ResolvableProfile perfil(String skin, boolean slim) {
        return (ResolvableProfile)ResolvableProfile.resolvableProfile().skinPatch(b -> b.body(Key.key("reinos", "entity/raca/" + skin)).model(slim ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC)).build();
    }

    public UUID corpoDe(Entity aldeao) {
        return this.pares.get(aldeao.getUniqueId());
    }

    public Entity donoDe(Entity corpo) {
        UUID u = this.donos.get(corpo.getUniqueId());
        return u == null ? null : Bukkit.getEntity(u);
    }

    public void vestir(Mob aldeao, Dados.Reino r, String papel, int indice) {
        if (!this.ativo()) {
            return;
        }
        UUID atual = this.pares.get(aldeao.getUniqueId());
        if (atual != null && Bukkit.getEntity(atual) != null) {
            return;
        }
        Raca raca = r.npc ? r.racaNpc : this.p.vida.racaDo(r);
        PersistentDataContainer pdc = aldeao.getPersistentDataContainer();
        String skin = pdc.get(this.kSkin, PersistentDataType.STRING);
        if (skin == null) {
            skin = "rei".equals(papel) ? "reinos_rei_" + raca.chave() : Corpos.skinCidadao(raca, indice % 2 == 1, indice / 2 + Math.floorMod(r.id.hashCode(), 4));
            pdc.set(this.kSkin, PersistentDataType.STRING, skin);
        }
        boolean slim = ((String)skin).contains("_f_");
        String sk = skin;
        Location l = aldeao.getLocation();
        Mannequin m = aldeao.getWorld().spawn(l, Mannequin.class, mm -> {
            String acessorio;
            mm.setProfile(Corpos.perfil(sk, slim));
            mm.setPersistent(false);
            mm.setImmovable(true);
            mm.setGravity(false);
            mm.setSilent(true);
            mm.setCollidable(false);
            mm.setInvulnerable(false);
            mm.customName(aldeao.customName());
            mm.setCustomNameVisible(true);
            mm.setDescription(Component.empty());
            mm.getPersistentDataContainer().set(this.kDono, PersistentDataType.STRING, aldeao.getUniqueId().toString());
            this.p.vida.escalar((LivingEntity)mm, raca.escala);
            String string = acessorio = "rei".equals(papel) ? "coroa_real" : raca.acessorio;
            if (acessorio != null) {
                mm.getEquipment().setHelmet(this.p.racas.itemAcessorio(acessorio));
            } else if ("guarda".equals(papel)) {
                mm.getEquipment().setHelmet(new ItemStack(r.nivel >= 4 ? org.bukkit.Material.DIAMOND_HELMET : org.bukkit.Material.IRON_HELMET));
            }
            if ("guarda".equals(papel)) {
                boolean elite = r.nivel >= 4;
                mm.getEquipment().setChestplate(new ItemStack(elite ? org.bukkit.Material.DIAMOND_CHESTPLATE : org.bukkit.Material.IRON_CHESTPLATE));
                mm.getEquipment().setLeggings(new ItemStack(elite ? org.bukkit.Material.DIAMOND_LEGGINGS : org.bukkit.Material.IRON_LEGGINGS));
                mm.getEquipment().setBoots(new ItemStack(elite ? org.bukkit.Material.DIAMOND_BOOTS : org.bukkit.Material.IRON_BOOTS));
                mm.getEquipment().setItemInOffHand(new ItemStack(org.bukkit.Material.SHIELD));
            }
        });
        aldeao.setInvisible(true);
        aldeao.setSilent(true);
        aldeao.setCustomNameVisible(false);
        this.pares.put(aldeao.getUniqueId(), m.getUniqueId());
        this.donos.put(m.getUniqueId(), aldeao.getUniqueId());
        pdc.set(this.kCorpo, PersistentDataType.STRING, m.getUniqueId().toString());
    }

    public void tique() {
        Iterator<Map.Entry<UUID, UUID>> it = this.pares.entrySet().iterator();
        while (it.hasNext()) {
            ItemStack atualMao;
            ItemStack mao;
            Villager v;
            Location lc;
            Object la;
            Map.Entry<UUID, UUID> par = it.next();
            Entity a = Bukkit.getEntity(par.getKey());
            Entity c = Bukkit.getEntity(par.getValue());
            if (a == null || !a.isValid() || c == null || !c.isValid()) {
                if (c != null) {
                    c.remove();
                }
                if (a instanceof LivingEntity) {
                    la = (LivingEntity)a;
                    if (a.isValid()) {
                        ((LivingEntity)la).setInvisible(false);
                        ((LivingEntity)la).setCustomNameVisible(true);
                    }
                }
                this.donos.remove(par.getValue());
                it.remove();
                continue;
            }
            la = a.getLocation();
            lc = c.getLocation();
            if (!((Location)la).getWorld().equals(lc.getWorld()) || ((Location)la).distanceSquared(lc) > 4.0) {
                c.teleport((Location)la);   // salto grande (teleporte do aldeão, outro mundo): vai direto
            } else if (((Location)la).distanceSquared(lc) > 0.0004) {
                // segue o aldeão com suavização: metade do caminho por tick quando está perto, tudo quando ficou para trás
                Location alvo = (Location)la;
                double d2 = alvo.distanceSquared(lc);
                double k = d2 < 0.04 ? 0.5 : (d2 < 0.36 ? 0.75 : 1.0);
                Location nova = lc.clone().add(alvo.clone().subtract(lc).toVector().multiply(k));
                nova.setYaw(lc.getYaw());
                nova.setPitch(lc.getPitch());
                c.teleport(nova);
            }
            if (!(a instanceof LivingEntity)) continue;
            LivingEntity viva = (LivingEntity)a;
            if (!(c instanceof Mannequin)) continue;
            Mannequin m = (Mannequin)c;
            // gira aos poucos (no máximo 30° por tick) em vez de estalar a cabeça
            float yaw = Corpos.aproximar(lc.getYaw(), ((Location)la).getYaw(), 30.0f);
            float pitch = Corpos.aproximar(lc.getPitch(), ((Location)la).getPitch(), 15.0f);
            if (Math.abs(yaw - lc.getYaw()) > 0.5f || Math.abs(pitch - lc.getPitch()) > 0.5f) m.setRotation(yaw, pitch);
            m.setBodyYaw(Corpos.aproximar(m.getBodyYaw(), viva.getBodyYaw(), 20.0f));
            boolean dorme = a instanceof Villager && (v = (Villager)a).isSleeping();
            m.setFireTicks(a.getFireTicks());
            boolean nada = !dorme && this.p.rotina != null && this.p.rotina.nadando(a);
            Pose pose = dorme ? Pose.SLEEPING : (nada ? Pose.SWIMMING : Pose.STANDING);
            if (m.getPose() != pose) {
                m.setPose(pose, true);
            }
            if (!Objects.equals((mao = viva.getEquipment() == null ? null : viva.getEquipment().getItemInMainHand()) == null || mao.isEmpty() ? null : mao.getType(), (atualMao = m.getEquipment().getItemInMainHand()).isEmpty() ? null : atualMao.getType())) {
                m.getEquipment().setItemInMainHand(mao == null ? null : mao.clone());
            }
            if (!Objects.equals(a.customName(), c.customName())) {
                c.customName(a.customName());
            }
            c.setGlowing(a.isGlowing());
        }
    }

    static float aproximar(float de, float para, float passo) {
        float d = ((para - de) % 360.0f + 540.0f) % 360.0f - 180.0f;
        if (Math.abs(d) <= passo) return para;
        return de + Math.signum(d) * passo;
    }

    public void balancar(Entity aldeao) {
        Entity entity;
        UUID u = this.pares.get(aldeao.getUniqueId());
        if (u != null && (entity = Bukkit.getEntity(u)) instanceof LivingEntity) {
            LivingEntity le = (LivingEntity)entity;
            le.swingMainHand();
        }
    }

    public void removerTodos() {
        Entity e;
        for (UUID u : this.pares.values()) {
            e = Bukkit.getEntity(u);
            if (e == null) continue;
            e.remove();
        }
        for (UUID u : this.pares.keySet()) {
            e = Bukkit.getEntity(u);
            if (!(e instanceof LivingEntity)) continue;
            LivingEntity le = (LivingEntity)e;
            le.setInvisible(false);
            le.setCustomNameVisible(true);
        }
        this.pares.clear();
        this.donos.clear();
    }

    public int quantos() {
        return this.pares.size();
    }

    @EventHandler
    public void clique(PlayerInteractEntityEvent e) {
        Entity dono = this.donoDe(e.getRightClicked());
        if (dono == null) {
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) {
            return;   // o evento vem uma vez por mão: responde só à principal
        }
        this.p.vida.interagirCom(e.getPlayer(), dono);
    }

    @EventHandler
    public void cliqueAt(PlayerInteractAtEntityEvent e) {
        if (this.donoDe(e.getRightClicked()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void dano(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Mannequin)) {
            return;
        }
        Entity dono = this.donoDe(e.getEntity());
        if (dono == null) {
            return;
        }
        e.setCancelled(true);
        if (dono instanceof LivingEntity) {
            LivingEntity le = (LivingEntity)dono;
            if (e instanceof EntityDamageByEntityEvent) {
                EntityDamageByEntityEvent ed = (EntityDamageByEntityEvent)e;
                le.damage(e.getDamage(), ed.getDamager());
            }
        }
    }
}

