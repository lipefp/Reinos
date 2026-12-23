package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados.Reino;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Piloto opt-in. Postos de nível 1; nunca gera construções ou altera blocos. */
public final class Colonia implements Listener,CommandExecutor {
    private final ReinosPlugin p;
    private final File arquivo;
    private YamlConfiguration dados;
    private boolean leituraFalhou;
    private final Map<String,List<Posto>> cache=new HashMap<>();
    private final Map<UUID,Location> cantos=new HashMap<>();
    private static final int MAX_POSTOS=24,MAX_ZONAS=16;
    enum Tipo {
        LENHADOR(Material.FLETCHING_TABLE,32,"Lenhador","ARVORE"),
        FAZENDA(Material.COMPOSTER,16,"Fazendeiro","COLHEITA"),
        COLETA(Material.BARREL,24,"Coletor","COLHEITA","FRUTO"),
        PEDREIRA(Material.STONECUTTER,16,"Minerador","PEDREIRA"),
        CACA(Material.SMOKER,48,"Caçador","CACA"),
        FORJA(Material.SMITHING_TABLE,9,"Ferreiro","FORJA");
        final Material bloco;final int lado;final String nome;final Set<String> tarefas;
        Tipo(Material bloco,int lado,String nome,String... tarefas){this.bloco=bloco;this.lado=lado;this.nome=nome;this.tarefas=Set.of(tarefas);}
    }
    record Posto(String id,Tipo tipo,Location bloco,Area area,int indice){}
    public Colonia(ReinosPlugin p){
        this.p=p;arquivo=new File(p.getDataFolder(),"colonia.yml");
        dados=new YamlConfiguration();
        if(arquivo.exists())try{dados.load(arquivo);}catch(Exception e){leituraFalhou=true;p.getLogger().severe("colonia.yml ilegível: trabalho livre bloqueado; corrija o arquivo antes de editar.");}
    }
    private String raiz(Reino r){return "reinos."+r.id;}
    private boolean geral(){return p.getConfig().getBoolean("colonia.ativa",false);}
    public boolean ativa(Reino r){return geral()&&r!=null&&!r.npc&&(leituraFalhou||dados.getBoolean(raiz(r)+".ativa",false));}
    private Set<String> chaves(String path){var s=dados.getConfigurationSection(path);return s==null?Set.of():s.getKeys(false);}
    private Area area(String path){
        List<Integer> v=dados.getIntegerList(path);
        return v.size()==6?Area.entre(v.get(0),v.get(1),v.get(2),v.get(3),v.get(4),v.get(5)):null;
    }
    private List<Integer> coords(Area a){return List.of(a.minX(),a.minY(),a.minZ(),a.maxX(),a.maxY(),a.maxZ());}
    private List<Posto> postos(Reino r){
        if(cache.containsKey(r.id))return cache.get(r.id);
        var lista=new ArrayList<Posto>();String base=raiz(r)+".postos";
        for(String id:chaves(base))try{
            String k=base+"."+id;Tipo t=Tipo.valueOf(dados.getString(k+".tipo",""));
            Location l=dados.getLocation(k+".bloco");Area a=area(k+".area");
            if(l!=null&&l.getWorld()!=null&&a!=null)lista.add(new Posto(id,t,l,a,dados.getInt(k+".indice",-1)));
        }catch(RuntimeException e){p.getLogger().warning("Posto inválido: "+id);}
        List<Posto> resultado=List.copyOf(lista);cache.put(r.id,resultado);return resultado;
    }
    private boolean dentro(Reino r,Location l){
        return l!=null&&l.getWorld()!=null&&l.getWorld().getName().equals(r.mundo)
            &&p.reinos.reinoEm(r.mundo,l.getBlockX(),l.getBlockZ())==r;
    }
    private boolean dentro(Reino r,World w,Area a){
        if(a.minY()<w.getMinHeight()||a.maxY()>=w.getMaxHeight())return false;
        for(int x=a.minX();x<=a.maxX();x++)for(int z=a.minZ();z<=a.maxZ();z++)
            if(!dentro(r,new Location(w,x,a.minY(),z)))return false;
        return true;
    }
    private boolean contem(Area a,Location l){return a.contem(l.getBlockX(),l.getBlockY(),l.getBlockZ());}
    private boolean proibida(Reino r,Location l){
        for(String id:chaves(raiz(r)+".proibidas")){
            Area a=area(raiz(r)+".proibidas."+id);if(a!=null&&contem(a,l))return true;
        }return false;
    }
    private Posto designado(Reino r,Mob m){
        int idx=m.getPersistentDataContainer().getOrDefault(p.vida.kIndice,PersistentDataType.INTEGER,-1);
        return postos(r).stream().filter(t->t.indice()==idx&&idx>=0).findFirst().orElse(null);
    }
    private boolean valido(Posto t){
        Location l=t.bloco();return l.getWorld().isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4)
            &&l.getBlock().getType()==t.tipo().bloco;
    }
    private String profissao(Mob m){return m.customName()==null?"":PlainTextComponentSerializer.plainText().serialize(m.customName());}
    public boolean permite(Reino r,Mob m,String tarefa,Location l){
        if(!ativa(r))return true;
        if("PATRULHA".equals(tarefa)||"ESPIAR".equals(tarefa))return true;
        Posto t=designado(r,m);
        return t!=null&&valido(t)&&profissao(m).contains(t.tipo().nome)&&t.tipo().tarefas.contains(tarefa)
            &&dentro(r,l)&&l.getWorld().equals(t.bloco().getWorld())&&contem(t.area(),l)&&!proibida(r,l);
    }
    public boolean temPosto(Reino r,Mob m){return !ativa(r)||designado(r,m)!=null;}
    public Area areaDe(Reino r,Mob m){Posto t=designado(r,m);return t==null?null:t.area();}
    public Location blocoDe(Reino r,Mob m){Posto t=designado(r,m);return t==null?null:t.bloco().clone();}
    private boolean salvar(String antes){
        cache.clear();
        try{
            Files.createDirectories(arquivo.toPath().getParent());
            Path tmp=Files.createTempFile(arquivo.toPath().getParent(),"colonia-", ".tmp");
            try{dados.save(tmp.toFile());Files.move(tmp,arquivo.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            finally{Files.deleteIfExists(tmp);}
            return true;
        }catch(IOException e){
            var restaurado=new YamlConfiguration();
            try{restaurado.loadFromString(antes);dados=restaurado;}catch(Exception ex){p.getLogger().severe("Falha restaurando colônia em memória.");}
            p.getLogger().warning("Falha salvando colônia: "+e.getMessage());return false;
        }
    }
    private boolean msg(CommandSender s,String m){s.sendMessage("§6[Colônia] §r"+m);return true;}
    private boolean persistir(Player pl,String antes,String ok){return msg(pl,salvar(antes)?ok:"Falha ao salvar; alteração revertida.");}
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] a){
        if(!(s instanceof Player pl))return msg(s,"Use no jogo.");
        Reino r=p.armazem.reinoDe(pl.getUniqueId());
        if(r==null||r.npc||!pl.getUniqueId().equals(r.dono))return msg(s,"Somente o soberano do próprio reino.");
        if(!geral())return msg(s,"Módulo desativado na configuração.");
        if(leituraFalhou)return msg(s,"Arquivo colonia.yml ilegível; restaure o backup e reinicie.");
        if(p.vida.racaDo(r).name().equals("TRITAO"))return msg(s,"Postos submersos ainda não disponíveis.");
        String base=raiz(r), antes=dados.saveToString(), sub=a.length==0?"lista":a[0].toLowerCase(Locale.ROOT);
        if(sub.equals("ativar")){dados.set(base+".ativa",true);return persistir(pl,antes,"Ativada. Cidadãos sem posto não coletam; registre os postos.");}
        if(sub.equals("desativar")){dados.set(base+".ativa",false);return persistir(pl,antes,"Desativada; trabalho antigo retomado.");}
        if(!ativa(r))return msg(s,"Use /colonia ativar.");
        String id=a.length>=2?a[1].toLowerCase(Locale.ROOT):"";
        List<Posto> todos=postos(r);
        Posto posto=todos.stream().filter(t->t.id().equals(id)).findFirst().orElse(null);
        if(sub.equals("lista")){
            msg(s,"/colonia posto <id> <tipo> | canto | area <id> | proibida <id> | contratar <id> <indice> | demitir <id> | remover <id> | cidadaos");
            msg(s,"Tipos: "+Arrays.toString(Tipo.values()));
            for(Posto t:todos)msg(s,t.id()+" • "+t.tipo()+" • "+t.bloco().getBlockX()+","+t.bloco().getBlockY()+","+t.bloco().getBlockZ()+" • cidadão "+t.indice());
            return true;
        }
        if(sub.equals("cidadaos")){
            for(Entity e:p.vida.entidades(r,"cidadao"))if(e instanceof Mob m)
                msg(s,m.getPersistentDataContainer().getOrDefault(p.vida.kIndice,PersistentDataType.INTEGER,-1)+" • "+profissao(m));
            return true;
        }
        if(sub.equals("canto")){
            if(!dentro(r,pl.getLocation()))return msg(s,"Marque dentro do reino.");
            cantos.put(pl.getUniqueId(),pl.getLocation().getBlock().getLocation());return msg(s,"Canto salvo. Vá ao outro canto e use /colonia area <id> ou /colonia proibida <id>.");
        }
        if(!id.matches("[a-z0-9_-]{1,24}"))return msg(s,"ID inválido.");
        String k=base+".postos."+id;
        if(sub.equals("posto")){
            if(posto!=null||todos.size()>=MAX_POSTOS||a.length!=3)return msg(s,"ID usado, limite ou sintaxe inválida.");
            Tipo tipo;try{tipo=Tipo.valueOf(a[2].toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){return msg(s,"Tipo inválido.");}
            if(tipo==Tipo.PEDREIRA||tipo==Tipo.CACA){if(r.nivel<2)return msg(s,"Exige reino nível 2.");}
            if(tipo==Tipo.FORJA&&r.nivel<3)return msg(s,"Exige reino nível 3.");
            Block b=pl.getTargetBlockExact(6);
            if(b==null||b.getType()!=tipo.bloco||!dentro(r,b.getLocation()))return msg(s,"Aponte para "+tipo.bloco+" dentro do próprio reino.");
            Location l=b.getLocation();
            int h=tipo.lado/2, y=l.getBlockY(), baixo=tipo==Tipo.PEDREIRA?24:3;
            Area ar=Area.entre(l.getBlockX()-h,y-baixo,l.getBlockZ()-h,l.getBlockX()+tipo.lado-h-1,y+8,l.getBlockZ()+tipo.lado-h-1);
            if(!dentro(r,l.getWorld(),ar)||todos.stream().anyMatch(t->t.area().sobrepoe(ar)))return msg(s,"Área padrão sai do reino ou sobrepõe posto. Use outro local.");
            dados.set(k+".tipo",tipo.name());dados.set(k+".bloco",l);dados.set(k+".area",coords(ar));dados.set(k+".indice",-1);
            return persistir(pl,antes,"Posto registrado. Contrate um cidadão compatível.");
        }
        if(sub.equals("area")||sub.equals("proibida")){
            Location l=cantos.get(pl.getUniqueId()), q=pl.getLocation().getBlock().getLocation();
            if(l==null||!l.getWorld().equals(q.getWorld()))return msg(s,"Marque o primeiro canto.");
            Area ar=Area.entre(l.getBlockX(),Math.min(l.getBlockY(),q.getBlockY()),l.getBlockZ(),q.getBlockX(),Math.max(l.getBlockY(),q.getBlockY())+8,q.getBlockZ());
            if(!ar.tamanhoValido(sub.equals("proibida")?96:posto==null?0:posto.tipo().lado,sub.equals("proibida")?96:40)||!dentro(r,q.getWorld(),ar))return msg(s,"Área inválida ou fora do reino.");
            if(sub.equals("area")){
                if(posto==null||!q.getWorld().equals(posto.bloco().getWorld())||!contem(ar,posto.bloco())||todos.stream().anyMatch(t->!t.id().equals(id)&&t.area().sobrepoe(ar)))return msg(s,"A área deve conter o posto e não sobrepor outro.");
                dados.set(k+".area",coords(ar));
            }else{
                String path=base+".proibidas";
                if(!chaves(path).contains(id)&&chaves(path).size()>=MAX_ZONAS)return msg(s,"Limite de zonas.");
                dados.set(path+"."+id,coords(ar));
            }
            cantos.remove(pl.getUniqueId());return persistir(pl,antes,"Área salva.");
        }
        if(sub.equals("liberar")){dados.set(base+".proibidas."+id,null);return persistir(pl,antes,"Zona removida.");}
        if(posto==null)return msg(s,"Posto não encontrado.");
        if(sub.equals("remover")||sub.equals("demitir")){
            dados.set(sub.equals("remover")?k:k+".indice",sub.equals("remover")?null:-1);
            return persistir(pl,antes,"Alteração salva; nenhum bloco removido.");
        }
        if(sub.equals("contratar")&&a.length==3){
            int idx;try{idx=Integer.parseInt(a[2]);}catch(NumberFormatException ex){return msg(s,"Índice inválido.");}
            if(idx<0||posto.indice()>=0||todos.stream().anyMatch(t->t.indice()==idx))return msg(s,"Vaga ocupada ou cidadão já contratado.");
            boolean ok=p.vida.entidades(r,"cidadao").stream().anyMatch(e->e instanceof Mob m&&m.getPersistentDataContainer().getOrDefault(p.vida.kIndice,PersistentDataType.INTEGER,-1)==idx&&profissao(m).contains(posto.tipo().nome));
            if(!ok)return msg(s,"Cidadão ausente ou profissão incompatível.");
            dados.set(k+".indice",idx);return persistir(pl,antes,"Cidadão contratado.");
        }
        return msg(s,"Use /colonia lista.");
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void quebrar(BlockBreakEvent e){
        Location l=e.getBlock().getLocation();Reino r=p.reinos.reinoEm(l.getWorld().getName(),l.getBlockX(),l.getBlockZ());
        if(ativa(r)&&postos(r).stream().anyMatch(t->t.bloco().equals(l))){
            e.setCancelled(true);msg(e.getPlayer(),"Remova o registro antes de quebrar o posto.");
        }
    }
    private static final class Prancheta implements InventoryHolder {
        final UUID dono; final String reino,posto; final Map<Integer,Integer> vagas=new HashMap<>();
        Inventory inv;
        Prancheta(UUID dono,String reino,String posto){this.dono=dono;this.reino=reino;this.posto=posto;}
        public Inventory getInventory(){return inv;}
    }
    private ItemStack item(Material tipo,String nome){
        ItemStack i=new ItemStack(tipo);var meta=i.getItemMeta();meta.displayName(Component.text(nome));i.setItemMeta(meta);return i;
    }
    private void prancheta(Player pl,Reino r,Posto t){
        Prancheta h=new Prancheta(pl.getUniqueId(),r.id,t.id());
        h.inv=Bukkit.createInventory(h,27,Component.text("Posto: "+t.id()));
        h.inv.setItem(4,item(t.tipo().bloco,t.tipo().nome+" • vaga "+(t.indice()<0?"livre":t.indice())));
        h.inv.setItem(22,item(Material.PAPER,"Área: "+t.area().minX()+","+t.area().minZ()+" até "+t.area().maxX()+","+t.area().maxZ()));
        if(t.indice()>=0)h.inv.setItem(26,item(Material.BARRIER,"Demitir cidadão "+t.indice()));
        else {
            Set<Integer> ocupados=new HashSet<>();for(Posto outro:postos(r))if(outro.indice()>=0)ocupados.add(outro.indice());
            int slot=9;
            for(Entity e:p.vida.entidades(r,"cidadao"))if(e instanceof Mob m&&slot<18&&profissao(m).contains(t.tipo().nome)){
                int idx=m.getPersistentDataContainer().getOrDefault(p.vida.kIndice,PersistentDataType.INTEGER,-1);
                if(idx<0||ocupados.contains(idx))continue;
                h.vagas.put(slot,idx);h.inv.setItem(slot++,item(Material.PLAYER_HEAD,"Contratar "+profissao(m)+" #"+idx));
            }
        }
        pl.openInventory(h.inv);
    }
    @EventHandler public void menu(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Prancheta h))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player pl)||!h.dono.equals(pl.getUniqueId()))return;
        Reino r=p.armazem.reinoDe(pl.getUniqueId());
        if(!ativa(r)||!r.id.equals(h.reino)||!pl.getUniqueId().equals(r.dono))return;
        String cmd=null;
        if(h.vagas.containsKey(e.getRawSlot()))cmd="colonia contratar "+h.posto+" "+h.vagas.get(e.getRawSlot());
        else if(e.getRawSlot()==26&&h.inv.getItem(26)!=null)cmd="colonia demitir "+h.posto;
        if(cmd!=null){String comando=cmd;Bukkit.getScheduler().runTask(p,()->{if(pl.isOnline()){pl.closeInventory();pl.performCommand(comando);}});}
    }
    @EventHandler public void arrastar(InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder() instanceof Prancheta)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void clique(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND||e.getAction()!=Action.RIGHT_CLICK_BLOCK||e.getClickedBlock()==null||e.getPlayer().isSneaking())return;
        Location l=e.getClickedBlock().getLocation();Reino r=p.reinos.reinoEm(l.getWorld().getName(),l.getBlockX(),l.getBlockZ());
        if(!ativa(r)||!e.getPlayer().getUniqueId().equals(r.dono))return;
        postos(r).stream().filter(t->t.bloco().equals(l)).findFirst().ifPresent(t->{
            e.setCancelled(true);prancheta(e.getPlayer(),r,t);
        });
    }
}
