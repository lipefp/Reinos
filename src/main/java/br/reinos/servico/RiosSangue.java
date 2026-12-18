package br.reinos.servico;
import br.reinos.ReinosPlugin;
import br.reinos.regras.PosicaoBloco;
import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Levelled;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.joml.Matrix4f;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;

/** Água vanilla identificada como sangue. A camada visual é localizada; água comum não muda. */
public final class RiosSangue implements Listener {
    private record Celula(UUID dono,String reino,boolean fonte,int volume){}
    private final ReinosPlugin p;private final File arquivo;
    private final Map<PosicaoBloco,Celula> celulas=new LinkedHashMap<>();
    private final Map<PosicaoBloco,ItemDisplay> visuais=new HashMap<>();
    private boolean sujo;private int passos;
    public RiosSangue(ReinosPlugin p){
        this.p=p;arquivo=new File(p.getDataFolder(),"sangue-rios.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(arquivo);
        for(String chave:y.getKeys(false))try{var s=y.getConfigurationSection(chave);if(s!=null)celulas.put(PosicaoBloco.ler(chave),new Celula(UUID.fromString(s.getString("dono")),s.getString("reino"),s.getBoolean("fonte"),Math.max(0,Math.min(100,s.getInt("volume")))));}catch(RuntimeException e){p.getLogger().warning("Célula de sangue inválida preservada no backup: "+chave);}
    }
    private static PosicaoBloco pos(Block b){return new PosicaoBloco(b.getWorld().getUID(),b.getX(),b.getY(),b.getZ());}
    private Block bloco(PosicaoBloco b){World w=Bukkit.getWorld(b.mundo());return w==null||!w.isChunkLoaded(b.x()>>4,b.z()>>4)?null:w.getBlockAt(b.x(),b.y(),b.z());}
    private boolean acesso(Player pl,Block b){return !p.noSpawnProtegido(b.getLocation())&&p.reinos.temAcesso(pl.getUniqueId(),p.reinos.reinoEm(b.getWorld().getName(),b.getX(),b.getZ()));}
    private String reino(Block b){var r=p.reinos.reinoEm(b.getWorld().getName(),b.getX(),b.getZ());return r==null?null:r.id;}
    private boolean limite(Celula c){int max=Math.max(1,p.getConfig().getInt("sangue.rio-maximo-por-dono",256));return celulas.size()<Math.max(1,p.getConfig().getInt("sangue.rio-maximo-global",2048))&&celulas.values().stream().filter(v->v.dono.equals(c.dono)).count()<max;}
    private void remover(PosicaoBloco pos){celulas.remove(pos);ItemDisplay visual=visuais.remove(pos);if(visual!=null)visual.remove();sujo=true;}
    private void volume(PosicaoBloco pos,int novo){Celula c=celulas.get(pos);if(c==null)return;if(novo<=0){Block b=bloco(pos);if(b!=null&&b.getType()==Material.WATER)b.setType(Material.AIR);remover(pos);}else{celulas.put(pos,new Celula(c.dono,c.reino,c.fonte,novo));sujo=true;}}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void usar(PlayerInteractEvent e){
        if((e.getAction()!=Action.RIGHT_CLICK_BLOCK&&e.getAction()!=Action.RIGHT_CLICK_AIR)||e.getHand()==null)return;
        Player pl=e.getPlayer();ItemStack item=e.getItem();if(item==null)return;
        String id=p.itensSistemas.id(item);Block b=e.getClickedBlock();
        if("balde_sangue".equals(id)){
            // Agachar com frasco na outra mão enche um frasco sem desperdiçar o balde.
            if(e.getHand()==EquipmentSlot.HAND&&pl.isSneaking()&&pl.getInventory().getItemInOffHand().getType()==Material.GLASS_BOTTLE){
                e.setCancelled(true);int v=p.itensSistemas.sangue(item);if(v<25){pl.sendMessage("Faltam 25 de sangue para encher um frasco.");return;}
                ItemStack frascos=pl.getInventory().getItemInOffHand();frascos.subtract(1);pl.getInventory().setItemInOffHand(frascos);ItensSistemas.entregar(pl,p.itensSistemas.criar("frasco_sangue",25));
                pl.getInventory().setItemInMainHand(v==25?new ItemStack(Material.BUCKET):p.itensSistemas.criar(id,v-25));return;
            }
            if(b==null)return;
            e.setCancelled(true);if(p.itensSistemas.sangue(item)!=100){pl.sendMessage("É preciso um balde cheio (100) para criar uma fonte. Agache com um frasco na outra mão para separar sangue.");return;}
            Block destino=b.getRelative(e.getBlockFace());if(!destino.getType().isAir()||!acesso(pl,destino)||p.salao.dentro(pl))return;
            Celula celula=new Celula(pl.getUniqueId(),reino(destino),true,100);if(!limite(celula)){pl.sendMessage("Limite de sangue colocado atingido. Recolha fontes antigas.");return;}
            BlockState antes=destino.getState();destino.setType(Material.WATER,true);
            BlockPlaceEvent evento=new BlockPlaceEvent(destino,antes,b,item,pl,true,e.getHand());Bukkit.getPluginManager().callEvent(evento);
            if(evento.isCancelled()||!evento.canBuild()){antes.update(true,false);return;}
            celulas.put(pos(destino),celula);sujo=true;
            pl.getInventory().setItem(e.getHand(),new ItemStack(Material.BUCKET));salvar();return;
        }
        // Frascos e baldes vazios também reconhecem a fonte ao mirar o líquido.
        if(item.getType()==Material.BUCKET||item.getType()==Material.GLASS_BOTTLE){
            Block alvo=b;if(alvo==null||!celulas.containsKey(pos(alvo))){var raio=pl.rayTraceBlocks(5,FluidCollisionMode.ALWAYS);if(raio!=null&&raio.getHitBlock()!=null)alvo=raio.getHitBlock();}
            if(alvo!=null&&celulas.containsKey(pos(alvo))){e.setCancelled(true);coletar(pl,alvo,e.getHand(),item);}
        }
    }
    private void coletar(Player pl,Block b,EquipmentSlot mao,ItemStack vazio){
        PosicaoBloco chave=pos(b);Celula c=celulas.get(chave);if(c==null||!acesso(pl,b))return;
        if(!c.fonte){pl.sendMessage("Recolha o sangue na fonte, não na correnteza.");return;}
        boolean balde=vazio.getType()==Material.BUCKET;int qtd=balde?c.volume:Math.min(25,c.volume);
        if(qtd<=0)return;
        ItemStack cheio=p.itensSistemas.criar(balde?"balde_sangue":"frasco_sangue",qtd);
        if(vazio.getAmount()>1){vazio.subtract(1);pl.getInventory().setItem(mao,vazio);ItensSistemas.entregar(pl,cheio);}else pl.getInventory().setItem(mao,cheio);
        volume(chave,c.volume-qtd);salvar();
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void balde(PlayerBucketFillEvent e){
        Block b=e.getBlockClicked();if(!celulas.containsKey(pos(b)))b=e.getBlock();
        if(!celulas.containsKey(pos(b)))return;e.setCancelled(true);
        ItemStack item=e.getPlayer().getInventory().getItem(e.getHand());if(item.getType()==Material.BUCKET)coletar(e.getPlayer(),b,e.getHand(),item);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void fluir(BlockFromToEvent e){
        Celula c=celulas.get(pos(e.getBlock()));if(c==null)return;Block destino=e.getToBlock();PosicaoBloco chave=pos(destino);
        if(celulas.containsKey(chave))return;
        if(destino.getType()==Material.WATER||!destino.getType().isAir()||!destino.getWorld().isChunkLoaded(destino.getX()>>4,destino.getZ()>>4)
                ||p.noSpawnProtegido(destino.getLocation())||!Objects.equals(c.reino,reino(destino))||!limite(c)){e.setCancelled(true);return;}
        // Reserva antes de o vanilla espalhar: várias faces no mesmo tick também respeitam o teto.
        celulas.put(chave,new Celula(c.dono,c.reino,false,0));sujo=true;
        Bukkit.getScheduler().runTask(p,()->{Block atual=bloco(chave);if(atual!=null&&atual.getType()!=Material.WATER)remover(chave);});
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)public void fonteNova(BlockFormEvent e){
        if(e.getNewState().getType()!=Material.WATER)return;
        if(celulas.containsKey(pos(e.getBlock()))||Arrays.stream(new BlockFace[]{BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST}).anyMatch(f->celulas.containsKey(pos(e.getBlock().getRelative(f)))))e.setCancelled(true);
    }
    public void tique(){
        passos++;
        for(var entrada:new ArrayList<>(celulas.entrySet())){
            PosicaoBloco pos=entrada.getKey();Block b=bloco(pos);ItemDisplay v=visuais.get(pos);
            if(b==null){if(v!=null){v.remove();visuais.remove(pos);}continue;}
            if(b.getType()!=Material.WATER){remover(pos);continue;}
            boolean perto=b.getWorld().getNearbyPlayers(b.getLocation(),48).stream().anyMatch(Player::isOnline);
            if(!perto){if(v!=null){v.remove();visuais.remove(pos);}continue;}
            if(v==null||!v.isValid()){
                ItemStack item=new ItemStack(Material.PAPER);item.setData(DataComponentTypes.ITEM_MODEL,Key.key("reinos","fluidos/sangue"));
                v=b.getWorld().spawn(b.getLocation(),ItemDisplay.class,d->{d.setItemStack(item);d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);d.setPersistent(false);d.setInvulnerable(true);d.setViewRange(.75f);});visuais.put(pos,v);
            }
            int nivel=b.getBlockData() instanceof Levelled l?l.getLevel():0;
            float altura=b.getRelative(BlockFace.UP).getType()==Material.WATER||nivel>=8?1:(8-nivel)/9f;
            v.setTransformationMatrix(new Matrix4f().translate(.5f,altura/2f,.5f).scale(1.002f,altura+.002f,1.002f));
        }
        if(sujo&&passos%40==0)salvar();
    }
    public void salvar(){
        if(!sujo)return;YamlConfiguration y=new YamlConfiguration();
        celulas.forEach((pos,c)->{String k=pos.chave()+".";y.set(k+"dono",c.dono.toString());y.set(k+"reino",c.reino);y.set(k+"fonte",c.fonte);y.set(k+"volume",c.volume);});
        try{br.reinos.dados.ArquivoAtomico.salvar(y,arquivo);sujo=false;}catch(IOException e){p.getLogger().severe("Falha ao salvar rios de sangue: "+e.getMessage());}
    }
    public void desligar(){salvar();visuais.values().forEach(Entity::remove);visuais.clear();}
}
