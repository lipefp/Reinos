package br.reinos.servico;
import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import br.reinos.regras.Ampliacao;
import org.bukkit.*;
import org.bukkit.entity.*;
import java.util.*;

/** Pedido persistido, pago uma vez, executado por cidadãos presentes no mundo. */
public final class MateriaisObras {
    private final ReinosPlugin p;
    public MateriaisObras(ReinosPlugin p){this.p=p;}
    public static Map<String,Integer> receita(int alvo){return alvo<=1?Map.of("madeira",32,"pedra",16,"comida",16):Regras.recursosParaNivel(alvo);}
    public static Map<String,Integer> faltam(Dados.Reino r,int alvo){Map<String,Integer> falta=new TreeMap<>();receita(alvo).forEach((k,v)->{int n=v-r.estoque.getOrDefault(k,0);if(n>0)falta.put(k,n);});return falta;}
    public Map<String,Integer> faltamComBau(Dados.Reino r,int alvo){
        Map<String,Integer> falta=new TreeMap<>();
        receita(alvo).forEach((k,v)->{
            int tem=p.estoqueBau!=null?p.estoqueBau.totalDisponivel(r,k):r.estoque.getOrDefault(k,0);
            int n=v-tem;if(n>0)falta.put(k,n);
        });
        return falta;
    }
    public static boolean pagarInicial(Dados.Reino r){
        if(r.obraPagaAte>=r.nivel)return false;
        if(!faltam(r,r.nivel).isEmpty())return false;
        receita(r.nivel).forEach((k,v)->r.estoque.merge(k,-v,Integer::sum));r.obraPagaAte=r.nivel;return true;
    }
    public void solicitar(Dados.Reino r,boolean proximo){
        if(r.npc)return;
        if(r.casasConstruidas>0&&p.construtor.temProjeto(r))r.obraPagaAte=Math.max(r.obraPagaAte,r.nivel);
        r.obraAutomatica=true;r.pedidoObra=Math.max(r.ampliacaoAlvo,proximo?r.nivel+1:r.nivel);p.armazem.salvar();
    }
    public String estado(Dados.Reino r){
        if(r.ampliacaoAlvo>0)return "Ampliação para "+Regras.nomeNivel(r.ampliacaoAlvo)+": "+r.ampliacaoProgresso+"/"+Ampliacao.trabalhoNecessario(r.ampliacaoAlvo)+" serviços dos cidadãos; materiais já pagos. "+condicaoSocial(r);
        if(!automatica(r))return "Construções + objetivo do estágio + materiais + obra dos cidadãos. "+condicaoSocial(r)+". /reino requisitos";
        if(p.construtor.emObra(r))return "Construindo: "+p.construtor.estado(r);
        if(!r.obraAutomatica)return "Use /reino construir para iniciar o projeto da aldeia.";
        int alvo=r.pedidoObra>0?r.pedidoObra:r.nivel;
        if(r.obraPagaAte>=alvo)return "Projeto pago. "+p.construtor.estado(r)+". Para ampliar: /reino evoluir.";
        return "Projeto "+Regras.nomeNivel(alvo)+"; exige "+receita(alvo)+"; falta entregar "+faltam(r,alvo)+". /reino depositar";
    }
    public void tique(){for(Dados.Reino r:new ArrayList<>(p.armazem.reinos.values()))if(!r.npc&&r.obraAutomatica)processar(r);}
    /** Aldeia construída sozinha: só reinos NPC, a não ser que o config ligue também para jogadores. */
    public boolean automatica(Dados.Reino r){return r.npc||p.getConfig().getBoolean("construcoes.aldeia-automatica",false);}
    public String condicaoSocial(Dados.Reino r) {
        int precisa=Math.min(Ampliacao.populacao(r.nivel+1),Math.max(1,p.getConfig().getInt("cidadaos.fisicos-maximo",10)));
        int presentes=(p.vida.entidades(r,"cidadao").size()+p.vida.entidades(r,"guarda").size());
        return "Habitantes presentes "+presentes+"/"+precisa+"; lealdade "+r.lealdade+"/"+Ampliacao.lealdade(r.nivel+1);
    }
    private boolean povoPronto(Dados.Reino r) {
        int precisa=Math.min(Ampliacao.populacao(r.nivel+1),Math.max(1,p.getConfig().getInt("cidadaos.fisicos-maximo",10)));
        return r.lealdade>=Ampliacao.lealdade(r.nivel+1) && (p.vida.entidades(r,"cidadao").size()+p.vida.entidades(r,"guarda").size())>=precisa;
    }
    private void processar(Dados.Reino r){
        if(p.construtor.emObra(r))return;
        // A construção inicial mantém o projeto escolhido; ampliações não saltam o trabalho dos cidadãos.
        if(automatica(r)&&!r.aldeiaReal&&r.ampliacaoAlvo==0){
            if(r.obraPagaAte<r.nivel){if(!pagarInicial(r))return;p.armazem.salvar();}
            if(p.construtor.precisaConstruir(r)||!p.construtor.temProjeto(r)){p.construtor.construir(r,null);return;}
        }
        if(r.pedidoObra<=r.nivel || p.evolucao==null || !p.evolucao.liberado(r) || !povoPronto(r))return;
        if(r.ampliacaoAlvo==0){
            p.reinos.recolherParaEstoque(r);
            int alvo=r.nivel+1;
            if(p.estoqueBau!=null&&r.bauEstoque!=null&&faltamComBau(r,alvo).isEmpty()){
                receita(alvo).forEach((k,v)->{
                    int faltaNoVirtual=v-r.estoque.getOrDefault(k,0);
                    if(faltaNoVirtual>0){
                        int tirado=p.estoqueBau.retirar(r,k,faltaNoVirtual);
                        if(tirado>0)r.estoque.merge(k,tirado,Integer::sum);
                    }
                });
            }
            if(!Ampliacao.iniciar(r))return;
            p.armazem.salvar(); // pagamento e pedido no mesmo arquivo atômico
            avisar(r,"Materiais pagos. Cidadãos iniciaram os acabamentos e a vistoria das construções. O avanço fica salvo.");
        }
        if(r.ampliacaoAlvo!=r.nivel+1)return;
        var locais=p.evolucao.locaisDeObra(r);
        if(locais.isEmpty()){p.evolucao.examinar(r,ex->{});return;}
        int unidades=0,indice=0;
        for(Entity e:p.vida.entidades(r,"cidadao")) {
            if(!(e instanceof Mob m) || p.construtor.ocupadoEmObra(e.getUniqueId()) || !p.rotina.podeTrabalhar(e))continue;
            if(indice>=2)break;
            Location alvo=locais.get(Math.floorMod(r.ampliacaoProgresso/4+indice++,locais.size()));
            if(!alvo.getWorld().isChunkLoaded(alvo.getBlockX()>>4,alvo.getBlockZ()>>4))continue;
            boolean aquatico=p.vida.racaDo(r)==br.reinos.modelo.Raca.TRITAO;
            if(aquatico){alvo=p.rotina.localSubmerso(r,alvo);if(alvo==null)continue;}
            p.trabalho.esquecer(m.getUniqueId());
            // Reserva só até o próximo passo; não aprisiona um morador que precise buscar abrigo.
            p.construtor.reservar(m.getUniqueId());
            final UUID id=m.getUniqueId();
            Bukkit.getScheduler().runTaskLater(p,()->p.construtor.liberar(id),99L);
            if(m.getLocation().distanceSquared(alvo)>9){
                if(aquatico)p.rotina.moverNaAgua(m,alvo);else m.getPathfinder().moveTo(alvo,.65);
                continue;
            }
            m.getPathfinder().stopPathfinding();
            if(aquatico)p.rotina.pararNaAgua(m);
            m.lookAt(alvo);m.swingMainHand();p.corpos.balancar(m);
            m.getWorld().playSound(alvo,Sound.BLOCK_WOOD_HIT,.3f,1.1f);
            unidades++;
        }
        if(unidades==0)return;
        Ampliacao.trabalhar(r,unidades);
        if(Ampliacao.pronta(r)){
            p.evolucao.registrarNovaEtapa(r);
            Reinos.R res=p.reinos.evoluir(r);
            if(res.ok()){
                avisar(r,res.msg()+" Próxima etapa exige novas construções, objetivos e obra.");
                if(automatica(r)&&!r.aldeiaReal)p.construtor.construir(r,null);
            }
        }
        p.armazem.salvar();
    }
    private void avisar(Dados.Reino r,String msg){for(UUID id:r.membros){var pl=p.getServer().getPlayer(id);if(pl!=null)pl.sendMessage(msg);}}
}
