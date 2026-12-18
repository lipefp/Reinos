package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.CaminhoAquatico;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.attribute.*;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

/** Necessidades físicas dos cidadãos. Todas as buscas respeitam chunks já carregados. */
public final class HabitatCidadao implements Listener {
    private final ReinosPlugin p;
    private final NamespacedKey kGravidade;
    private final Map<UUID,Long> proximaBusca=new HashMap<>();
    private final Map<UUID,Location> abrigos=new HashMap<>();
    private final Map<UUID,Long> buscarAbrigoApos=new HashMap<>();
    private final Map<UUID,Boolean> gravidade=new HashMap<>();
    private final Map<UUID,Nado> nadadores=new HashMap<>();
    private final Map<UUID,Location> repousos=new HashMap<>();
    private record Nado(Location alvo,Deque<Location> passos) {}
    public HabitatCidadao(ReinosPlugin p){this.p=p;kGravidade=new NamespacedKey(p,"gravidade_antes_nado");Bukkit.getPluginManager().registerEvents(this,p);}

    public static boolean temeSol(Raca r){return r!=null&&r.queimaNoSol();}
    public static boolean diaSolar(World w){return w.getEnvironment()==World.Environment.NORMAL&&w.getTime()<12300&&!w.hasStorm();}
    public static boolean agua(Block b){return b.getType()==Material.WATER||b.getType()==Material.BUBBLE_COLUMN||b.getType()==Material.KELP||b.getType()==Material.KELP_PLANT
            ||b.getType()==Material.SEAGRASS||b.getType()==Material.TALL_SEAGRASS
            || b.getBlockData() instanceof Waterlogged a&&a.isWaterlogged()&&b.isPassable();}
    public static boolean submerso(Location l){return agua(l.getBlock())&&agua(l.clone().add(0,1,0).getBlock());}
    public static boolean coberto(Location l){return l.getWorld().getHighestBlockYAt(l,HeightMap.MOTION_BLOCKING)>l.getBlockY();}
    public static boolean exposto(Location l){return diaSolar(l.getWorld())&&!agua(l.getBlock())
            &&l.getBlock().getLightFromSky()>=14&&!coberto(l);}
    private Raca raca(Entity e){Dados.Reino r=p.armazem.reinos.get(p.vida.reinoDe(e));return r==null?null:p.vida.racaDo(r);}
    private boolean sobEclipse(Location l){return p.climaLocal!=null&&p.climaLocal.protegidoDoSol(l);}
    public boolean podeTrabalhar(Entity e){Raca r=raca(e);return !(temeSol(r)&&diaSolar(e.getWorld())&&!sobEclipse(e.getLocation()))
            &&(r!=Raca.TRITAO||e instanceof LivingEntity le&&agua(le.getEyeLocation().getBlock()));}

    private void atributo(LivingEntity e,Attribute atributo,double valor,AttributeModifier.Operation operacao) {
        AttributeInstance a=e.getAttribute(atributo);if(a==null)return;
        NamespacedKey chave=new NamespacedKey(p,"raca_cidadao");
        var anterior=a.getModifiers().stream().filter(m->m.getKey().equals(chave)).findFirst().orElse(null);
        if(anterior!=null && anterior.getAmount()==valor && anterior.getOperation()==operacao)return;
        if(anterior!=null)a.removeModifier(anterior);
        if(valor!=0)a.addModifier(new AttributeModifier(chave,valor,operacao));
    }
    public void atributos(Villager v,Raca r) {
        atributo(v,Attribute.MAX_HEALTH,r.vidaExtra,AttributeModifier.Operation.ADD_NUMBER);
        atributo(v,Attribute.MOVEMENT_SPEED,r.velocidade,AttributeModifier.Operation.ADD_SCALAR);
        atributo(v,Attribute.FALL_DAMAGE_MULTIPLIER,r==Raca.GNOMO?-.4:0,AttributeModifier.Operation.ADD_NUMBER);
        if(v.getHealth()>v.getAttribute(Attribute.MAX_HEALTH).getValue())v.setHealth(v.getAttribute(Attribute.MAX_HEALTH).getValue());
    }
    private void efeito(LivingEntity e,PotionEffectType tipo){e.addPotionEffect(new PotionEffect(tipo,80,0,true,false,false));}
    public boolean priorizar(Dados.Reino reino,Villager v,Raca r) {
        atributos(v,r);
        if(r==Raca.FADA)efeito(v,PotionEffectType.SLOW_FALLING);
        if(r==Raca.DRACONIANO&&v.isInWater())efeito(v,PotionEffectType.SLOWNESS);
        if(r==Raca.ELFO_SOMBRIO&&exposto(v.getEyeLocation())&&!sobEclipse(v.getLocation())){efeito(v,PotionEffectType.WEAKNESS);efeito(v,PotionEffectType.SLOWNESS);}
        if(r==Raca.ELFO||r==Raca.ELFO_SOMBRIO||r==Raca.VAMPIRO)efeito(v,PotionEffectType.NIGHT_VISION);
        if(r==Raca.ANAO||r==Raca.DRACONIANO)efeito(v,PotionEffectType.FIRE_RESISTANCE);
        if(r==Raca.TRITAO||r==Raca.MORTO_VIVO||r==Raca.MUMIA){efeito(v,PotionEffectType.WATER_BREATHING);v.setRemainingAir(v.getMaximumAir());}
        if(r==Raca.TRITAO) {
            if(!agua(v.getEyeLocation().getBlock())) {
                Location destino=localSubmerso(reino,v.getLocation());
                if(destino!=null) {
                    if(v.isInWater())irNaAgua(v,destino);
                    else v.getPathfinder().moveTo(destino,.65);
                }
                return true;
            }
            assumirNado(v);
            if(v.isSleeping())v.wakeup();
        }
        if(temeSol(r)&&diaSolar(v.getWorld())&&!sobEclipse(v.getLocation())) {
            if(exposto(v.getEyeLocation()))v.setFireTicks(Math.max(v.getFireTicks(),60));
            Location abrigo=coberto(v.getEyeLocation())?v.getLocation():abrigos.get(v.getUniqueId());
            if(abrigo==null||!coberto(abrigo)||!abrigo.getBlock().isPassable()) {
                if(buscarAbrigoApos.getOrDefault(v.getUniqueId(),0L)<=System.currentTimeMillis()){
                    abrigo=localAbrigo(reino,v.getLocation(),v);
                    buscarAbrigoApos.put(v.getUniqueId(),System.currentTimeMillis()+3000);
                }
                if(abrigo!=null)abrigos.put(v.getUniqueId(),abrigo);
            }
            if(abrigo!=null) {
                if(v.getLocation().distanceSquared(abrigo)>2)v.getPathfinder().moveTo(abrigo,.85);
                else v.getPathfinder().stopPathfinding();
            }
            return true;
        }
        abrigos.remove(v.getUniqueId());
        return false;
    }

