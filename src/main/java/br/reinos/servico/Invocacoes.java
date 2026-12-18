package br.reinos.servico;
import br.reinos.ReinosPlugin;
import com.google.gson.*;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Matrix4f;

/** Mob real e hitbox preservados; pele/modelo exclusivo em partes, sem remover o ator dos clientes. */
public final class Invocacoes implements Listener {
    public static final NamespacedKey DONO=Objects.requireNonNull(NamespacedKey.fromString("reinos:invocado_dono"));
    private record Parte(ItemDisplay visual,JsonObject dados){}
    private static final class Invocado {
        final Mob mob;final UUID dono;final long ate;final List<Parte> partes=new ArrayList<>();
        Location anterior;double fase;
        Invocado(Mob mob,UUID dono,long ate){this.mob=mob;this.dono=dono;this.ate=ate;anterior=mob.getLocation();}
    }
    private final ReinosPlugin p;private final JsonObject modelos;private final Map<UUID,Invocado> vivos=new HashMap<>();private int tique;
    public Invocacoes(ReinosPlugin p){
        this.p=p;
        try(var in=new InputStreamReader(Objects.requireNonNull(p.getResource("invocacoes.json")),StandardCharsets.UTF_8)){modelos=JsonParser.parseReader(in).getAsJsonObject();}
        catch(Exception e){throw new IllegalStateException("Modelos de invocação inválidos",e);}
    }
    public static boolean invocado(Entity e){return e.getPersistentDataContainer().has(DONO,PersistentDataType.STRING);}
    public static UUID dono(Entity e){String id=e.getPersistentDataContainer().get(DONO,PersistentDataType.STRING);try{return id==null?null:UUID.fromString(id);}catch(IllegalArgumentException ex){return null;}}
    public void registrar(Mob mob,Player dono,int ticks){
        remover(mob.getUniqueId(),false);
        mob.getPersistentDataContainer().set(DONO,PersistentDataType.STRING,dono.getUniqueId().toString());
        mob.setPersistent(false);mob.setRemoveWhenFarAway(false);mob.setCanPickupItems(false);
        mob.customName(Component.text("✦ "+mob.getType().name().toLowerCase(Locale.ROOT)+" · "+dono.getName(),NamedTextColor.AQUA));mob.setCustomNameVisible(true);
        Invocado i=new Invocado(mob,dono.getUniqueId(),System.currentTimeMillis()+Math.max(20,ticks)*50L);vivos.put(mob.getUniqueId(),i);
        JsonArray partes=modelos.getAsJsonArray(mob.getType().name());
        if(partes==null)throw new IllegalArgumentException("Invocação sem visual: "+mob.getType());
        mob.setInvisible(true);
        for(JsonElement el:partes){JsonObject d=el.getAsJsonObject();ItemStack item=new ItemStack(Material.PAPER);item.setData(DataComponentTypes.ITEM_MODEL,Key.key("reinos",d.get("modelo").getAsString()));
            Location l=mob.getLocation();l.setYaw(0);l.setPitch(0);
            ItemDisplay visual=mob.getWorld().spawn(l,ItemDisplay.class,v->{v.setItemStack(item);v.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);v.setPersistent(false);v.setInvulnerable(true);v.setTeleportDuration(2);v.setInterpolationDuration(2);v.setViewRange(.75f);});
            i.partes.add(new Parte(visual,d));
        }
        if(mob.getEquipment()!=null){mob.getEquipment().setHelmetDropChance(0);mob.getEquipment().setItemInMainHandDropChance(0);mob.getEquipment().setItemInOffHandDropChance(0);}
    }
    public void tique(){
        tique+=2;
        for(Invocado i:new ArrayList<>(vivos.values())){
            Player dono=Bukkit.getPlayer(i.dono);
            if(!i.mob.isValid()||i.mob.isDead()||dono==null||dono.isDead()||!dono.getWorld().equals(i.mob.getWorld())||System.currentTimeMillis()>=i.ate){remover(i.mob.getUniqueId(),true);continue;}
            Mob m=i.mob;Location l=m.getLocation();double distancia=l.distance(i.anterior);i.anterior=l.clone();i.fase+=Math.min(.4,distancia)*3;
            for(Parte parte:i.partes){if(!parte.visual.isValid()){remover(m.getUniqueId(),true);break;}
                JsonObject d=parte.dados;JsonArray xyz=d.getAsJsonArray("centro");String papel=d.get("papel").getAsString();
                float oscilacao=(float)(Math.sin(i.fase+(papel.contains("_d")?Math.PI:0))*.55*Math.min(1,distancia*8));
                Matrix4f matriz=new Matrix4f().rotateY((float)Math.toRadians(-m.getBodyYaw())).translate(xyz.get(0).getAsFloat(),xyz.get(1).getAsFloat(),xyz.get(2).getAsFloat());
                if(papel.startsWith("perna")||papel.startsWith("braco"))matriz.rotateX(oscilacao);
                if(papel.startsWith("asa"))matriz.rotateZ((float)Math.sin(tique*.5)*.6f*(papel.endsWith("d")?-1:1));
                if(papel.equals("cabeca"))matriz.rotateY((float)Math.toRadians(m.getBodyYaw()-l.getYaw())).rotateX((float)Math.toRadians(l.getPitch()));
                Location pos=l.clone();pos.setYaw(0);pos.setPitch(0);parte.visual.teleport(pos);parte.visual.setInterpolationDelay(0);parte.visual.setTransformationMatrix(matriz);
            }
            if(tique%20!=0||m instanceof Horse&&m.isInsideVehicle()||!m.getPassengers().isEmpty())continue;
            LivingEntity atual=m.getTarget();if(atual!=null&&(!p.combate.pode(dono,atual)||!m.hasLineOfSight(atual)))m.setTarget(null);
            if(m.getTarget()==null){
                LivingEntity alvo=m.getNearbyEntities(12,6,12).stream().filter(e->e instanceof LivingEntity le&&(e instanceof Enemy||e instanceof Player)&&p.combate.pode(dono,le)&&m.hasLineOfSight(e)).map(e->(LivingEntity)e).min(Comparator.comparingDouble(e->e.getLocation().distanceSquared(l))).orElse(null);
                if(alvo!=null)m.setTarget(alvo);
                else if(l.distanceSquared(dono.getLocation())>16)m.getPathfinder().moveTo(dono.getLocation(),1.1);
            }
        }
    }
    private void remover(UUID id,boolean mob){Invocado i=vivos.remove(id);if(i==null)return;i.partes.forEach(v->v.visual.remove());if(mob&&i.mob.isValid())i.mob.remove();}
    public void limpar(){for(UUID id:new ArrayList<>(vivos.keySet()))remover(id,true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void alvo(EntityTargetLivingEntityEvent e){UUID id=dono(e.getEntity());if(id==null||e.getTarget()==null)return;Player pl=Bukkit.getPlayer(id);if(pl==null||!p.combate.pode(pl,e.getTarget()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void dano(EntityDamageByEntityEvent e){Entity origem=e.getDamager() instanceof Projectile pr&&pr.getShooter() instanceof Entity at?at:e.getDamager();UUID id=dono(origem);if(id==null||!(e.getEntity() instanceof LivingEntity alvo))return;Player pl=Bukkit.getPlayer(id);if(pl==null||!p.combate.pode(pl,alvo))e.setCancelled(true);}
    @EventHandler public void morreu(EntityDeathEvent e){if(invocado(e.getEntity())){e.getDrops().clear();e.setDroppedExp(0);remover(e.getEntity().getUniqueId(),false);}}
    @EventHandler public void saiu(PlayerQuitEvent e){for(Invocado i:new ArrayList<>(vivos.values()))if(i.dono.equals(e.getPlayer().getUniqueId()))remover(i.mob.getUniqueId(),true);}
}
