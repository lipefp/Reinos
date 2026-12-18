package br.reinos.modelo;

import java.util.*;

/** Estado de aventura independente do nível vanilla e do nível do reino. */
public final class Progresso {
    public static final int NIVEL_MAXIMO=20;
    public static final long HORA=3600000L, JANELA=24*HORA;
    public int xp, descanso;
    public long saiuEm, janelaEm, recargaRacial;
    public int xpAtividades;
    public String acompanhada="origem";
    public final Set<String> concluidas=new HashSet<>(), locais=new HashSet<>();
    public final Map<String,Integer> contadores=new HashMap<>(), repeticoes=new HashMap<>();
    public final Map<String,int[]> talentos=new HashMap<>();
    public final Map<String,String> especializacoes=new HashMap<>();
    public final Map<String,Integer> nosArvore=new LinkedHashMap<>();
    public int pontosBonusArvore;
    public final Map<String,Long> recargasClasse=new HashMap<>();

    public static int limiar(int nivel) {
        int n=Math.max(1,Math.min(NIVEL_MAXIMO,nivel))-1;
        return 60*n+10*n*(n-1);
    }
    public int nivel(){int n=1;while(n<NIVEL_MAXIMO&&xp>=limiar(n+1))n++;return n;}
    public int[] arvore(Classe c){return talentos.computeIfAbsent(c.name(),k->new int[3]);}
    public int pontos(Classe c){return nivel()/2-Arrays.stream(arvore(c)).sum()-(especializacoes.containsKey(c.name())?1:0);}
    public boolean treinar(Classe c,int ramo){
        if(ramo<0||ramo>2||pontos(c)<=0||arvore(c)[ramo]>=3)return false;
        arvore(c)[ramo]++;return true;
    }
    public boolean especializar(Classe c,String tipo){
        if(nivel()<10||pontos(c)<=0||especializacoes.containsKey(c.name())||!concluidas.contains("prova_"+c.name())||!Set.of("disciplina","versatilidade").contains(tipo))return false;
        especializacoes.put(c.name(),tipo);return true;
    }
    public double recarga(Classe c){return 1-0.04*arvore(c)[0]-("disciplina".equals(especializacoes.get(c.name()))?.05:0);}
    public double alcance(Classe c){return 1+0.05*arvore(c)[1]+("versatilidade".equals(especializacoes.get(c.name()))?.05:0);}
    public double duracao(Classe c){return 1+0.10*arvore(c)[2]+("versatilidade".equals(especializacoes.get(c.name()))?.05:0);}
    /** Pontos totais da Árvore Expandida de Habilidades (2 no nível 1 até 21 no nível 20 + bônus do Bestiário). */
    public int pontosArvoreTotais(){return 1+nivel()+Math.max(0,pontosBonusArvore);}
    public int pontosArvoreGastos(){int s=0;for(int v:nosArvore.values())s+=Math.max(0,v);return s;}
    public int pontosArvoreLivres(){return Math.max(0,pontosArvoreTotais()-pontosArvoreGastos());}
    public int nivelNo(String id){return nosArvore.getOrDefault(id,0);}
    public void limparArvore(){nosArvore.clear();}
    public void entrar(long agora){
        if(saiuEm>0&&agora>saiuEm)descanso=(int)Math.min(240L,descanso+Math.min(48L,(agora-saiuEm)/HORA)*5L);
        saiuEm=0;
    }
    public int conceder(int base,int maiorNivel){
        if(base<=0||nivel()>=NIVEL_MAXIMO)return 0;
        base=Math.min(10000,base);
        int recuperacao=maiorNivel-nivel()>=3?base/2:0;
        int extra=Math.min(base,descanso),ganho=Math.min(limiar(NIVEL_MAXIMO)-xp,base+extra+recuperacao);
        descanso-=Math.min(extra,Math.max(0,ganho-base-recuperacao));xp+=ganho;return ganho;
    }
    public int atividade(String origem,int base,int maiorNivel,long agora){
        if(janelaEm<=0||agora-janelaEm>=JANELA){janelaEm=agora;xpAtividades=0;repeticoes.clear();}
        if(nivel()>=NIVEL_MAXIMO||base<=0)return 0;
        int vezes=repeticoes.getOrDefault(origem,0);if(vezes>=3)return 0;
        int pago=Math.min(120-xpAtividades,Math.min(30,base)/(1<<vezes));
        if(pago<=0)return 0;
        repeticoes.put(origem,vezes+1);xpAtividades+=pago;return conceder(pago,maiorNivel);
    }
    public void contar(String chave){contadores.merge(chave,1,(a,b)->Math.min(1000,a+b));}
    public int contador(String chave){return contadores.getOrDefault(chave,0);}
    public boolean concluir(String id){return concluidas.add(id);}
}
