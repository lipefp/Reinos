package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.*;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

public final class Poderes implements Listener,CommandExecutor {
    public record Descricao(String nome,String texto,int recarga){}
    public static Descricao descricao(Raca r){return switch(r){
        case HUMANO->new Descricao("Tenacidade","Passiva: veneno, lentidão, fraqueza e outros efeitos negativos duram 25% menos.",0);
        case ANAO->new Descricao("Pele de Pedra","Resistência I por 8 segundos.",60);
        case GNOMO->new Descricao("Disparada","Velocidade II por 5 segundos.",35);
        case ELFO->new Descricao("Flecha Élfica","Próximo disparo de arco em até 10s: +25% de dano, mais velocidade, menos queda e revela o inimigo atingido por 4s.",45);
        case ELFO_SOMBRIO->new Descricao("Manto Sombrio","Invisibilidade por 6 segundos; atacar encerra o manto.",50);
        case GOBLIN->new Descricao("Truque Sujo","Fumaça e cegueira por 3 segundos nos inimigos a até 4 blocos.",45);
        case ORC->new Descricao("Fúria Orc","+20% de dano corpo a corpo por 8s, recebendo +20% de dano durante a fúria.",60);
        case MEIO_GIGANTE->new Descricao("Pisada Sísmica","Empurra inimigos a até 4 blocos, sem quebrar construções.",45);
        case DRACONIANO->new Descricao("Sopro de Fogo","Cone de fogo de 6 blocos: causa 4 de dano aos inimigos à frente, sem incendiar o terreno.",50);
        case MORTO_VIVO->new Descricao("Drenar Vida","Próximo golpe corpo a corpo em até 8s recupera 35% do dano, limitado a 3 de vida.",55);
        case TRITAO->new Descricao("Prisão das Marés","Bolha visual deixa um inimigo a até 12 blocos lento por 4s, inclusive em terra.",45);
        case LICANTROPO->new Descricao("Caçada Selvagem","Marque um inimigo pelo cheiro; use novamente em até 12s para dar um bote. Acertar causa 5 de dano e três pulsos de sangramento. Bote mais longo na forma de fera.",65);
        case FADA->new Descricao("Encanto Feérico","Um inimigo a até 12 blocos levita por 2s num círculo mágico e desce suavemente.",50);
        case MUMIA->new Descricao("Faixas da Tumba","Faixas prendem um inimigo visível a até 12 blocos por 2s. Ele ainda pode atacar.",45);
        case VAMPIRO->new Descricao("Mordida Vampírica","Próximo golpe corpo a corpo em até 8s causa +2 de dano e recupera 35% do dano, até 3 de vida. Passiva: pular 2x ou /poder morcego à noite.",55);
        case SACI->new Descricao("Redemoinho","Impulso rápido de vento com Velocidade II por 5s.",40);
        case ANANSI->new Descricao("Teia de Anansi","Lentidão e controle sobre inimigos próximos por 4s.",45);
        case KITSUNE->new Descricao("Ilusão da Raposa","Invisibilidade breve e Velocidade II por 4s.",50);
        case VALHALLA->new Descricao("Égide de Valhalla","Resistência I e Absorção por 6s.",55);
        case ARBOREO->new Descricao("Raízes Protetoras","Regeneração II e Resistência I por 6s.",55);
    };}
    private record Marca(UUID alvo,long ate){}
    private record Controle(UUID autor,PotionEffectType tipo,int amp,long ate){}
    private final ReinosPlugin p;
    private final NamespacedKey furia;
    private final Map<UUID,Long> preparados=new HashMap<>(), furiosos=new HashMap<>(), mantos=new HashMap<>();
    private final Map<UUID,Marca> marcas=new HashMap<>();
    private final Map<UUID,List<Controle>> controles=new HashMap<>();
    private final Map<UUID,Long> enfaixados=new HashMap<>();
    private final Set<String> ajustando=new HashSet<>();
    private static final Set<PotionEffectType> NEGATIVOS=Set.of(PotionEffectType.POISON,PotionEffectType.WITHER,PotionEffectType.SLOWNESS,PotionEffectType.WEAKNESS,PotionEffectType.BLINDNESS,PotionEffectType.DARKNESS,PotionEffectType.HUNGER,PotionEffectType.MINING_FATIGUE,PotionEffectType.NAUSEA,PotionEffectType.UNLUCK,PotionEffectType.LEVITATION);
    public Poderes(ReinosPlugin p){this.p=p;furia=new NamespacedKey(p,"furia_orc");}
    public static int duracaoHumana(int ticks){return ticks<=0?ticks:Math.max(1,(int)Math.ceil(ticks*.75));}
    private void msg(Player pl,String s){pl.sendMessage(Component.text(s,NamedTextColor.GOLD));}
    private Raca raca(Player pl){Dados.Jogador j=p.armazem.jogadores.get(pl.getUniqueId());return j==null?null:j.raca;}
    private void efeito(LivingEntity e,PotionEffectType t,int ticks,int amp){e.addPotionEffect(new PotionEffect(t,ticks,amp,true,true,true));}
    private void controlar(Player autor,LivingEntity alvo,PotionEffectType t,int ticks,int amp){
        if(!p.combate.pode(autor,alvo))return;
        PotionEffect antigo=alvo.getPotionEffect(t);
        if(antigo!=null&&(antigo.getAmplifier()>amp||(antigo.getAmplifier()==amp&&antigo.getDuration()>ticks)))return;
        efeito(alvo,t,ticks,amp);p.aventura.marcarCombate(autor);if(alvo instanceof Player pl)p.aventura.marcarCombate(pl);
        controles.computeIfAbsent(alvo.getUniqueId(),k->new ArrayList<>()).add(new Controle(autor.getUniqueId(),t,amp,System.currentTimeMillis()+ticks*50L));
    }
    public LivingEntity alvo(Player pl,double distancia){
        org.bukkit.util.RayTraceResult hit=pl.getWorld().rayTraceEntities(pl.getEyeLocation(),pl.getEyeLocation().getDirection(),distancia,.5,e->e instanceof LivingEntity le&&p.combate.pode(pl,le));
        return hit!=null&&hit.getHitEntity() instanceof LivingEntity le&&pl.hasLineOfSight(le)?le:null;
    }
    private List<LivingEntity> perto(Player pl,double raio){return pl.getNearbyEntities(raio,raio,raio).stream().filter(e->e instanceof LivingEntity le&&p.combate.pode(pl,le)&&pl.hasLineOfSight(le)).map(e->(LivingEntity)e).toList();}
    private void fx(Location l,Particle tipo,int qtd){l.getWorld().spawnParticle(tipo,l,qtd,.4,.5,.4,.01);}
    public int recarga(Raca r){return Math.max(5,Math.min(600,p.getConfig().getInt("poderes.recarga-segundos."+r.chave(),descricao(r).recarga())));}
    public boolean usar(Player pl){
        if(!p.aventura.jogando(pl)||pl.isDead()){msg(pl,"Conclua a origem e use o poder fora do Salão, em sobrevivência.");return false;}
        p.morcego.encerrarSeAtivo(pl);
        Raca r=raca(pl);if(r==Raca.HUMANO){msg(pl,descricao(r).texto());return false;}
        if(!p.getConfig().getBoolean("poderes.ativos",true)){msg(pl,"Poderes ativos estão desabilitados neste servidor.");return false;}
        long agora=System.currentTimeMillis();Progresso a=p.aventura.jogador(pl).aventura;
        if(r==Raca.LICANTROPO&&marcas.containsKey(pl.getUniqueId()))return bote(pl);
        if(a.recargaRacial>agora){msg(pl,"Poder recarregando: "+((a.recargaRacial-agora+999)/1000)+"s.");return false;}
        LivingEntity alvo=null;
        if(r==Raca.TRITAO||r==Raca.FADA||r==Raca.LICANTROPO||r==Raca.MUMIA){alvo=alvo(pl,r==Raca.LICANTROPO?24:12);if(alvo==null){msg(pl,"Mire num inimigo visível e dentro do alcance.");return false;}}
        switch(r){
            case ANAO->efeito(pl,PotionEffectType.RESISTANCE,160,0);
            case GNOMO->efeito(pl,PotionEffectType.SPEED,100,1);
            case ELFO->{preparados.put(pl.getUniqueId(),agora+10000);msg(pl,"Arco preparado: dispare em até 10 segundos. Errar também consome o poder.");}
            case ELFO_SOMBRIO->{efeito(pl,PotionEffectType.INVISIBILITY,120,0);mantos.put(pl.getUniqueId(),agora+6000);}
            case GOBLIN->{for(LivingEntity e:perto(pl,4))controlar(pl,e,PotionEffectType.BLINDNESS,60,0);fx(pl.getLocation().add(0,1,0),Particle.LARGE_SMOKE,35);}
            case ORC->{furiosos.put(pl.getUniqueId(),agora+8000);AttributeInstance at=pl.getAttribute(Attribute.ATTACK_DAMAGE);if(at!=null){at.getModifiers().stream().filter(m->m.getKey().equals(furia)).toList().forEach(at::removeModifier);at.addModifier(new AttributeModifier(furia,.2,AttributeModifier.Operation.ADD_SCALAR));}fx(pl.getLocation(),Particle.ANGRY_VILLAGER,12);}
            case MEIO_GIGANTE->{for(LivingEntity e:perto(pl,4)){Vector d=e.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0);if(d.lengthSquared()>.01)e.setVelocity(d.normalize().multiply(1.1).setY(.35));p.aventura.marcarCombate(pl);if(e instanceof Player o)p.aventura.marcarCombate(o);}fx(pl.getLocation(),Particle.CLOUD,35);}
            case DRACONIANO->{Vector dir=pl.getEyeLocation().getDirection();for(int i=1;i<=6;i++)fx(pl.getEyeLocation().add(dir.clone().multiply(i)),Particle.FLAME,8);for(LivingEntity e:perto(pl,6)){Vector d=e.getEyeLocation().toVector().subtract(pl.getEyeLocation().toVector());if(d.lengthSquared()>.001&&dir.dot(d.normalize())>.75)e.damage(4,pl);}}
            case MORTO_VIVO,VAMPIRO->{preparados.put(pl.getUniqueId(),agora+8000);msg(pl,"Seu próximo golpe corpo a corpo pode drenar vida.");}
            case MUMIA->{controlar(pl,alvo,PotionEffectType.SLOWNESS,40,6);enfaixados.put(alvo.getUniqueId(),agora+2000);circulo(alvo.getLocation(),Particle.END_ROD);}
            case TRITAO->{controlar(pl,alvo,PotionEffectType.SLOWNESS,80,2);fx(alvo.getLocation().add(0,1,0),Particle.SPLASH,50);}
            case FADA->{controlar(pl,alvo,PotionEffectType.LEVITATION,40,0);efeito(alvo,PotionEffectType.SLOW_FALLING,120,0);circulo(alvo.getLocation(),Particle.END_ROD);}
            case LICANTROPO->{marcas.put(pl.getUniqueId(),new Marca(alvo.getUniqueId(),agora+12000));msg(pl,"Cheiro marcado. Use /poder novamente para dar o bote.");}
            default->{return false;}
        }
        double multArvore=p.arvore==null?1.0:p.arvore.multRecarga(pl);
        a.recargaRacial=agora+Math.round(recarga(r)*1000L*multArvore);p.armazem.salvar();
        pl.sendActionBar(Component.text("✦ "+descricao(r).nome(),NamedTextColor.GOLD));return true;
    }
    private void circulo(Location l,Particle pa){for(int i=0;i<20;i++){double a=i*Math.PI/10;fx(l.clone().add(Math.cos(a)*1.1,.2,Math.sin(a)*1.1),pa,1);}}
    private boolean bote(Player pl){
        Marca m=marcas.get(pl.getUniqueId());Entity en=Bukkit.getEntity(m.alvo());
        if(m.ate()<System.currentTimeMillis()||!(en instanceof LivingEntity alvo)||!p.combate.pode(pl,alvo)){marcas.remove(pl.getUniqueId());msg(pl,"O cheiro se perdeu.");return false;}
        double alcance=Racas.noite(pl)?11:8;
        if(pl.getLocation().distanceSquared(alvo.getLocation())>alcance*alcance||!pl.hasLineOfSight(alvo)){msg(pl,"Aproxime-se e mantenha visão do alvo. Alcance do bote: "+(int)alcance+" blocos.");return false;}
        if(pl.isInsideVehicle()){msg(pl,"Desmonte antes de dar o bote.");return false;}
        marcas.remove(pl.getUniqueId());Location partida=pl.getLocation();Vector d=alvo.getLocation().toVector().subtract(partida.toVector());if(d.lengthSquared()>.01)pl.setVelocity(d.normalize().multiply(1.35).setY(.3));
        int[] ticks={0};
        Bukkit.getScheduler().runTaskTimer(p,t->{
            ticks[0]+=2;
            if(!pl.isOnline()||pl.isDead()||raca(pl)!=Raca.LICANTROPO||!p.combate.pode(pl,alvo)||!partida.getWorld().equals(pl.getWorld())||ticks[0]>16||pl.getLocation().distanceSquared(partida)>alcance*alcance){t.cancel();return;}
            if(pl.getLocation().distanceSquared(alvo.getLocation())<=4&&pl.hasLineOfSight(alvo)){
                alvo.damage(5,pl);fx(alvo.getLocation(),Particle.DAMAGE_INDICATOR,8);sangrar(pl,alvo);t.cancel();
            }
        },1,2);return true;
    }
    private void sangrar(Player pl,LivingEntity alvo){int[] n={0};Bukkit.getScheduler().runTaskTimer(p,t->{if(++n[0]>3||!pl.isOnline()||!p.combate.pode(pl,alvo)){t.cancel();return;}alvo.damage(1,pl);fx(alvo.getLocation(),Particle.DAMAGE_INDICATOR,2);},20,20);}
    public void tique(){
        long agora=System.currentTimeMillis();
        for(Player pl:Bukkit.getOnlinePlayers()){
            if(furiosos.getOrDefault(pl.getUniqueId(),0L)<=agora||raca(pl)!=Raca.ORC)limparFuria(pl);
            Marca m=marcas.get(pl.getUniqueId());if(m==null)continue;
            Entity e=Bukkit.getEntity(m.alvo());if(m.ate()<agora||!(e instanceof LivingEntity le)||!p.combate.pode(pl,le)||raca(pl)!=Raca.LICANTROPO){marcas.remove(pl.getUniqueId());continue;}
            Location l=pl.getLocation().add(0,.2,0);Vector d=e.getLocation().toVector().subtract(l.toVector());if(d.lengthSquared()<.01)continue;d.normalize();for(int i=1;i<=5;i++)pl.spawnParticle(Particle.END_ROD,l.clone().add(d.clone().multiply(i)),1,0,0,0,0);
        }
        preparados.entrySet().removeIf(e->e.getValue()<agora);mantos.entrySet().removeIf(e->e.getValue()<agora);
        enfaixados.entrySet().removeIf(e->e.getValue()<agora);
        controles.entrySet().removeIf(entry->{Entity alvo=Bukkit.getEntity(entry.getKey());if(!(alvo instanceof LivingEntity le))return true;
            entry.getValue().removeIf(c->{if(c.ate()<agora)return true;Player autor=Bukkit.getPlayer(c.autor());if(autor!=null&&p.combate.pode(autor,le))return false;PotionEffect ef=le.getPotionEffect(c.tipo());if(ef!=null&&ef.getAmplifier()==c.amp()&&ef.getDuration()<=Math.max(0,(c.ate()-agora)/50+5))le.removePotionEffect(c.tipo());return true;});return entry.getValue().isEmpty();});
    }
    /** Armas raciais: abates do Orc estendem a fúria ativa. */
    public boolean estenderFuria(Player pl,long ms){Long ate=furiosos.get(pl.getUniqueId());if(ate==null||ate<=System.currentTimeMillis())return false;furiosos.put(pl.getUniqueId(),ate+ms);return true;}
    /** Armas raciais: zera (ou adianta) a recarga do poder racial. */
    public void adiantarRecarga(Player pl,long ms){Progresso a=p.aventura.jogador(pl).aventura;a.recargaRacial=ms<0?0:Math.max(0,a.recargaRacial-ms);}
    public void limparFuria(Player pl){AttributeInstance at=pl.getAttribute(Attribute.ATTACK_DAMAGE);if(at!=null)at.getModifiers().stream().filter(m->m.getKey().equals(furia)).toList().forEach(at::removeModifier);furiosos.remove(pl.getUniqueId());}
    public void limpar(){for(Player pl:Bukkit.getOnlinePlayers())limparFuria(pl);preparados.clear();marcas.clear();}
    /** Atalho do poder racial: agachar + clique esquerdo no ar (nada mais usa essa combinação). */
    @EventHandler(priority=EventPriority.NORMAL) public void atalho(org.bukkit.event.player.PlayerInteractEvent e){
        if(e.getAction()!=org.bukkit.event.block.Action.LEFT_CLICK_AIR||e.getHand()!=org.bukkit.inventory.EquipmentSlot.HAND||!e.getPlayer().isSneaking())return;
        if(!p.getConfig().getBoolean("poderes.atalho-agachar-clique-esquerdo",true)||raca(e.getPlayer())==null||raca(e.getPlayer())==Raca.HUMANO||!p.aventura.jogando(e.getPlayer()))return;
        usar(e.getPlayer());
    }
    @EventHandler public void saiu(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();limparFuria(e.getPlayer());marcas.remove(id);preparados.remove(id);mantos.remove(id);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void danoRecebido(EntityDamageEvent e){if(e.getEntity() instanceof Player pl){if(furiosos.getOrDefault(pl.getUniqueId(),0L)>System.currentTimeMillis())e.setDamage(e.getDamage()*1.2);if(raca(pl)==Raca.MUMIA&&Set.of(EntityDamageEvent.DamageCause.FIRE,EntityDamageEvent.DamageCause.FIRE_TICK,EntityDamageEvent.DamageCause.LAVA).contains(e.getCause()))e.setDamage(e.getDamage()*1.25);}}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)public void mordida(EntityDamageByEntityEvent e){if(e.getDamager() instanceof Player pl&&raca(pl)==Raca.VAMPIRO&&preparados.getOrDefault(pl.getUniqueId(),0L)>System.currentTimeMillis()&&e.getEntity() instanceof LivingEntity alvo&&p.combate.pode(pl,alvo))e.setDamage(e.getDamage()+2);}
    @EventHandler(ignoreCancelled=true)public void faixas(org.bukkit.event.player.PlayerMoveEvent e){if(enfaixados.getOrDefault(e.getPlayer().getUniqueId(),0L)<System.currentTimeMillis()||!e.getPlayer().hasPotionEffect(PotionEffectType.SLOWNESS))return;if(e.getFrom().getX()!=e.getTo().getX()||e.getFrom().getZ()!=e.getTo().getZ()){Location to=e.getTo().clone();to.setX(e.getFrom().getX());to.setZ(e.getFrom().getZ());e.setTo(to);}}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void atacar(EntityDamageByEntityEvent e){
        Player pl=e.getDamager() instanceof Player a?a:e.getDamager() instanceof Projectile pr&&pr.getShooter() instanceof Player a?a:null;
        if(pl==null||e.getFinalDamage()<=0||!(e.getEntity() instanceof LivingEntity alvo)||!p.combate.pode(pl,alvo))return;
        if(mantos.remove(pl.getUniqueId())!=null)pl.removePotionEffect(PotionEffectType.INVISIBILITY);
        if(e.getDamager() instanceof Player&&(raca(pl)==Raca.MORTO_VIVO||raca(pl)==Raca.VAMPIRO)&&preparados.getOrDefault(pl.getUniqueId(),0L)>System.currentTimeMillis()){
            preparados.remove(pl.getUniqueId());double cura=Math.min(3,e.getFinalDamage()*.35);
            Bukkit.getScheduler().runTask(p,()->{if(pl.isOnline()&&!pl.isDead())pl.setHealth(Math.min(pl.getAttribute(Attribute.MAX_HEALTH).getValue(),pl.getHealth()+cura));});
        }
        if(e.getDamager() instanceof AbstractArrow a&&a.getPersistentDataContainer().has(new NamespacedKey(p,"flecha_elfica"))){controlar(pl,alvo,PotionEffectType.GLOWING,80,0);}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void arco(EntityShootBowEvent e){
        if(!(e.getEntity() instanceof Player pl)||raca(pl)!=Raca.ELFO||e.getBow()==null||e.getBow().getType()!=Material.BOW||!(e.getProjectile() instanceof AbstractArrow a)||preparados.getOrDefault(pl.getUniqueId(),0L)<System.currentTimeMillis())return;
        preparados.remove(pl.getUniqueId());a.setDamage(a.getDamage()*1.25);a.setVelocity(a.getVelocity().multiply(1.25));a.setGravity(false);
        a.getPersistentDataContainer().set(new NamespacedKey(p,"flecha_elfica"),PersistentDataType.BYTE,(byte)1);
        Bukkit.getScheduler().runTaskLater(p,()->{if(a.isValid())a.setGravity(true);},8);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void tenacidade(EntityPotionEffectEvent e){
        if(!(e.getEntity() instanceof Player pl)||raca(pl)!=Raca.HUMANO||!p.getConfig().getBoolean("poderes.tenacidade-humana",true)||e.getNewEffect()==null)return;
        PotionEffect efeito=e.getNewEffect();String chave=pl.getUniqueId()+"_"+efeito.getType().getKey();
        if(!NEGATIVOS.contains(efeito.getType())||efeito.getDuration()<4||ajustando.contains(chave)||(e.getAction()!=EntityPotionEffectEvent.Action.ADDED&&e.getAction()!=EntityPotionEffectEvent.Action.CHANGED)||(e.getAction()==EntityPotionEffectEvent.Action.CHANGED&&!e.isOverride()))return;
        e.setCancelled(true);ajustando.add(chave);
        Bukkit.getScheduler().runTask(p,()->{try{if(pl.isOnline())pl.addPotionEffect(new PotionEffect(efeito.getType(),duracaoHumana(efeito.getDuration()),efeito.getAmplifier(),efeito.isAmbient(),efeito.hasParticles(),efeito.hasIcon()));}finally{ajustando.remove(chave);}});
    }
    @Override public boolean onCommand(CommandSender s,Command c,String l,String[] args){if(!(s instanceof Player pl)){s.sendMessage("Use dentro do jogo.");return true;}Raca r=raca(pl);if(r==null){msg(pl,"Escolha sua origem primeiro.");return true;}if(args.length>0&&args[0].equalsIgnoreCase("morcego")){if(r==Raca.VAMPIRO)p.morcego.alternar(pl);else msg(pl,"A forma de morcego pertence ao vampiro.");}else if(args.length>0){Descricao d=descricao(r);msg(pl,d.nome()+": "+d.texto()+(r==Raca.HUMANO?"":" Recarga: "+recarga(r)+"s. Use /poder ou agache + clique esquerdo no ar."));}else usar(pl);return true;}
}
