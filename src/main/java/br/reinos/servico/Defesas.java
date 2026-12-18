package br.reinos.servico;
import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.PosicaoBloco;
import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;
import org.joml.Matrix4f;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Defesas persistidas, sem destruir/recriar o bloco camuflado, seus dados ou inventário. */
public final class Defesas implements Listener {
    private static final class Defesa {
        final String reino;String camuflagem,armadilha;long proxima;
        Defesa(String reino){this.reino=reino;}
    }
    private final ReinosPlugin p;private final File arquivo;
    private final Map<PosicaoBloco,Defesa> defesas=new HashMap<>();
    private final Map<PosicaoBloco,BlockDisplay> capas=new HashMap<>();
    private boolean sujo;private int passo;
    public Defesas(ReinosPlugin p){
        this.p=p;arquivo=new File(p.getDataFolder(),"defesas.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(arquivo);
        for(String k:y.getKeys(false))try{var s=y.getConfigurationSection(k);if(s==null)continue;Defesa d=new Defesa(s.getString("reino"));d.camuflagem=s.getString("camuflagem");d.armadilha=s.getString("armadilha");d.proxima=s.getLong("proxima");defesas.put(PosicaoBloco.ler(k),d);}catch(RuntimeException e){p.getLogger().warning("Defesa inválida preservada em backup: "+k);}
    }
    private static PosicaoBloco pos(Block b){return new PosicaoBloco(b.getWorld().getUID(),b.getX(),b.getY(),b.getZ());}
    private Block bloco(PosicaoBloco b){World w=Bukkit.getWorld(b.mundo());return w==null||!w.isChunkLoaded(b.x()>>4,b.z()>>4)?null:w.getBlockAt(b.x(),b.y(),b.z());}
    private Dados.Reino dono(Block b){return p.reinos.reinoEm(b.getWorld().getName(),b.getX(),b.getZ());}
    private boolean podeInstalar(Player pl,Block b){Dados.Reino r=dono(b),meu=p.armazem.reinoDe(pl.getUniqueId());return meu!=null&&r==meu&&!p.noSpawnProtegido(b.getLocation())&&p.aventura.jogando(pl);}
    private void retirar(PosicaoBloco pos){defesas.remove(pos);BlockDisplay capa=capas.remove(pos);if(capa!=null)capa.remove();sujo=true;}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void instalar(PlayerInteractEvent e){
        if(e.getAction()!=Action.RIGHT_CLICK_BLOCK||e.getHand()!=EquipmentSlot.HAND||e.getClickedBlock()==null)return;
        Player pl=e.getPlayer();String id=p.itensSistemas.id(e.getItem());if(id==null||!id.equals("lente_camuflagem")&&!id.startsWith("armadilha_"))return;
        e.setCancelled(true);Block b=e.getClickedBlock();if(!podeInstalar(pl,b)||b.getType().isAir()||b.isLiquid()){pl.sendMessage("Instale num bloco do seu próprio reino, fora do spawn.");return;}
        Dados.Reino r=dono(b);PosicaoBloco chave=pos(b);
        if(!defesas.containsKey(chave)&&defesas.values().stream().filter(d->Objects.equals(d.reino,r.id)).count()>=Math.max(1,p.getConfig().getInt("defesas.maximo-por-reino",64))){pl.sendMessage("Limite de defesas/camuflagens do reino atingido.");return;}
        Defesa d=defesas.getOrDefault(chave,new Defesa(r.id));
        if(id.equals("lente_camuflagem")){
            ItemStack off=pl.getInventory().getItemInOffHand();
            if(!off.getType().isOccluding()||!off.getType().isSolid()||!off.getType().isBlock()||p.itensSistemas.id(off)!=null){pl.sendMessage("Segure um bloco sólido e opaco na mão secundária, como pedra ou tábuas.");return;}
            d.camuflagem=off.getType().createBlockData().getAsString();off.subtract(1);pl.getInventory().setItemInOffHand(off);
            BlockDisplay anterior=capas.remove(chave);if(anterior!=null)anterior.remove();
            pl.sendMessage("Camuflagem aplicada. O bloco real e seu conteúdo foram preservados. /reino camuflagem remover");
        }else{
            if(!b.getType().isSolid()||!b.getRelative(BlockFace.UP).isPassable()){pl.sendMessage("A armadilha precisa de piso sólido com espaço acima.");return;}
            if(d.armadilha!=null){pl.sendMessage("Este piso já tem uma armadilha. Use /reino defesas remover mirando nele.");return;}
            d.armadilha=id;ItemStack usado=pl.getInventory().getItemInMainHand();usado.subtract(1);pl.getInventory().setItemInMainHand(usado);
            pl.sendMessage("Defesa armada. Não atinge moradores/aliados; jogadores neutros estão protegidos pelas regras de guerra. /reino defesas");
        }
        defesas.put(chave,d);sujo=true;salvar();
    }
    /** Alvos identificados pelo dono real, mesmo que ele esteja offline. */
    private boolean inimigo(Defesa d,LivingEntity alvo){
        Dados.Reino r=p.armazem.reinos.get(d.reino);if(r==null||!alvo.isValid()||alvo.isDead()||alvo.isInvulnerable()||alvo instanceof Mannequin||alvo instanceof ArmorStand)return false;
        if(alvo instanceof Player pl){if(pl.getGameMode()==GameMode.CREATIVE||pl.getGameMode()==GameMode.SPECTATOR||p.reinos.temAcesso(pl.getUniqueId(),r))return false;return p.combate.entreReinos(r,p.armazem.reinoDe(pl.getUniqueId()));}
        UUID invocador=Invocacoes.dono(alvo);if(invocador!=null)return p.combate.entreReinos(r,p.armazem.reinoDe(invocador));
        if(alvo instanceof Tameable t&&t.getOwner()!=null)return p.combate.entreReinos(r,p.armazem.reinoDe(t.getOwner().getUniqueId()));
        String reino=p.vida.reinoDe(alvo);if(reino!=null)return p.combate.entreReinos(r,p.armazem.reinos.get(reino));
        return alvo instanceof Enemy&&p.getConfig().getBoolean("defesas.contra-monstros",true);
    }
    public void tique(){
        passo++;long agora=System.currentTimeMillis();
        for(var entrada:new ArrayList<>(defesas.entrySet())){
            PosicaoBloco pos=entrada.getKey();Defesa d=entrada.getValue();Block b=bloco(pos);BlockDisplay capa=capas.get(pos);
            if(b==null){if(capa!=null){capa.remove();capas.remove(pos);}continue;}
            if(b.getType().isAir()||b.isLiquid()||!Objects.equals(d.reino,dono(b)==null?null:dono(b).id)){retirar(pos);continue;}
            if(d.camuflagem!=null&&(capa==null||!capa.isValid())){
                try{BlockData aparencia=Bukkit.createBlockData(d.camuflagem);BlockDisplay visual=b.getWorld().spawn(b.getLocation(),BlockDisplay.class,v->{v.setBlock(aparencia);v.setPersistent(false);v.setInvulnerable(true);v.setViewRange(.75f);v.setTransformationMatrix(new Matrix4f().translate(-.001f,-.001f,-.001f).scale(1.002f));});capas.put(pos,visual);}catch(IllegalArgumentException erro){d.camuflagem=null;sujo=true;}
            }
            if(d.armadilha==null||d.proxima>agora)continue;
            for(Entity en:b.getWorld().getNearbyEntities(b.getLocation().add(.5,1,.5),.85,.7,.85)){
                if(!(en instanceof LivingEntity alvo)||!inimigo(d,alvo))continue;
                d.proxima=agora+10000;sujo=true;
                switch(d.armadilha){
                    case "armadilha_laco" -> {alvo.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,40,8));b.getWorld().playSound(b.getLocation(),Sound.BLOCK_CHAIN_PLACE,1,.7f);}
                    case "armadilha_estacas" -> {alvo.damage(4);b.getWorld().playSound(b.getLocation(),Sound.BLOCK_POINTED_DRIPSTONE_HIT,1,.8f);}
                    case "armadilha_alarme" -> {var reino=p.armazem.reinos.get(d.reino);if(reino!=null)for(UUID id:reino.membros){Player membro=Bukkit.getPlayer(id);if(membro!=null){membro.sendMessage(Component.text("⚠ Alarme: invasor em "+b.getX()+", "+b.getY()+", "+b.getZ(),NamedTextColor.RED));membro.playSound(membro.getLocation(),Sound.BLOCK_BELL_USE,1,1);}}}
                    default -> {}
                }
                break;
            }
        }
        if(sujo&&passo%6==0)salvar();
    }
    public void comando(Player pl,String modo,String acao){
        Dados.Reino r=p.armazem.reinoDe(pl.getUniqueId());if(r==null){pl.sendMessage("Você não tem reino.");return;}
        if("remover".equalsIgnoreCase(acao)){
            Block b=pl.getTargetBlockExact(5);if(b==null||!podeInstalar(pl,b))return;PosicaoBloco pos=pos(b);Defesa d=defesas.get(pos);if(d==null)return;
            if("camuflagem".equals(modo)){d.camuflagem=null;BlockDisplay capa=capas.remove(pos);if(capa!=null)capa.remove();}
            else if(d.armadilha!=null){ItensSistemas.entregar(pl,p.itensSistemas.criar(d.armadilha));d.armadilha=null;}
            if(d.armadilha==null&&d.camuflagem==null)retirar(pos);sujo=true;salvar();pl.sendMessage("Removido sem alterar o bloco original.");return;
        }
        pl.sendMessage("Defesas de "+r.nome+": "+defesas.values().stream().filter(d->Objects.equals(d.reino,r.id)&&d.armadilha!=null).count()+" armadilhas; "+defesas.values().stream().filter(d->Objects.equals(d.reino,r.id)&&d.camuflagem!=null).count()+" camuflagens. Recarga: 10s por armadilha.");
        for(var entrada:defesas.entrySet())if(Objects.equals(entrada.getValue().reino,r.id)){Block b=bloco(entrada.getKey());if(b!=null&&pl.getWorld().equals(b.getWorld())&&pl.getLocation().distanceSquared(b.getLocation())<48*48){pl.spawnParticle(Particle.END_ROD,b.getLocation().add(.5,1.1,.5),3,.2,.1,.2);pl.sendMessage(b.getX()+","+b.getY()+","+b.getZ()+": "+Objects.toString(entrada.getValue().armadilha,"camuflagem"));}}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)public void quebrar(BlockBreakEvent e){PosicaoBloco pos=pos(e.getBlock());Defesa d=defesas.get(pos);if(d!=null){if(d.armadilha!=null)ItensSistemas.entregar(e.getPlayer(),p.itensSistemas.criar(d.armadilha));retirar(pos);salvar();}}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)public void explosao(EntityExplodeEvent e){e.blockList().forEach(b->{if(defesas.containsKey(pos(b)))retirar(pos(b));});}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)public void explosao(BlockExplodeEvent e){e.blockList().forEach(b->{if(defesas.containsKey(pos(b)))retirar(pos(b));});}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)public void pistao(BlockPistonExtendEvent e){if(e.getBlocks().stream().anyMatch(b->defesas.containsKey(pos(b))))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)public void pistao(BlockPistonRetractEvent e){if(e.getBlocks().stream().anyMatch(b->defesas.containsKey(pos(b))))e.setCancelled(true);}
    public void salvar(){if(!sujo)return;YamlConfiguration y=new YamlConfiguration();defesas.forEach((pos,d)->{String k=pos.chave()+".";y.set(k+"reino",d.reino);y.set(k+"camuflagem",d.camuflagem);y.set(k+"armadilha",d.armadilha);y.set(k+"proxima",d.proxima);});try{br.reinos.dados.ArquivoAtomico.salvar(y,arquivo);sujo=false;}catch(IOException e){p.getLogger().severe("Falha ao salvar defesas: "+e.getMessage());}}
    public void desligar(){salvar();capas.values().forEach(Entity::remove);capas.clear();}
}