    public Location localSubmerso(Dados.Reino r,Location origem) {
        World w=origem.getWorld();
        for(int raio=0;raio<=16;raio++)for(int dx=-raio;dx<=raio;dx++)for(int dz=-raio;dz<=raio;dz++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=raio)continue;
            int x=origem.getBlockX()+dx,z=origem.getBlockZ()+dz;
            if(!w.isChunkLoaded(x>>4,z>>4)||Math.hypot(x-r.x,z-r.z)>r.raio()||Evolucao.dentroDeCasaPrivada(r,x,z))continue;
            int cima=Math.min(w.getMaxHeight()-2,origem.getBlockY()+5);
            int baixo=Math.max(w.getMinHeight(),Math.min(r.y-4,origem.getBlockY()-36));
            for(int y=cima;y>=baixo;y--) {
                Location l=new Location(w,x+.5,y+.05,z+.5);
                if(submerso(l))return l;
            }
        }
        return null;
    }

    public Location localAbrigo(Dados.Reino r,Location origem) { return localAbrigo(r,origem,null); }
    private Location localAbrigo(Dados.Reino r,Location origem,Mob morador) {
        int tentativas=0;
        World w=origem.getWorld();
        for(int raio=0;raio<=20;raio++)for(int dx=-raio;dx<=raio;dx++)for(int dz=-raio;dz<=raio;dz++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=raio)continue;
            int x=origem.getBlockX()+dx,z=origem.getBlockZ()+dz;
            if(!w.isChunkLoaded(x>>4,z>>4)||Math.hypot(x-r.x,z-r.z)>r.raio()||Evolucao.dentroDeCasaPrivada(r,x,z))continue;
            for(int dy=-5;dy<=5;dy++) {
                int y=origem.getBlockY()+dy;if(y<=w.getMinHeight()||y>=w.getMaxHeight()-2)continue;
                Location l=new Location(w,x+.5,y,z+.5);
                if(l.getBlock().isPassable()&&!l.getBlock().isLiquid()&&l.clone().add(0,1,0).getBlock().isPassable()
                        &&w.getBlockAt(x,y-1,z).getType().isSolid()&&coberto(l)){
                    if(morador==null)return l;
                    if(++tentativas>24)return null;
                    var caminho=morador.getPathfinder().findPath(l);
                    if(caminho!=null&&caminho.canReachFinalPoint())return l;
                }
            }
        }
        return null;
    }

    private void assumirNado(Mob m){
        var dados=m.getPersistentDataContainer();
        if(!dados.has(kGravidade,PersistentDataType.BYTE))dados.set(kGravidade,PersistentDataType.BYTE,(byte)(m.hasGravity()?1:0));
        gravidade.putIfAbsent(m.getUniqueId(),dados.get(kGravidade,PersistentDataType.BYTE)!=0);
        repousos.putIfAbsent(m.getUniqueId(),m.getLocation().clone());
        m.setGravity(false);m.setAware(false);m.setJumping(false);
    }
    public boolean irNaAgua(Mob m,Location destino) {
        if(!m.getWorld().equals(destino.getWorld())||!m.isInWater())return false;
        var inicio=new CaminhoAquatico.Ponto(m.getLocation().getBlockX(),m.getLocation().getBlockY(),m.getLocation().getBlockZ());
        var fim=new CaminhoAquatico.Ponto(destino.getBlockX(),destino.getBlockY(),destino.getBlockZ());
        Nado atual=nadadores.get(m.getUniqueId());
        if(atual!=null&&atual.alvo().getBlock().equals(destino.getBlock()))return true;
        if(proximaBusca.getOrDefault(m.getUniqueId(),0L)>System.currentTimeMillis())return false;
        World w=m.getWorld();
        List<CaminhoAquatico.Ponto> caminho=CaminhoAquatico.buscar(inicio,fim,q->
            q.distancia(inicio)<=48&&q.y()>w.getMinHeight()&&q.y()<w.getMaxHeight()-2
            &&w.isChunkLoaded(q.x()>>4,q.z()>>4)&&submerso(new Location(w,q.x(),q.y(),q.z())),2048);
        if(caminho.isEmpty()&&!inicio.equals(fim)){proximaBusca.put(m.getUniqueId(),System.currentTimeMillis()+2000);return false;}
        proximaBusca.remove(m.getUniqueId());
        Deque<Location> passos=new ArrayDeque<>();for(var q:caminho)passos.add(new Location(w,q.x()+.5,q.y()+.05,q.z()+.5));
        // Mesmo dentro da célula atual é preciso descer até a altura segura dos olhos.
        if(passos.isEmpty())passos.add(destino.clone());
        assumirNado(m);m.getPathfinder().stopPathfinding();nadadores.put(m.getUniqueId(),new Nado(destino.clone(),passos));return true;
    }
    public void pararNado(Mob m){nadadores.remove(m.getUniqueId());if(m.isInWater()){assumirNado(m);Location l=m.getLocation();l.setY(Math.min(l.getY(),l.getBlockY()+.05));repousos.put(m.getUniqueId(),l);m.setVelocity(new Vector());}}
    private void devolver(UUID id,Entity e){
        nadadores.remove(id);repousos.remove(id);Boolean anterior=gravidade.remove(id);proximaBusca.remove(id);
        if(e instanceof Mob m){
            var dados=m.getPersistentDataContainer();
            if(dados.has(kGravidade,PersistentDataType.BYTE)){anterior=dados.get(kGravidade,PersistentDataType.BYTE)!=0;dados.remove(kGravidade);}
            if(anterior!=null)m.setGravity(anterior);
            m.setAware(true);
        }
    }
    @EventHandler
    public void descarregar(EntitiesUnloadEvent evento){
        for(Entity e:evento.getEntities())if(gravidade.containsKey(e.getUniqueId())||e.getPersistentDataContainer().has(kGravidade)){
            devolver(e.getUniqueId(),e);abrigos.remove(e.getUniqueId());
        }
    }
    public void tiqueNado() {
        for(UUID id:new ArrayList<>(gravidade.keySet())) {
            Entity e=Bukkit.getEntity(id);
            if(!(e instanceof Mob m)||!m.isValid()||!m.isInWater()||raca(m)!=Raca.TRITAO){devolver(id,e);continue;}
            m.setJumping(false);
            Nado n=nadadores.get(id);if(n==null){
                Location ancora=repousos.get(id);
                if(ancora==null||!submerso(ancora)){m.setVelocity(new Vector());continue;}
                Vector correcao=ancora.toVector().subtract(m.getLocation().toVector());
                double tamanho=correcao.length();m.setVelocity(tamanho>.01?correcao.multiply(Math.min(.12,tamanho*.5)/tamanho):new Vector());continue;
            }
            while(!n.passos().isEmpty()&&m.getLocation().distanceSquared(n.passos().peek())<.01)n.passos().poll();
            if(n.passos().isEmpty()){
                Vector correcao=n.alvo().toVector().subtract(m.getLocation().toVector());double tamanho=correcao.length();
                m.setVelocity(tamanho>.01?correcao.multiply(Math.min(.12,tamanho*.5)/tamanho):new Vector());continue;
            }
            Location alvo=n.passos().peek();if(!submerso(alvo)){pararNado(m);continue;}
            Vector d=alvo.toVector().subtract(m.getLocation().toVector());double len=d.length();
            if(len>.01){m.setVelocity(d.multiply(.12/len));m.setRotation((float)Math.toDegrees(Math.atan2(-d.getX(),d.getZ())),0);}
        }
    }
    public void desligar(){for(UUID id:new ArrayList<>(gravidade.keySet()))devolver(id,Bukkit.getEntity(id));abrigos.clear();buscarAbrigoApos.clear();}
}
