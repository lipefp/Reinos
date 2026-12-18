package br.reinos.teste;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.*;
import br.reinos.regras.PosicaoBloco;
import br.reinos.servico.*;
import java.lang.reflect.*;
import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.HandlerList;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** SOMENTE servidor descartável. Cria fixtures, grava resultados e encerra o servidor. Não distribuir. */
public final class SistemasProbe extends JavaPlugin {
    private ReinosPlugin p;private World w;private int falhas,ok;
    private UUID vampiro,abrigado;private Dados.Reino tritoes;
    private final List<UUID> aquaticos=new ArrayList<>();
    private void checar(String teste,boolean cond){getLogger().info((cond?"[PROVA_OK] ":"[PROVA_FALHOU] ")+teste);if(cond)ok++;else falhas++;}
    @Override public void onEnable(){
        p=(ReinosPlugin)Bukkit.getPluginManager().getPlugin("Reinos");w=Bukkit.getWorlds().get(0);
        Bukkit.getScheduler().runTaskLater(this,()->{try{preparar();}catch(Throwable e){getLogger().log(java.util.logging.Level.SEVERE,"[PROVA_FALHOU] preparação",e);falhas++;finalizar();}},20);
    }
    private Dados.Reino reino(String id,Raca raca,int x,int z){
        UUID dono=UUID.randomUUID();var j=p.armazem.jogador(dono,"Teste "+id);j.raca=raca;j.classe=Classe.GUERREIRO;j.reino=id;
        Dados.Reino r=new Dados.Reino(id,id);r.dono=dono;r.membros.add(dono);r.mundo=w.getName();r.x=x;r.y=80;r.z=z;r.estoque.put("comida",100);r.nivelDesde=System.currentTimeMillis();p.armazem.reinos.put(id,r);return r;
    }
    private Villager morador(Dados.Reino r,int i,double x,double y,double z){
        return w.spawn(new Location(w,x,y,z),Villager.class,v->{v.setPersistent(true);v.setRemoveWhenFarAway(false);v.customName(net.kyori.adventure.text.Component.text("Coletor de teste"));v.getPersistentDataContainer().set(p.vida.kReino,PersistentDataType.STRING,r.id);v.getPersistentDataContainer().set(p.vida.kPapel,PersistentDataType.STRING,"cidadao");v.getPersistentDataContainer().set(p.vida.kIndice,PersistentDataType.INTEGER,i);});
    }
    private void preparar()throws Exception{
        w.setTime(3000);w.setStorm(false);w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE,false);w.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        for(int x=24;x<=39;x++)for(int z=24;z<=26;z++)w.getChunkAt(x,z).addPluginChunkTicket(this);
        for(Entity e:new ArrayList<>(w.getEntities())){String id=p.vida.reinoDe(e);if(id!=null&&id.startsWith("prova-"))e.remove();}
        Dados.Reino vampiros=reino("prova-vampiros",Raca.VAMPIRO,408,405);
        for(int x=398;x<=420;x++)for(int z=398;z<=414;z++)w.getBlockAt(x,80,z).setType(Material.STONE,false);
        for(int x=408;x<=414;x++)for(int z=403;z<=409;z++)w.getBlockAt(x,84,z).setType(Material.STONE,false);
        vampiro=morador(vampiros,0,400.5,81,400.5).getUniqueId();abrigado=morador(vampiros,1,411.5,81,406.5).getUniqueId();morador(vampiros,2,412.5,81,407.5);
        tritoes=reino("prova-tritoes",Raca.TRITAO,456,405);tritoes.cultivoMarinho="456,80,405";
        for(int x=448;x<=464;x++)for(int z=398;z<=412;z++)for(int y=78;y<=84;y++){
            boolean borda=x==448||x==464||z==398||z==412||y==78;
            w.getBlockAt(x,y,z).setType(borda?Material.STONE:y<84?Material.WATER:Material.AIR,false);
        }
        for(int i=0;i<3;i++)aquaticos.add(morador(tritoes,i,454.5+i,80,403.5).getUniqueId());
        for(int x=453;x<=459;x+=2){w.getBlockAt(x,79,405).setType(Material.KELP_PLANT,false);w.getBlockAt(x,80,405).setType(Material.KELP,false);}
        w.getBlockAt(462,79,405).setType(Material.KELP_PLANT,false);w.getBlockAt(462,80,405).setType(Material.KELP,false); // fora do cultivo marcado
        // Uma fonte de sangue real, sem cliente simulado: água/fluxo executados pelo motor do Paper.
        for(int x=500;x<=511;x++)for(int z=400;z<=409;z++){w.getBlockAt(x,80,z).setType(Material.STONE,false);w.getBlockAt(x,81,z).setType(Material.AIR,false);}
        for(int x=500;x<=511;x++)for(int z=400;z<=409;z++)if(x==500||x==511||z==400||z==409)w.getBlockAt(x,81,z).setType(Material.STONE,false);
        UUID dono=UUID.randomUUID();YamlConfiguration rios=new YamlConfiguration();String chave=new PosicaoBloco(w.getUID(),505,81,405).chave()+".";
        rios.set(chave+"dono",dono.toString());rios.set(chave+"fonte",true);rios.set(chave+"volume",100);rios.save(new File(p.getDataFolder(),"sangue-rios.yml"));
        HandlerList.unregisterAll(p.riosSangue);p.riosSangue.desligar();p.riosSangue=new RiosSangue(p);Bukkit.getPluginManager().registerEvents(p.riosSangue,p);Bukkit.getScheduler().runTaskTimer(this,p.riosSangue::tique,5,5);
        w.getBlockAt(505,81,405).setType(Material.WATER,true);
        provarModelos();
        provarDefesas(vampiros);
        Bukkit.getScheduler().runTaskLater(this,()->{
            Entity exposto=Bukkit.getEntity(vampiro),sombra=Bukkit.getEntity(abrigado);
            checar("vampiro exposto incendeia no Paper",exposto!=null&&exposto.getFireTicks()>0);
            checar("vampiro sob teto permanece sem fogo",sombra!=null&&sombra.getFireTicks()==0);
        },55);
        Bukkit.getScheduler().runTaskLater(this,()->{try{verificar();}catch(Throwable e){getLogger().log(java.util.logging.Level.SEVERE,"[PROVA_FALHOU] verificação",e);falhas++;}finalizar();},400);
    }
    private void provarDefesas(Dados.Reino reino)throws Exception{
        var b=w.getBlockAt(416,81,411);b.setType(Material.BARREL);var bau=(org.bukkit.block.Barrel)b.getState();bau.getInventory().setItem(0,new org.bukkit.inventory.ItemStack(Material.DIAMOND,3));
        YamlConfiguration y=new YamlConfiguration();String chave=new PosicaoBloco(w.getUID(),416,81,411).chave()+".";
        y.set(chave+"reino",reino.id);y.set(chave+"camuflagem","minecraft:stone");y.set(chave+"armadilha","armadilha_estacas");y.save(new File(p.getDataFolder(),"defesas.yml"));
        HandlerList.unregisterAll(p.defesas);p.defesas.desligar();p.defesas=new Defesas(p);Bukkit.getPluginManager().registerEvents(p.defesas,p);
        Wolf aliado=w.spawn(new Location(w,416.5,82,411.5),Wolf.class,l->{l.setTamed(true);l.setOwner(Bukkit.getOfflinePlayer(reino.dono));l.setAI(false);l.setCollidable(false);});
        double antes=aliado.getHealth();p.defesas.tique();checar("armadilha não atinge animal aliado",aliado.getHealth()==antes);
        Zombie inimigo=w.spawn(new Location(w,416.5,82,411.5),Zombie.class,z->{z.setAI(false);z.setCollidable(false);z.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.FIRE_RESISTANCE,1000,0));});
        double vida=inimigo.getHealth();p.defesas.tique();checar("estacas causam dano no Paper",inimigo.getHealth()==vida-4);
        p.defesas.tique();checar("recarga impede segundo disparo imediato",inimigo.getHealth()==vida-4);
        checar("camuflagem usa display e mantém bloco/inventário real",b.getType()==Material.BARREL&&((org.bukkit.block.Barrel)b.getState()).getInventory().containsAtLeast(new org.bukkit.inventory.ItemStack(Material.DIAMOND),3)&&w.getNearbyEntities(b.getLocation(),2,2,2).stream().anyMatch(e->e instanceof BlockDisplay));
        p.defesas.salvar();aliado.remove();inimigo.remove();
    }
    private void provarModelos(){
        // Dono simulado apenas para construir os modelos; não é teste de sessão/jogador nem renderização de cliente.
        Player dono=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class<?>[]{Player.class},(obj,m,args)->switch(m.getName()){case "getUniqueId"->UUID.fromString("00000000-0000-0000-0000-000000000123");case "getName"->"ProvaModelo";case "getWorld"->w;default->throw new UnsupportedOperationException(m.getName());});
        for(EntityType tipo:List.of(EntityType.SKELETON,EntityType.ZOMBIE,EntityType.WOLF,EntityType.BEE,EntityType.SNOW_GOLEM,EntityType.HORSE)){
            Mob mob=(Mob)w.spawnEntity(new Location(w,520.5,81,405.5),tipo);p.invocacoes.registrar(mob,dono,600);
            checar("ator/modelo de invocado registrado no Paper: "+tipo,Invocacoes.invocado(mob)&&mob.isInvisible()&&w.getNearbyEntities(mob.getLocation(),3,3,3).stream().anyMatch(e->e instanceof ItemDisplay));
            p.invocacoes.limpar();
        }
    }
    @SuppressWarnings("unchecked") private void verificar()throws Exception{
        for(UUID id:aquaticos){Entity e=Bukkit.getEntity(id);getLogger().info("[PROVA_DIAGNOSTICO] Tritão "+id+": "+(e==null?"ausente":e.getLocation()+" agua="+e.isInWater()+" olhos="+((LivingEntity)e).getEyeLocation().getBlock().getType()));}
        checar("tritões mantêm os olhos submersos",aquaticos.stream().map(Bukkit::getEntity).allMatch(e->e instanceof LivingEntity le&&HabitatCidadao.agua(le.getEyeLocation().getBlock())));
        checar("cidadãos coletam comida do cultivo marinho",tritoes.estoque.getOrDefault("comida",0)>100);
        checar("alga fora da área marcada foi preservada",w.getBlockAt(462,80,405).getType()==Material.KELP);
        Field campo=RiosSangue.class.getDeclaredField("celulas");campo.setAccessible(true);Map<PosicaoBloco,?> celulas=(Map<PosicaoBloco,?>)campo.get(p.riosSangue);
        checar("rio usa blocos de água vanilla",celulas.keySet().stream().allMatch(pos->w.getBlockAt(pos.x(),pos.y(),pos.z()).getType()==Material.WATER));
        checar("sangue flui e respeita limite de 8 células",celulas.size()>1&&celulas.size()<=8);
        p.riosSangue.salvar();YamlConfiguration salvo=YamlConfiguration.loadConfiguration(new File(p.getDataFolder(),"sangue-rios.yml"));
        checar("origem conserva seu volume e fluxos não geram reservas",salvo.getKeys(false).stream().mapToInt(k->salvo.getInt(k+".volume")).sum()==100);
        Entity vamp=Bukkit.getEntity(vampiro);checar("vampiro encontrou o abrigo por caminho real",vamp!=null&&HabitatCidadao.coberto(((LivingEntity)vamp).getEyeLocation()));
    }
    private void finalizar(){getLogger().info("[PROVA_RESULTADO] aprovadas="+ok+" falhas="+falhas);p.armazem.salvar();Bukkit.getScheduler().runTaskLater(this,Bukkit::shutdown,2);}
}
