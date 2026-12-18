package br.reinos.servico;
import br.reinos.ReinosPlugin;
import br.reinos.modelo.Raca;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.persistence.PersistentDataType;

/** Forma de morcego: ações normais, vida reduzida e consumo de sangue maior durante o dia. */
public final class FormaMorcego implements Listener {
    private static final float VELOCIDADE_MORCEGO = 0.095f;
    private static final double REDUCAO_VIDA_MORCEGO = -12.0; // cai de 10 corações (20 HP) para 4 corações (8 HP)

    private record Estado(boolean voo,boolean voando,float velocidade,boolean invisivel,double vidaOrig,double vidaMorcego,Bat corpo){}
    private final ReinosPlugin p;private final NamespacedKey chave, chaveVida;private final Map<UUID,Estado> ativos=new HashMap<>();
    public FormaMorcego(ReinosPlugin p){this.p=p;chave=new NamespacedKey(p,"morcego_estado");chaveVida=new NamespacedKey(p,"morcego_vida");}
    public boolean ativa(Player pl){return ativos.containsKey(pl.getUniqueId());}
    public void encerrarSeAtivo(Player pl){if(ativa(pl))encerrar(pl);}
    private boolean permitido(Player pl){var j=p.armazem.jogadores.get(pl.getUniqueId());return j!=null&&j.raca==Raca.VAMPIRO&&p.aventura.jogando(pl)&&p.sangue!=null&&p.sangue.nivel(pl)>0&&!pl.isDead()&&!pl.isInsideVehicle();}
    private boolean criativo(Player pl){return pl.getGameMode()==GameMode.CREATIVE||pl.getGameMode()==GameMode.SPECTATOR;}
    private void aplicarVidaMorcego(Player pl){
        AttributeInstance at=pl.getAttribute(Attribute.MAX_HEALTH);
        if(at==null)return;
        at.getModifiers().stream().filter(m->m.getKey().equals(chaveVida)).toList().forEach(at::removeModifier);
        double maxAtual=at.getValue();
        double delta=Math.max(REDUCAO_VIDA_MORCEGO, 4.0-maxAtual);
        if(delta<0)at.addModifier(new AttributeModifier(chaveVida,delta,AttributeModifier.Operation.ADD_NUMBER));
        double novoMax=at.getValue();
        if(pl.getHealth()>novoMax)pl.setHealth(novoMax);
    }
    private void removerVidaMorcego(Player pl){
        AttributeInstance at=pl.getAttribute(Attribute.MAX_HEALTH);
        if(at==null)return;
        at.getModifiers().stream().filter(m->m.getKey().equals(chaveVida)).toList().forEach(at::removeModifier);
    }
    public void alternar(Player pl){
        if(ativa(pl)){encerrar(pl);return;}if(!permitido(pl)){pl.sendMessage("Morcego: precisa de sangue, estar fora do Salão e sem montaria.");return;}
        boolean vooOrig=criativo(pl)&&pl.getAllowFlight();
        double vidaOrig=pl.getHealth();
        pl.getPersistentDataContainer().set(chave,PersistentDataType.STRING,vooOrig+";"+pl.isFlying()+";"+pl.getFlySpeed()+";"+pl.isInvisible()+";"+vidaOrig);
        Bat bat=pl.getWorld().spawn(pl.getLocation().add(0,.8,0),Bat.class,b->{b.setAI(false);b.setGravity(false);b.setInvulnerable(false);b.setPersistent(false);b.setSilent(true);b.setAwake(true);b.getPersistentDataContainer().set(chave,PersistentDataType.STRING,"corpo");});
        aplicarVidaMorcego(pl);
        double vidaMorcego=pl.getHealth();
        ativos.put(pl.getUniqueId(),new Estado(vooOrig,pl.isFlying(),pl.getFlySpeed(),pl.isInvisible(),vidaOrig,vidaMorcego,bat));
        pl.setInvisible(true);pl.setAllowFlight(true);pl.setFlySpeed(VELOCIDADE_MORCEGO);pl.setFlying(true);for(Player o:Bukkit.getOnlinePlayers())if(o!=pl)o.hidePlayer(p,pl);
        pl.sendMessage("Forma de morcego (mais rápido, 4 corações). Pule 2x de novo ou use /poder morcego para voltar.");
    }
    public void encerrar(Player pl){
        Estado e=ativos.remove(pl.getUniqueId());
        if(e!=null){
            double danoSofrido=Math.max(0.0, e.vidaMorcego()-pl.getHealth());
            e.corpo().remove();
            restaurar(pl,e.voo(),e.voando(),e.velocidade(),e.invisivel(),e.vidaOrig()-danoSofrido);
        }else {
            removerVidaMorcego(pl);
            String texto=pl.getPersistentDataContainer().get(chave,PersistentDataType.STRING);
            if(texto!=null){String[] a=texto.split(";");if(a.length>=4)try{double vOrig=a.length>=5?Double.parseDouble(a[4]):-1;restaurar(pl,Boolean.parseBoolean(a[0]),Boolean.parseBoolean(a[1]),Float.parseFloat(a[2]),Boolean.parseBoolean(a[3]),vOrig);}catch(NumberFormatException ex){p.getLogger().warning("Estado antigo de voo inválido para "+pl.getName());}}
        }
        pl.getPersistentDataContainer().remove(chave);for(Player o:Bukkit.getOnlinePlayers())o.showPlayer(p,pl);
    }
    private void restaurar(Player pl,boolean voo,boolean voando,float velocidade,boolean invisivel,double vidaRestaurar){
        removerVidaMorcego(pl);
        if(!pl.isDead()&&vidaRestaurar>0){
            AttributeInstance at=pl.getAttribute(Attribute.MAX_HEALTH);
            double max=at==null?20.0:at.getValue();
            pl.setHealth(Math.max(1.0,Math.min(max,vidaRestaurar)));
        }
        pl.setInvisible(invisivel);pl.setFlySpeed(Math.max(-1,Math.min(1,velocidade)));
        if(!criativo(pl)){pl.setFlying(false);pl.setAllowFlight(permitido(pl));}
        if(!pl.isOnGround())pl.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING,100,0));
    }
    public void tique(){
        for(Player pl:Bukkit.getOnlinePlayers()){
            if(criativo(pl)||ativa(pl))continue;
            var j=p.armazem.jogadores.get(pl.getUniqueId());
            if(j!=null&&j.raca==Raca.VAMPIRO){
                boolean ok=permitido(pl);
                if(pl.getAllowFlight()!=ok){pl.setAllowFlight(ok);if(!ok)pl.setFlying(false);}
            }
        }
        for(var entry:new ArrayList<>(ativos.entrySet())){Player pl=Bukkit.getPlayer(entry.getKey());if(pl==null){entry.getValue().corpo().remove();ativos.remove(entry.getKey());continue;}if(!permitido(pl)||!entry.getValue().corpo().isValid()){encerrar(pl);continue;}entry.getValue().corpo().teleport(pl.getLocation().add(0,.8,0));}
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void pularDuplo(PlayerToggleFlightEvent e){
        Player pl=e.getPlayer();
        if(criativo(pl))return;
        var j=p.armazem.jogadores.get(pl.getUniqueId());
        if(j==null||j.raca!=Raca.VAMPIRO)return;
        if(!ativa(pl)){
            if(e.isFlying()&&permitido(pl)){alternar(pl);}
            else{e.setCancelled(true);if(!permitido(pl)){pl.setAllowFlight(false);pl.setFlying(false);}}
        }else if(!e.isFlying()){
            encerrar(pl);
        }
    }
    public void limpar(){for(Player pl:Bukkit.getOnlinePlayers())encerrar(pl);for(Estado e:ativos.values())e.corpo().remove();ativos.clear();}
    @EventHandler(priority=EventPriority.LOWEST)public void entrou(PlayerJoinEvent e){encerrar(e.getPlayer());for(UUID id:ativos.keySet()){Player pl=Bukkit.getPlayer(id);if(pl!=null)e.getPlayer().hidePlayer(p,pl);}for(Entity en:e.getPlayer().getWorld().getEntities())if(en instanceof Bat&&en.getPersistentDataContainer().has(chave)&&!ativos.values().stream().anyMatch(s->s.corpo().getUniqueId().equals(en.getUniqueId())))en.remove();}
    @EventHandler public void saiu(PlayerQuitEvent e){encerrar(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)public void ferido(EntityDamageEvent e){if(e.getEntity() instanceof Player pl&&ativa(pl)&&e.getFinalDamage()>=pl.getHealth()){Estado s=ativos.remove(pl.getUniqueId());if(s!=null){s.corpo().remove();restaurar(pl,s.voo(),s.voando(),s.velocidade(),s.invisivel(),-1);}pl.getPersistentDataContainer().remove(chave);for(Player o:Bukkit.getOnlinePlayers())o.showPlayer(p,pl);}}
    @EventHandler public void morreu(PlayerDeathEvent e){if(ativa(e.getEntity())){Estado s=ativos.remove(e.getEntity().getUniqueId());if(s!=null)s.corpo().remove();removerVidaMorcego(e.getEntity());e.getEntity().getPersistentDataContainer().remove(chave);for(Player o:Bukkit.getOnlinePlayers())o.showPlayer(p,e.getEntity());}}
    /** O morcego visível mantém uma hitbox atacável; o dono recebe o dano pelas regras normais. */
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void atingirCorpo(EntityDamageEvent e){
        if(!(e.getEntity() instanceof Bat))return;
        for(var entrada:ativos.entrySet())if(entrada.getValue().corpo().getUniqueId().equals(e.getEntity().getUniqueId())){
            e.setCancelled(true);Player dono=Bukkit.getPlayer(entrada.getKey());if(dono==null)return;
            if(e instanceof EntityDamageByEntityEvent golpe){
                Entity origem=golpe.getDamager();Player autor=origem instanceof Player pl?pl:origem instanceof Projectile pr&&pr.getShooter() instanceof Player pl?pl:null;
                if(autor!=null&&!p.combate.pode(autor,dono))return;
                dono.damage(e.getDamage(),origem);
            }
            return; // sol e ambiente já atingem o jogador; não duplicar o dano pelo corpo
        }
    }

}
