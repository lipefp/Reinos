package br.reinos.servico;
import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
public final class Construtor implements org.bukkit.event.Listener {
    private final ReinosPlugin p;
    private final java.io.File arquivo;
    private final org.bukkit.configuration.file.YamlConfiguration registro;
    private final Set<String> emObra = new HashSet<>();
    private final Set<UUID> operarios = new HashSet<>();
    private final Set<String> alterados = new HashSet<>();
    private final Map<String,Integer> progresso = new HashMap<>();

    public Construtor(ReinosPlugin p) {
        this.p=p; arquivo=new java.io.File(p.getDataFolder(),"obras.yml");
        registro=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(arquivo);
        alterados.addAll(registro.getStringList("blocos-dos-jogadores"));
        Bukkit.getPluginManager().registerEvents(this,p);
        Bukkit.getScheduler().runTaskTimer(p,this::salvar,1200L,1200L);
    }
    public static int casasPara(int nivel) { return PlantaAldeia.casasPara(nivel); }
    static int[] posCasa(int i) { return PlantaAldeia.casa(i); }
    public static int[] posPedreira() { return new int[]{-20,17}; }
    public static int[] posFazenda() { return new int[]{8,18}; }
    public boolean emObra(Dados.Reino r) { return emObra.contains(r.id); }
    public boolean ocupadoEmObra(UUID id) { return operarios.contains(id); }
    /** Usado pelas obras dos trabalhadores (Evolucao): a rotina e o trabalho deixam o morador em paz enquanto ajuda. */
    public void reservar(UUID id) { operarios.add(id); }
    public void liberar(UUID id) { operarios.remove(id); }
    public String estado(Dados.Reino r) { return emObra(r)?progresso.getOrDefault(r.id,0)+"%":"sem obra"; }
    private String base(Dados.Reino r) { return "reinos."+r.id+"."; }
    private String identidade(Dados.Reino r) { return r.mundo+":"+r.x+","+r.y+","+r.z+":"+r.fundadoEm; }
    public boolean temProjeto(Dados.Reino r) { return registro.contains(base(r)+"nivel") && identidade(r).equals(registro.getString(base(r)+"identidade")); }
    public boolean precisaConstruir(Dados.Reino r) {
        if(r.aldeiaReal||emObra(r))return false;
        int concluido=temProjeto(r)?registro.getInt(base(r)+"nivel",0):0;
        // Existing 0.4.0 settlements are not demolished automatically on installation.
        return concluido>0 ? r.nivel>concluido : r.casasConstruidas<0;
    }
    private String chave(Block b) { return b.getWorld().getUID()+":"+b.getX()+","+b.getY()+","+b.getZ(); }
    @org.bukkit.event.EventHandler(priority=org.bukkit.event.EventPriority.MONITOR,ignoreCancelled=true)
    public void colocado(org.bukkit.event.block.BlockPlaceEvent e) { alterados.add(chave(e.getBlockPlaced())); }
    @org.bukkit.event.EventHandler(priority=org.bukkit.event.EventPriority.MONITOR,ignoreCancelled=true)
    public void quebrado(org.bukkit.event.block.BlockBreakEvent e) { alterados.add(chave(e.getBlock())); }
    public boolean protegidoDaColeta(Block b) {
        for(Dados.Reino r:p.armazem.reinos.values())if(Objects.equals(r.mundo,b.getWorld().getName())&&identidade(r).equals(registro.getString(base(r)+"identidade"))) {
            String pos=(b.getX()-r.x)+","+(b.getY()-r.y)+","+(b.getZ()-r.z);
            if(registro.contains(base(r)+"blocos."+pos))return true;
        }
        return false;
    }
    public void salvar() {
        registro.set("blocos-dos-jogadores",new ArrayList<>(alterados));
        try { br.reinos.dados.ArquivoAtomico.salvar(registro,arquivo); } catch(java.io.IOException e) { p.getLogger().log(Level.SEVERE,"Falha ao salvar obras",e); }
    }
    public void reconstruir(Dados.Reino r,Runnable fim) { planejar(r,fim,true); }
    public void construir(Dados.Reino r,Runnable fim) { planejar(r,fim,false); }
    private static final String[] FEITO_PELO_HOMEM={"PLANKS","BRICK","GLASS","DOOR","BED","TORCH","LANTERN","FENCE","WOOL","CARPET","SLAB","STAIRS","_WALL","CHEST","BARREL","CRAFTING","FURNACE","SMOKER","SIGN","CONCRETE","RAIL","LADDER","POLISHED","SMOOTH","CHISELED","CUT_","BOOKSHELF","HAY_BLOCK","DIRT_PATH","FARMLAND","COBBLESTONE","STRIPPED","BANNER","BELL","ANVIL","LECTERN","COMPOSTER","CAULDRON","PRESSURE_PLATE","BUTTON","LEVER","TRAPDOOR","CAMPFIRE","SHULKER","HOPPER","SPAWNER","TABLE","LOOM","STONECUTTER","GRINDSTONE","JUKEBOX","NOTE_BLOCK","CANDLE","POT","SCAFFOLDING","IRON_BARS","CHAIN","BEACON","_BLOCK_OF","OBSIDIAN"};
    /** Natural terrain (any vegetation, ores, mud, ice, clay...) may be replaced; anything built by hands is preserved. */
    static boolean natural(Material m) {
        if(m.isAir())return true;
        String n=m.name();
        if(n.endsWith("_LOG")||n.endsWith("_WOOD")&&!n.startsWith("STRIPPED"))return true;
        if(n.equals("MOSSY_COBBLESTONE"))return true;
        if(m==Material.CRYING_OBSIDIAN)return false;
        for(String f:FEITO_PELO_HOMEM)if(n.contains(f))return false;
        if(m==Material.GOLD_BLOCK||m==Material.IRON_BLOCK||m==Material.DIAMOND_BLOCK||m==Material.EMERALD_BLOCK||m==Material.NETHERITE_BLOCK)return false;
        return true;
    }
    private void planejar(Dados.Reino r,Runnable fim,boolean reformaManual) {
        World w=r.mundo==null?null:Bukkit.getWorld(r.mundo);
        if(w==null||r.aldeiaReal||!emObra.add(r.id))return;
        List<CompletableFuture<org.bukkit.Chunk>> carregados=new ArrayList<>();
        int alcance=r.versaoProjeto==4?48:36;
        for(int x=(r.x-alcance)>>4;x<=(r.x+alcance)>>4;x++)for(int z=(r.z-alcance)>>4;z<=(r.z+alcance)>>4;z++)carregados.add(w.getChunkAtAsync(x,z,true));
        CompletableFuture.allOf(carregados.toArray(new CompletableFuture[0])).thenRun(()->Bukkit.getScheduler().runTask(p,()->{
            List<org.bukkit.Chunk> tickets=new ArrayList<>();
            try {
                for(var futuro:carregados){var ch=futuro.join();if(!ch.getPluginChunkTickets().contains(p)){ch.addPluginChunkTicket(p);tickets.add(ch);}}
                int nivelAlvo=r.nivel;
                List<PlantaAldeia.Bloco> planta=new ArrayList<>(PlantaAldeia.desenhar(p.vida.racaDo(r),nivelAlvo,r.variacaoBase,r.sementeBase,r.ambienteBase,r.versaoProjeto));
                if(r.sementeBase!=null&&p.vida.racaDo(r)==Raca.TRITAO&&!TerrenoBase.submerso(w,r.x,r.y,r.z,planta))
                    throw new IllegalArgumentException("A aldeia atlante precisa ficar totalmente submersa; escolha um fundo mais profundo.");
                planta.removeIf(op -> r.y+op.y()<w.getMinHeight() || r.y+op.y()>=w.getMaxHeight());
                Map<String,BlockData> dados=new HashMap<>();
                for(var op:planta) dados.computeIfAbsent(op.estado(),Bukkit::createBlockData);
                Projeto projeto=projetar(r,planta,p.vida.racaDo(r),reformaManual);
                String prefixo=base(r);
                if(!identidade(r).equals(registro.getString(prefixo+"identidade")))registro.set("reinos."+r.id,null);
                registro.set(prefixo+"identidade",identidade(r));
                List<PlantaAldeia.Bloco> fila=projeto.blocos();
                Set<String> impedidos=projeto.preservados();
                if(!impedidos.isEmpty())p.getLogger().warning("Obra de "+r.nome+": áreas preservadas: "+impedidos);
                aplicar(w,r,nivelAlvo,fila,dados,tickets,impedidos.isEmpty(),fim);
            } catch(Exception ex){for(var ch:tickets)ch.removePluginChunkTicket(p);emObra.remove(r.id);p.getLogger().log(Level.SEVERE,"Plano inválido; nenhuma obra iniciada em "+r.nome,ex);}
        })).exceptionally(ex->{Bukkit.getScheduler().runTask(p,()->emObra.remove(r.id));p.getLogger().log(Level.SEVERE,"Falha ao carregar terreno de "+r.nome,ex);return null;});
    }
    public record Projeto(List<PlantaAldeia.Bloco> blocos,Set<String> preservados) { }
    /** Read-only resolved plan shared by client preview and construction, including foundations. */
    public Projeto projetar(Dados.Reino r,List<PlantaAldeia.Bloco> planta,Raca raca,boolean reformaManual) {
        World w=Bukkit.getWorld(r.mundo);
        if(w==null)throw new IllegalArgumentException("Mundo indisponível");
        Map<String,BlockData> dados=new HashMap<>();
        for(var op:planta) {
            if(r.y+op.y()<w.getMinHeight()||r.y+op.y()>=w.getMaxHeight())throw new IllegalArgumentException("Projeto fora da altura do mundo");
            if(!w.isChunkLoaded((r.x+op.x())>>4,(r.z+op.z())>>4))throw new IllegalArgumentException("Carregue o terreno antes de visualizar");
            dados.computeIfAbsent(op.estado(),Bukkit::createBlockData);
        }
        String prefixo=base(r);
        org.bukkit.configuration.ConfigurationSection antigos=identidade(r).equals(registro.getString(prefixo+"identidade"))?registro.getConfigurationSection(prefixo+"blocos"):null;
        Map<String,String> anteriores=new HashMap<>();
        if(antigos!=null)for(String k:antigos.getKeys(false))anteriores.put(k,antigos.getString(k));
        Set<String> impedidos=new HashSet<>();
        Map<String,PlantaAldeia.Bloco> alvos=new java.util.LinkedHashMap<>();
        for(var op:planta) alvos.put(op.pos(),op);
        // Remove only our previous state: edited and occupied blocks are preserved.
        List<PlantaAldeia.Bloco> fila=new ArrayList<>();
        for(var e:anteriores.entrySet())if(!alvos.containsKey(e.getKey())){
            String[] xyz=e.getKey().split(",");int x=Integer.parseInt(xyz[0]),y=Integer.parseInt(xyz[1]),z=Integer.parseInt(xyz[2]);
            Block b=w.getBlockAt(r.x+x,r.y+y,r.z+z);
            if(!alterados.contains(chave(b))&&b.getBlockData().getAsString().equals(e.getValue())&&!(b.getState() instanceof org.bukkit.block.Container))fila.add(new PlantaAldeia.Bloco(x,y,z,"air",registro.getString(prefixo+"grupos."+e.getKey(),"limpeza")));
        }
        for(var op:planta){
            Block b=w.getBlockAt(r.x+op.x(),r.y+op.y(),r.z+op.z());
            if(alterados.contains(chave(b))||p.trabalho.colocadoPorJogador(b)||b.getState() instanceof org.bukkit.block.Container c&&!c.getInventory().isEmpty())impedidos.add(op.grupo());
            String antes=anteriores.get(op.pos());
            if(antes!=null&&!b.getBlockData().getAsString().equals(antes)&&!b.getBlockData().equals(dados.get(op.estado())))impedidos.add(op.grupo());
            if(antes==null&&(org.bukkit.Tag.LOGS.isTagged(b.getType())||org.bukkit.Tag.LEAVES.isTagged(b.getType())))impedidos.add(op.grupo());
            if(antes==null&&!reformaManual&&!natural(b.getType())&&!b.getBlockData().equals(dados.get(op.estado())))impedidos.add(op.grupo());
        }
        // Probe below each footprint, not the canopy or an unrelated surface above a cave.
        for(var op:planta)if(op.y()==0&&!Set.of("air","water").contains(op.estado())) {
            int x=r.x+op.x(),z=r.z+op.z(),y=r.y-1;
            while(y>=w.getMinHeight()&&y>=r.y-12&&(w.getBlockAt(x,y,z).getType().isAir()||w.getBlockAt(x,y,z).getType()==Material.WATER))y--;
            if(y<w.getMinHeight()||y<r.y-12){impedidos.add(op.grupo());continue;}
            for(int yy=y+1;yy<r.y;yy++) {
                Block b=w.getBlockAt(x,yy,z);
                if(alterados.contains(chave(b))||b.getState() instanceof org.bukkit.block.Container)impedidos.add(op.grupo());
                fila.add(new PlantaAldeia.Bloco(op.x(),yy-r.y,op.z(),paleta(raca).base(),op.grupo()));
            }
        }
        fila.addAll(planta);
        fila.removeIf(op->impedidos.contains(op.grupo()));
        return new Projeto(List.copyOf(fila),Set.copyOf(impedidos));
    }
    private void aplicar(World w,Dados.Reino r,int nivelAlvo,List<PlantaAldeia.Bloco> fila,Map<String,BlockData> dados,List<org.bukkit.Chunk> tickets,boolean completo,Runnable fim) {
        int[] indice={0};int[] alteracoes={0};
        long periodo=Math.max(1,p.getConfig().getLong("construcoes.intervalo-ticks",4));
        int limite=Math.max(1,Math.min(2000,p.getConfig().getInt("construcoes.blocos-por-etapa",12)));
        String prefixo=base(r);
        List<UUID> equipe=new ArrayList<>();
        if(p.getConfig().getBoolean("construcoes.moradores-constroem",true))for(var e:p.vida.entidades(r,"cidadao"))if(e instanceof org.bukkit.entity.Mob&&equipe.size()<2){equipe.add(e.getUniqueId());operarios.add(e.getUniqueId());}
        for(UUID id:r.membros){var pl=Bukkit.getPlayer(id);if(pl!=null)pl.sendMessage(net.kyori.adventure.text.Component.text("Obras em "+r.nome+": melhorias de "+br.reinos.regras.Regras.nomeNivel(nivelAlvo)+" iniciadas. Os benefícios do nível já estão ativos."));}
        Bukkit.getScheduler().runTaskTimer(p,tarefa->{
            try {
                int visitados=0,mudados=0;
                while(indice[0]<fila.size()&&visitados++<2000&&mudados<limite){
                    var op=fila.get(indice[0]++);Block b=w.getBlockAt(r.x+op.x(),r.y+op.y(),r.z+op.z());
                    if(alterados.contains(chave(b)) || b.getType()==Material.BEDROCK)continue;
                    BlockData bd=dados.computeIfAbsent(op.estado(),Bukkit::createBlockData);
                    if(b.getState() instanceof org.bukkit.block.Container c&&!c.getInventory().isEmpty())continue;
                    if(!b.getBlockData().equals(bd)){b.setBlockData(bd,false);mudados++;alteracoes[0]++;}
                    registro.set(prefixo+"blocos."+op.pos(),bd.getAsString());
                    registro.set(prefixo+"grupos."+op.pos(),op.grupo());
                    if(op.estado().equals("air")){registro.set(prefixo+"blocos."+op.pos(),null);registro.set(prefixo+"grupos."+op.pos(),null);}
                }
                if(mudados>0)desenterrar(w,r);
                progresso.put(r.id,fila.isEmpty()?100:indice[0]*100/fila.size());
                if(indice[0]<fila.size()&&indice[0]>0&&p.getServer().getCurrentTick()%20<periodo){
                    var op=fila.get(indice[0]-1);var alvo=new org.bukkit.Location(w,r.x+op.x()+0.5,r.y+1,r.z+op.z()+0.5);
                    for(UUID id:equipe)if(Bukkit.getEntity(id) instanceof org.bukkit.entity.Mob mob){
                        if(p.rotina!=null&&!p.rotina.moverEmObra(r,mob,alvo))continue;
                        mob.getEquipment().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.IRON_AXE));
                        if(mob.getLocation().distanceSquared(alvo)<100){mob.swingMainHand();p.corpos.balancar(mob);}
                    }
                }
                if(indice[0]>=fila.size()){
                    tarefa.cancel();emObra.remove(r.id);progresso.remove(r.id);equipe.forEach(operarios::remove);tickets.forEach(ch->ch.removePluginChunkTicket(p));
                    registro.set(prefixo+"nivel",nivelAlvo);registro.set(prefixo+"completo",completo);registro.set(prefixo+"mundo",r.mundo);
                    r.casasConstruidas=casasPara(nivelAlvo);
                    if(nivelAlvo>=3&&r.pedreira==null){r.pedreira=(r.x-(r.versaoProjeto>=2?24:22))+","+r.y+","+(r.z+(r.versaoProjeto>=2?14:15));r.pedreiraFundo=Math.max(w.getMinHeight()+1,r.y-4);}
                    salvar();p.armazem.salvar();p.getLogger().info("Obra de "+r.nome+" concluída: "+alteracoes[0]+" blocos alterados; nível "+nivelAlvo+(completo?"":"; com áreas preservadas"));
                    if(fim!=null)fim.run();
                }
            }catch(Exception ex){tarefa.cancel();emObra.remove(r.id);equipe.forEach(operarios::remove);tickets.forEach(ch->ch.removePluginChunkTicket(p));salvar();p.getLogger().log(Level.SEVERE,"Obra pausada; será replanejada no reinício: "+r.nome,ex);}
        },1L,periodo);
    }
    /** Ninguém fica preso dentro da obra: quem ficou com pés ou cabeça num bloco sólido sobe para a superfície. */
    private void desenterrar(World w,Dados.Reino r){
        org.bukkit.Location c=new org.bukkit.Location(w,r.x+.5,r.y,r.z+.5);
        for(org.bukkit.entity.Entity e:w.getNearbyEntities(c,48,48,48)){
            if(!(e instanceof org.bukkit.entity.Player)&&p.vida.papel(e)==null)continue;
            if(!(e instanceof org.bukkit.entity.LivingEntity le))continue;
            Block pes=le.getLocation().getBlock(),cabeca=le.getEyeLocation().getBlock();
            if(pes.isPassable()&&cabeca.isPassable())continue;
            int x=pes.getX(),z=pes.getZ();
            int y=w.getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES)+1;
            org.bukkit.Location alvo=new org.bukkit.Location(w,x+.5,y,z+.5,le.getLocation().getYaw(),le.getLocation().getPitch());
            if(!(e instanceof org.bukkit.entity.Player)&&p.rotina!=null){
                Dados.Reino dono=p.armazem.reinos.get(p.vida.reinoDe(e));
                if(dono!=null){
                    org.bukkit.Location habitat=p.rotina.nascimento(dono,alvo);
                    if(habitat==null&&p.vida.racaDo(dono)==Raca.TRITAO)habitat=p.rotina.localSubmerso(dono,le.getLocation());
                    if(habitat!=null)alvo=habitat;
                    else if(p.vida.racaDo(dono)==Raca.TRITAO)continue;
                }
            }
            le.teleport(alvo);
            if(e instanceof org.bukkit.entity.Player pl)pl.sendActionBar(net.kyori.adventure.text.Component.text("Cuidado: obra em andamento em "+r.nome+"!"));
        }
    }
    static PaletaAldeia paleta(Raca r) { return PaletaAldeia.porRaca(r); }


}
