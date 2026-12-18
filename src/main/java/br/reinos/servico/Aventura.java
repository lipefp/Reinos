package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.*;
import br.reinos.regras.Mundo;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.inventory.Book;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;

public final class Aventura implements Listener,CommandExecutor,TabCompleter {
    public record Missao(String id,String titulo,String texto,String grupo,int xp,String antes,Material entrega,int quantidade){}
    private static Missao m(String id,String titulo,String texto,String grupo,int xp,String antes){return new Missao(id,titulo,texto,grupo,xp,antes,null,0);}
    public static final List<Missao> MISSOES=List.of(
        m("origem","Seu primeiro capítulo","Escolha raça e classe no Salão das Origens.","História",100,""),
        m("vizinho","Além da fronteira","Visite o território de um reino NPC.","História",120,"origem"),
        m("embaixada","Conheça seus vizinhos","Visite três reinos NPC diferentes.","História",240,"vizinho"),
        m("biomas4","Um mundo de caminhos","Explore quatro biomas diferentes fora do Salão.","Exploração",180,"origem"),
        m("biomas8","Cartógrafo do reino","Explore oito biomas diferentes.","Exploração",260,"biomas4"),
        m("profundezas","Debaixo das raízes","Desça abaixo da camada zero no mundo normal.","Exploração",200,"biomas4"),
        m("nether","Atravessar o fogo","Visite o Nether.","Exploração",250,"origem"),
        m("end","Além do horizonte","Visite o End.","Exploração",300,"nether"),
        m("cidadao","Um lugar para chamar de lar","Funde um reino ou entre no reino de um amigo.","Reino",180,"origem"),
        new Missao("madeira","Abrigos para o povo","Entregue 32 troncos de carvalho. Irão para o estoque do seu reino.","Reino",200,"cidadao",Material.OAK_LOG,32),
        new Missao("alimento","Pão para a vila","Entregue 16 pães para o estoque do reino.","Reino",200,"cidadao",Material.BREAD,16),
        new Missao("pedra","Bases de uma cidade","Entregue 64 pedregulhos para o estoque do reino.","Reino",240,"madeira",Material.COBBLESTONE,64),
        new Missao("ferro","A oficina desperta","Entregue 16 barras de ferro para o estoque do reino.","Reino",300,"pedra",Material.IRON_INGOT,16),
        m("mercado","A primeira negociação","Conclua uma compra ou venda com um reino NPC.","Diplomacia",200,"cidadao"),
        m("encomenda","Uma palavra cumprida","Cumpra uma missão de entrega de um reino NPC usando /diplomacia missao.","Diplomacia",300,"vizinho"),
        m("alianca","Pontes entre coroas","Faça parte de um reino com uma aliança ativa.","Diplomacia",280,"cidadao"),
        m("festa","Uma mesa para todos","Participe de um reino que esteja celebrando uma festa.","Reino",250,"alimento"),
        m("investigar","Nem tudo é o que parece","Conclua uma investigação usando /reino investigar.","Intrigas",250,"cidadao"),
        m("defesa","O portão resistiu","Faça parte de um reino que tenha repelido uma raid.","Reino",350,"cidadao"),
        m("vila","Da fogueira à praça","Seu reino alcança Vila.","Reino",250,"cidadao"),
        m("cidade","Entre pedra e comércio","Seu reino alcança Cidade.","Reino",350,"vila"),
        m("fortaleza","O peso da coroa","Seu reino alcança Fortaleza.","Reino",400,"cidade"),
        m("reino","Uma história construída juntos","Seu reino alcança Reino.","Reino",450,"fortaleza"),
        m("classe1","Primeiros ensinamentos","Use a primeira habilidade da classe três vezes, respeitando a recarga.","Classe",250,"origem"),
        m("classe2","Duas formas de servir","Use a segunda habilidade duas vezes.","Classe",300,"classe1"),
        m("classe3","Domínio do ofício","Use a terceira habilidade e invista ao menos três pontos na classe.","Classe",350,"classe2")
    );
    private final ReinosPlugin p;
    private final Map<UUID,Long> combate=new HashMap<>(), ultimaVisita=new HashMap<>();
    private final Map<String,Long> ultimoUso=new HashMap<>();
    private boolean sujo;
    /** Barra de XP temporária por jogador (some 6 s depois do último ganho). */
    private final Map<UUID,net.kyori.adventure.bossbar.BossBar> barras=new HashMap<>();
    private final Map<UUID,Integer> barraTarefa=new HashMap<>();
    /** Missões já avisadas como prontas nesta sessão (evita repetir o aviso a cada tique). */
    private final Map<UUID,Set<String>> avisadas=new HashMap<>();
    public Aventura(ReinosPlugin p){this.p=p;}
    public Dados.Jogador jogador(Player pl){return p.armazem.jogador(pl.getUniqueId(),pl.getName());}
    public boolean jogando(Player pl){Dados.Jogador j=p.armazem.jogadores.get(pl.getUniqueId());return j!=null&&j.escolheuOrigem()&&!p.salao.dentro(pl)&&pl.getGameMode()!=GameMode.CREATIVE&&pl.getGameMode()!=GameMode.SPECTATOR;}
    public boolean emCombate(Player pl){return combate.getOrDefault(pl.getUniqueId(),0L)>System.currentTimeMillis();}
    public void marcarCombate(Player pl){combate.put(pl.getUniqueId(),System.currentTimeMillis()+15000);}
    public double alcance(Player pl){Dados.Jogador j=jogador(pl);return j.classe==null?1:j.aventura.alcance(j.classe);}
    public double duracao(Player pl){Dados.Jogador j=jogador(pl);return j.classe==null?1:j.aventura.duracao(j.classe);}
    private int maiorNivel(){return p.armazem.jogadores.values().stream().mapToInt(j->j.aventura.nivel()).max().orElse(1);}
    private void mensagem(Player pl,String t){pl.sendMessage(Component.text(t,NamedTextColor.GOLD));}
    public void ganhou(Player pl,int anterior,int xp){
        if(xp<=0)return;
        Progresso a=jogador(pl).aventura;sujo=true;
        mensagem(pl,"+"+xp+" XP de aventura");
        if(a.nivel()>anterior){
            mensagem(pl,"Nível pessoal "+a.nivel()+"! Veja seus pontos em /talentos.");pl.playSound(pl.getLocation(),Sound.ENTITY_PLAYER_LEVELUP,.6f,1.1f);
            Dados.Jogador j=jogador(pl);
            if(j.classe!=null)for(int k=1;k<=3;k++)if(br.reinos.regras.Regras.NIVEL_PESSOAL_HABILIDADE[k-1]>anterior&&br.reinos.regras.Regras.NIVEL_PESSOAL_HABILIDADE[k-1]<=a.nivel())
                mensagem(pl,"✦ Habilidade liberada: "+j.classe.habilidades[k-1]+" ("+Classe.COMANDOS[k-1]+"). /habilidades");
        }
        barra(pl,a);
    }
    private void barra(Player pl,Progresso a){
        int n=a.nivel();float prog;String txt;
        if(n>=Progresso.NIVEL_MAXIMO){prog=1f;txt="Nível pessoal 20 (máximo)";}
        else{int de=Progresso.limiar(n),ate=Progresso.limiar(n+1);prog=Math.max(0f,Math.min(1f,(a.xp-de)/(float)Math.max(1,ate-de)));txt="Nível pessoal "+n+" · "+a.xp+"/"+ate+" XP"+(a.descanso>0?" · descanso "+a.descanso:"");}
        UUID id=pl.getUniqueId();
        net.kyori.adventure.bossbar.BossBar b=barras.computeIfAbsent(id,k->net.kyori.adventure.bossbar.BossBar.bossBar(Component.empty(),0f,net.kyori.adventure.bossbar.BossBar.Color.YELLOW,net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10));
        b.name(Component.text(txt,NamedTextColor.GOLD));b.progress(prog);pl.showBossBar(b);
        Integer antiga=barraTarefa.remove(id);if(antiga!=null)Bukkit.getScheduler().cancelTask(antiga);
        barraTarefa.put(id,Bukkit.getScheduler().runTaskLater(p,()->{barraTarefa.remove(id);Player o=Bukkit.getPlayer(id);if(o!=null)o.hideBossBar(b);},120L).getTaskId());
    }
    public void atividade(Player pl,String fonte){if(!jogando(pl))return;Progresso a=jogador(pl).aventura;int n=a.nivel();double mult=(p.arvore==null?1.0:1.0+p.arvore.bonus(pl).bonusXp)*(p.monumentos==null?1.0:p.monumentos.multXpAventura(pl))*(p.casamentoBuffs==null?1.0:p.casamentoBuffs.multXpConjuge(pl))*(p.senado==null?1.0:p.senado.multXpAventura())*(p.pets==null?1.0:p.pets.multXpPet(pl));int base=(int)Math.round(20*mult);ganhou(pl,n,a.atividade(fonte,base,maiorNivel(),System.currentTimeMillis()));}
    public void evento(Player pl,String fonte){
        if(!jogando(pl))return;
        jogador(pl).aventura.contar(fonte);sujo=true;
        if(Set.of("mercado","encomenda","investigar").contains(fonte))atividade(pl,fonte);
    }
    public void habilidade(Player pl,int n){
        if(!jogando(pl)||n<1||n>3)return;
        Dados.Jogador j=jogador(pl);String chave=j.id+"_"+j.classe.name()+"_"+n;long agora=System.currentTimeMillis();
        if(agora<ultimoUso.getOrDefault(chave,0L))return;
        ultimoUso.put(chave,agora+10000);j.aventura.contar("uso_"+j.classe.name()+"_"+n);sujo=true;
    }
    public void tique(){
        for(Player pl:Bukkit.getOnlinePlayers()){
            if(!jogando(pl))continue;
            long agora=System.currentTimeMillis();if(agora<ultimaVisita.getOrDefault(pl.getUniqueId(),0L))continue;
            ultimaVisita.put(pl.getUniqueId(),agora+1500);
            Dados.Jogador j=jogador(pl);Progresso a=j.aventura;
            String bioma="bioma_"+pl.getLocation().getBlock().getBiome().getKey().toString().replace(':','_');
            if(a.locais.size()<100&&a.locais.add(bioma))sujo=true;
            if(pl.getWorld().getEnvironment()==World.Environment.NORMAL&&pl.getY()<0)sujo|=a.locais.add("profundezas");
            if(pl.getWorld().getEnvironment()==World.Environment.NETHER)sujo|=a.locais.add("nether");
            if(pl.getWorld().getEnvironment()==World.Environment.THE_END)sujo|=a.locais.add("end");
            Dados.Reino r=p.reinos.reinoEm(pl.getWorld().getName(),pl.getLocation().getBlockX(),pl.getLocation().getBlockZ());
            if(r!=null&&r.npc&&a.locais.size()<100)sujo|=a.locais.add("npc_"+r.id);
            Missao m=missao(a.acompanhada);
            if(m!=null&&!a.concluidas.contains(m.id())&&liberada(j,m)&&pronta(pl,m))pl.sendActionBar(Component.text("Missão pronta: "+m.titulo()+" — /missoes",NamedTextColor.GOLD));
            Set<String> ja=avisadas.computeIfAbsent(pl.getUniqueId(),k->new HashSet<>());
            for(Missao x:MISSOES){
                if(ja.contains(x.id())||a.concluidas.contains(x.id())||!liberada(j,x)||!pronta(pl,x))continue;
                ja.add(x.id());
                pl.sendMessage(Component.text("✔ Missão pronta: "+x.titulo()+" (+"+x.xp()+" XP) ",NamedTextColor.GOLD).append(botao("[Concluir]","/missoes concluir "+x.id())));
                pl.playSound(pl.getLocation(),Sound.BLOCK_NOTE_BLOCK_CHIME,.6f,1.4f);
            }
        }
    }
    public void salvar(){if(sujo){p.armazem.salvar();sujo=false;}}
    public void fechar(){for(Player pl:Bukkit.getOnlinePlayers())jogador(pl).aventura.saiuEm=System.currentTimeMillis();}
    @EventHandler(priority=EventPriority.MONITOR) public void entrou(PlayerJoinEvent e){jogador(e.getPlayer()).aventura.entrar(System.currentTimeMillis());sujo=true;}
    @EventHandler(priority=EventPriority.MONITOR) public void saiu(PlayerQuitEvent e){jogador(e.getPlayer()).aventura.saiuEm=System.currentTimeMillis();ultimaVisita.remove(e.getPlayer().getUniqueId());avisadas.remove(e.getPlayer().getUniqueId());barras.remove(e.getPlayer().getUniqueId());Integer t=barraTarefa.remove(e.getPlayer().getUniqueId());if(t!=null)Bukkit.getScheduler().cancelTask(t);sujo=true;p.armazem.salvar();}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void dano(EntityDamageByEntityEvent e){
        if(e.getFinalDamage()<=0)return;
        if(e.getEntity() instanceof Player pl)marcarCombate(pl);
        Player at=e.getDamager() instanceof Player pl?pl:e.getDamager() instanceof Projectile pr&&pr.getShooter() instanceof Player pl?pl:null;
        if(at!=null)marcarCombate(at);
    }
    @EventHandler(priority=EventPriority.MONITOR) public void morte(EntityDeathEvent e){
        Player pl=e.getEntity().getKiller();if(pl==null||!(e.getEntity() instanceof Monster)||p.vida.papel(e.getEntity())!=null)return;
        String motivo=e.getEntity().getEntitySpawnReason().name();
        if(Set.of("NATURAL","CHUNK_GEN","REINFORCEMENTS").contains(motivo))atividade(pl,"combate");
    }
    public static Missao missao(String id){return MISSOES.stream().filter(m->m.id().equals(id)).findFirst().orElse(null);}
    public boolean liberada(Dados.Jogador j,Missao m){return m.antes().isEmpty()||j.aventura.concluidas.contains(m.antes());}
    public int progresso(Player pl,Missao m){
        Dados.Jogador j=jogador(pl);Progresso a=j.aventura;Dados.Reino r=p.armazem.reinoDe(j.id);
        if(m.entrega()!=null)return estoque(pl,m.entrega());
        return switch(m.id()){
            case "origem"->j.escolheuOrigem()?1:0;
            case "vizinho","embaixada"->(int)a.locais.stream().filter(s->s.startsWith("npc_")).count();
            case "biomas4","biomas8"->(int)a.locais.stream().filter(s->s.startsWith("bioma_")).count();
            case "profundezas","nether","end"->a.locais.contains(m.id())?1:0;
            case "cidadao"->r!=null?1:0;
            case "alianca"->r!=null&&p.armazem.reinos.values().stream().anyMatch(o->!r.id.equals(o.id)&&p.armazem.relacao(r.id,o.id)==Mundo.Relacao.ALIANCA)?1:0;
            case "festa"->r!=null&&r.festaAte>p.armazem.agora()?1:0;
            case "defesa"->r!=null&&r.raidVencidaEm>0?1:0;
            case "vila","cidade","fortaleza","reino"->r==null?0:r.nivel;
            case "classe1"->j.classe==null?0:a.contador("uso_"+j.classe.name()+"_1");
            case "classe2"->j.classe==null?0:a.contador("uso_"+j.classe.name()+"_2");
            case "classe3"->j.classe!=null&&Arrays.stream(a.arvore(j.classe)).sum()>=3?a.contador("uso_"+j.classe.name()+"_3"):0;
            default->a.contador(m.id());
        };
    }
    public static int objetivo(Missao m){if(m.entrega()!=null)return m.quantidade();return switch(m.id()){case "embaixada","classe1","cidade"->3;case "biomas4","fortaleza"->4;case "biomas8"->8;case "vila","classe2"->2;case "reino"->5;default->1;};}
    public boolean pronta(Player pl,Missao m){return progresso(pl,m)>=objetivo(m)&&(m.entrega()==null||p.armazem.reinoDe(pl.getUniqueId())!=null);}
    private int estoque(Player pl,Material mat){ItemStack base=new ItemStack(mat);int qtd=0;for(ItemStack it:pl.getInventory().getStorageContents())if(it!=null&&it.isSimilar(base))qtd+=it.getAmount();return qtd;}
    public boolean concluir(Player pl,String id){
        Missao m=missao(id);Dados.Jogador j=jogador(pl);Progresso a=j.aventura;
        if(m==null||!jogando(pl)||a.concluidas.contains(id)||!liberada(j,m)||!pronta(pl,m)){mensagem(pl,"Missão indisponível, já concluída ou com objetivo pendente. /missoes");return false;}
        if(m.entrega()!=null){
            int restante=m.quantidade();ItemStack base=new ItemStack(m.entrega());
            for(int i=0;i<pl.getInventory().getStorageContents().length&&restante>0;i++){
                ItemStack it=pl.getInventory().getItem(i);if(it==null||!it.isSimilar(base))continue;
                int tirar=Math.min(restante,it.getAmount());ItemStack novo=it.clone();novo.setAmount(it.getAmount()-tirar);pl.getInventory().setItem(i,novo.isEmpty()?null:novo);restante-=tirar;
            }
            p.reinos.depositar(p.armazem.reinoDe(j.id),br.reinos.regras.Regras.categoria(m.entrega().name()),m.quantidade());
        }
        a.concluir(id);int nivel=a.nivel();double mult=(p.arvore==null?1.0:1.0+p.arvore.bonus(pl).bonusXp)*(p.monumentos==null?1.0:p.monumentos.multXpAventura(pl))*(p.casamentoBuffs==null?1.0:p.casamentoBuffs.multXpConjuge(pl))*(p.senado==null?1.0:p.senado.multXpAventura())*(p.pets==null?1.0:p.pets.multXpPet(pl));int xpFinal=(int)Math.round(m.xp()*mult);ganhou(pl,nivel,a.conceder(xpFinal,maiorNivel()));
        mensagem(pl,"Missão concluída: "+m.titulo());p.armazem.salvar();return true;
    }
    private static Component botao(String texto,String cmd){return Component.text(texto,NamedTextColor.DARK_GREEN).clickEvent(ClickEvent.runCommand(cmd));}
    public void livro(Player pl){
        Dados.Jogador j=jogador(pl);Progresso a=j.aventura;List<Component> paginas=new ArrayList<>();
        paginas.add(Component.text("CRÔNICAS DE REINOS\n\n",NamedTextColor.DARK_RED)
            .append(Component.text("Nível pessoal "+a.nivel()+"/20\nXP: "+a.xp+"\nDescanso: "+a.descanso+" XP\nMissões: "+a.concluidas.stream().filter(k->missao(k)!=null).count()+"/"+MISSOES.size()+"\n\n",NamedTextColor.BLACK))
            .append(botao("[Minha classe]\n","/talentos")).append(botao("[Meu poder racial]\n","/poder info"))
            .append(Component.text("\nVire as páginas. Clique em acompanhar ou concluir.\nNão há prazo diário.",NamedTextColor.BLACK)));
        for(Missao m:MISSOES){
            boolean fim=a.concluidas.contains(m.id()),aberta=liberada(j,m);String status=fim?"Concluída":!aberta?"Requer: "+Objects.requireNonNull(missao(m.antes())).titulo():Math.min(objetivo(m),progresso(pl,m))+" / "+objetivo(m);
            Component pg=Component.text(m.grupo()+"\n",NamedTextColor.DARK_RED).append(Component.text(m.titulo()+"\n\n"+m.texto()+"\n\n"+status+"\n"+m.xp()+" XP\n",NamedTextColor.BLACK));
            if(!fim&&aberta)pg=pg.append(botao("[Acompanhar]\n","/missoes acompanhar "+m.id())).append(botao("[Concluir]","/missoes concluir "+m.id()));
            paginas.add(pg);
        }
        paginas.add(Component.text("PROVA DE CLASSE\n\nUse a habilidade 1 três vezes e a 2 duas vezes nesta classe; invista dois pontos.\n\nA prova libera especializações a partir do nível pessoal 10.\n\n",NamedTextColor.BLACK).append(botao("[Concluir prova]","/talentos prova")));
        pl.openBook(Book.book(Component.text("Crônicas de REINOS"),Component.text("REINOS"),paginas));
    }
    public static String[] nomes(Classe c){return switch(c){
        case GUERREIRO->new String[]{"Disciplina de batalha","Presença na linha de frente","Fôlego de aço"};
        case BERSERKER->new String[]{"Ritmo da fúria","Área de devastação","Ímpeto duradouro"};
        case PALADINO->new String[]{"Disciplina sagrada","Aura abrangente","Proteção duradoura"};
        case CAVALEIRO->new String[]{"Cadência da cavalaria","Domínio de campo","Fôlego de campanha"};
        case ARQUEIRO->new String[]{"Ritmo de disparo","Campo de tiro","Controle do campo"};
        case CACADOR->new String[]{"Instinto ágil","Território de caça","Laço persistente"};
        case LADINO->new String[]{"Reflexos furtivos","Oportunidade distante","Furtividade prolongada"};
        case ASSASSINO->new String[]{"Execução ágil","Alcance da emboscada","Veneno persistente"};
        case MAGO->new String[]{"Fluxo arcano","Expansão arcana","Encantos prolongados"};
        case NECROMANTE->new String[]{"Ritual ágil","Influência sombria","Servidão prolongada"};
        case DRUIDA->new String[]{"Ciclo da natureza","Círculo verde","Vínculo duradouro"};
        case XAMA->new String[]{"Cadência ritual","Círculo dos totens","Totens duradouros"};
        case CLERIGO->new String[]{"Prece serena","Alcance da bênção","Bênção prolongada"};
        case BARDO->new String[]{"Compasso vivo","Música abrangente","Última nota"};
        case ALQUIMISTA->new String[]{"Preparo eficiente","Mistura expansiva","Fórmula persistente"};
        case ENGENHEIRO->new String[]{"Mecanismo eficiente","Área de operação","Construção duradoura"};
    };}
    private record Talentos(UUID dono,Classe classe) implements InventoryHolder {public Inventory getInventory(){throw new UnsupportedOperationException();}}
    private ItemStack item(Material mat,String nome,String...linhas){ItemStack it=new ItemStack(mat);it.editMeta(meta->{meta.displayName(Component.text(nome,NamedTextColor.GOLD));meta.lore(Arrays.stream(linhas).map(s->Component.text(s,NamedTextColor.GRAY)).toList());});return it;}
    public void talentos(Player pl){
        if(p.arvore!=null){p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.RACA);return;}
        talentosClassicos(pl);
    }
    public void talentosClassicos(Player pl){
        Dados.Jogador j=jogador(pl);if(j.classe==null){mensagem(pl,"Escolha uma classe primeiro.");return;}
        Progresso a=j.aventura;String[] nomes=nomes(j.classe);Inventory inv=Bukkit.createInventory(new Talentos(j.id,j.classe),27,br.reinos.menu.Menus.titulo(br.reinos.menu.Menus.TALENTOS,j.classe.nome+" · talentos"));
        inv.setItem(4,item(Material.EXPERIENCE_BOTTLE,"Nível "+a.nivel()+" · "+a.pontos(j.classe)+" pontos", "1 ponto a cada 2 níveis; até 10 por classe.","Seus talentos são guardados ao trocar de classe."));
        String[] efeitos={"-4% de recarga por ponto (máximo 12%).","+5% de alcance/área por ponto (máximo 15%).","+10% de duração por ponto (máximo 30%)."};
        for(int i=0;i<3;i++)inv.setItem(10+i*3,item(new Material[]{Material.CLOCK,Material.SPYGLASS,Material.REDSTONE}[i],nomes[i]+" "+a.arvore(j.classe)[i]+"/3",efeitos[i],"Clique para investir 1 ponto."));
        inv.setItem(21,item(Material.ENCHANTED_BOOK,"Especialização: Disciplina","-5% adicional de recarga.","Requer nível 10, prova da classe e 1 ponto.","Atual: "+a.especializacoes.getOrDefault(j.classe.name(),"nenhuma")));
        inv.setItem(22,item(Material.NETHER_STAR,"Voltar à Árvore de Habilidades","Abrir a árvore completa de 4 ramos","(Raça, Classe, Combate e Império)."));
        inv.setItem(23,item(Material.COMPASS,"Especialização: Versatilidade","+5% adicional de alcance e duração.","Requer nível 10, prova da classe e 1 ponto."));
        inv.setItem(18,item(Material.WRITABLE_BOOK,"Prova da classe","Use habilidade 1 três vezes e a 2 duas.","Invista 2 pontos. Clique para concluir."));
        inv.setItem(26,item(Material.GRINDSTONE,"Redistribuir pontos","Devolve os pontos desta classe.","Disponível fora de combate; mantém recargas."));pl.openInventory(inv);
    }
    private void investir(Player pl,int ramo){Dados.Jogador j=jogador(pl);if(!emCombate(pl)&&j.aventura.treinar(j.classe,ramo)){mensagem(pl,"Talento aprendido: "+nomes(j.classe)[ramo]);p.armazem.salvar();}else mensagem(pl,"Faltam pontos, talento no máximo ou você está em combate.");}
    private void especializar(Player pl,String tipo){Dados.Jogador j=jogador(pl);if(!emCombate(pl)&&j.aventura.especializar(j.classe,tipo)){mensagem(pl,"Especialização escolhida: "+tipo);p.armazem.salvar();}else mensagem(pl,"Requer prova desta classe, nível 10, ponto disponível e estar fora de combate.");}
    private void prova(Player pl){Dados.Jogador j=jogador(pl);Progresso a=j.aventura;String id="prova_"+j.classe.name();
        if(a.concluidas.contains(id)){mensagem(pl,"Você já concluiu a prova desta classe.");return;}
        if(a.contador("uso_"+j.classe.name()+"_1")<3||a.contador("uso_"+j.classe.name()+"_2")<2||Arrays.stream(a.arvore(j.classe)).sum()<2){mensagem(pl,"Use a habilidade 1 três vezes, a 2 duas e invista dois pontos nesta classe.");return;}
        a.concluir(id);p.armazem.salvar();mensagem(pl,"Prova de "+j.classe.nome+" concluída! Especialização disponível a partir do nível 10.");
    }
    private void redefinir(Player pl){Dados.Jogador j=jogador(pl);if(emCombate(pl)){mensagem(pl,"Espere sair de combate para redistribuir pontos.");return;}Arrays.fill(j.aventura.arvore(j.classe),0);j.aventura.especializacoes.remove(j.classe.name());p.armazem.salvar();mensagem(pl,"Pontos devolvidos. As recargas continuam valendo.");}
    @EventHandler public void clique(InventoryClickEvent e){if(!(e.getView().getTopInventory().getHolder() instanceof Talentos h))return;e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player pl)||!h.dono().equals(pl.getUniqueId())||e.getRawSlot()<0||e.getRawSlot()>=27)return;if(!jogando(pl)||jogador(pl).classe!=h.classe())return;int slot=e.getRawSlot();if(slot==22&&p.arvore!=null){Bukkit.getScheduler().runTask(p,()->p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.CLASSE));return;}if(slot==10||slot==13||slot==16)investir(pl,(slot-10)/3);else if(slot==21||slot==23)especializar(pl,slot==21?"disciplina":"versatilidade");else if(slot==18)prova(pl);else if(slot==26)redefinir(pl);Bukkit.getScheduler().runTask(p,()->{if(pl.isOnline()&&pl.getOpenInventory().getTopInventory().getHolder() instanceof Talentos)talentosClassicos(pl);});}
    @EventHandler public void arrastar(InventoryDragEvent e){if(e.getView().getTopInventory().getHolder() instanceof Talentos)e.setCancelled(true);}
    @Override public boolean onCommand(CommandSender s,Command cmd,String label,String[] args){
        if(!(s instanceof Player pl)){s.sendMessage("Use dentro do jogo.");return true;}
        if(!jogando(pl)){mensagem(pl,"Conclua sua origem e use estes comandos fora do Salão, em sobrevivência.");return true;}
        String c=cmd.getName();Dados.Jogador j=jogador(pl);
        if(c.equals("missoes")){
            if(args.length>=2&&args[0].equalsIgnoreCase("concluir"))concluir(pl,args[1]);
            else if(args.length>=2&&args[0].equalsIgnoreCase("acompanhar")&&missao(args[1])!=null){j.aventura.acompanhada=args[1];p.armazem.salvar();mensagem(pl,"Acompanhando: "+missao(args[1]).titulo());}
            else livro(pl);
        }else if(c.equals("nivel")){mensagem(pl,"Nível pessoal "+j.aventura.nivel()+"/20 · XP "+j.aventura.xp+(j.aventura.nivel()<20?"/"+Progresso.limiar(j.aventura.nivel()+1):" (máximo)")+" · descanso "+j.aventura.descanso+" · pontos árvore "+j.aventura.pontosArvoreLivres()+" · clássicos "+j.aventura.pontos(j.classe));}
        else if(args.length==0)talentos(pl);
        else if(args[0].equalsIgnoreCase("raca")&&p.arvore!=null)p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.RACA);
        else if(args[0].equalsIgnoreCase("classe")&&p.arvore!=null)p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.CLASSE);
        else if(args[0].equalsIgnoreCase("combate")&&p.arvore!=null)p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.COMBATE);
        else if(args[0].equalsIgnoreCase("imperio")&&p.arvore!=null)p.arvore.abrir(pl,br.reinos.regras.ArvoreHabilidades.Ramo.IMPERIO);
        else if(args[0].equalsIgnoreCase("classicos"))talentosClassicos(pl);
        else if(args[0].equalsIgnoreCase("prova"))prova(pl);
        else if(args[0].equalsIgnoreCase("redefinir"))redefinir(pl);
        else if(args.length==2&&args[0].equalsIgnoreCase("especializar"))especializar(pl,args[1].toLowerCase(Locale.ROOT));
        else if(args.length==2&&args[0].equalsIgnoreCase("treinar")){int i=List.of("ritmo","alcance","controle").indexOf(args[1].toLowerCase(Locale.ROOT));if(i>=0)investir(pl,i);else mensagem(pl,"Use /talentos treinar ritmo|alcance|controle");}
        else mensagem(pl,"/talentos [raca|classe|combate|imperio|classicos | treinar ritmo|alcance|controle | prova | especializar disciplina|versatilidade | redefinir]");
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){List<String> op=List.of();if(c.getName().equals("missoes"))op=args.length==1?List.of("acompanhar","concluir"):MISSOES.stream().map(Missao::id).toList();if(c.getName().equals("talentos"))op=args.length==1?List.of("raca","classe","combate","imperio","classicos","treinar","prova","especializar","redefinir"):args[0].equalsIgnoreCase("treinar")?List.of("ritmo","alcance","controle"):args[0].equalsIgnoreCase("especializar")?List.of("disciplina","versatilidade"):List.of();String prefixo=args.length==0?"":args[args.length-1].toLowerCase(Locale.ROOT);return op.stream().filter(v->v.startsWith(prefixo)).toList();}
}
