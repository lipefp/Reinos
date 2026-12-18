package br.reinos.dados;

import br.reinos.modelo.*;
import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

public final class ProgressoYaml {
    private ProgressoYaml(){}
    public static void carregar(ConfigurationSection s,Progresso a){
        if(s==null)return;
        a.xp=Math.max(0,Math.min(Progresso.limiar(20),s.getInt("xp")));
        a.descanso=Math.max(0,Math.min(240,s.getInt("descanso")));
        a.saiuEm=Math.max(0,s.getLong("saiuEm"));a.janelaEm=Math.max(0,s.getLong("janelaEm"));
        a.recargaRacial=Math.max(0,s.getLong("recargaRacial"));a.xpAtividades=Math.max(0,Math.min(120,s.getInt("xpAtividades")));
        a.acompanhada=s.getString("acompanhada","origem");
        a.concluidas.addAll(s.getStringList("concluidas"));a.locais.addAll(s.getStringList("locais"));
        for(String chave:List.of("contadores","repeticoes")){
            ConfigurationSection sub=s.getConfigurationSection(chave);if(sub==null)continue;
            Map<String,Integer> destino=chave.equals("contadores")?a.contadores:a.repeticoes;
            for(String k:sub.getKeys(false))destino.put(k,Math.max(0,Math.min(1000,sub.getInt(k))));
        }
        for(Classe c:Classe.values()){
            List<Integer> ranks=s.getIntegerList("talentos."+c.name());int[] n=a.arvore(c);
            for(int i=0;i<Math.min(3,ranks.size());i++)n[i]=Math.max(0,Math.min(3,ranks.get(i)));
            String esp=s.getString("especializacoes."+c.name());
            if(Set.of("disciplina","versatilidade").contains(esp==null?"":esp))a.especializacoes.put(c.name(),esp);
            if(a.pontos(c)<0){Arrays.fill(n,0);a.especializacoes.remove(c.name());}
        }
        ConfigurationSection cds=s.getConfigurationSection("recargasClasse");
        if(cds!=null)for(String k:cds.getKeys(false))a.recargasClasse.put(k,Math.max(0,cds.getLong(k)));
        a.pontosBonusArvore=Math.max(0,Math.min(10,s.getInt("pontosBonusArvore",0)));
        ConfigurationSection nos=s.getConfigurationSection("nosArvore");
        if(nos!=null){
            for(String k:nos.getKeys(false)){
                int v=Math.max(0,Math.min(5,nos.getInt(k)));
                if(v>0)a.nosArvore.put(k,v);
            }
            if(a.pontosArvoreGastos()>a.pontosArvoreTotais())a.nosArvore.clear();
        }
    }
    public static void salvar(ConfigurationSection s,Progresso a){
        s.set("xp",a.xp);s.set("descanso",a.descanso);s.set("saiuEm",a.saiuEm);s.set("janelaEm",a.janelaEm);
        s.set("recargaRacial",a.recargaRacial);s.set("xpAtividades",a.xpAtividades);s.set("acompanhada",a.acompanhada);
        s.set("concluidas",new ArrayList<>(new TreeSet<>(a.concluidas)));s.set("locais",new ArrayList<>(new TreeSet<>(a.locais)));
        a.contadores.forEach((k,v)->s.set("contadores."+k,v));a.repeticoes.forEach((k,v)->s.set("repeticoes."+k,v));
        for(Classe c:Classe.values()){int[] n=a.arvore(c);s.set("talentos."+c.name(),List.of(n[0],n[1],n[2]));}
        a.especializacoes.forEach((k,v)->s.set("especializacoes."+k,v));a.recargasClasse.forEach((k,v)->s.set("recargasClasse."+k,v));
        if(a.pontosBonusArvore>0)s.set("pontosBonusArvore",a.pontosBonusArvore);
        a.nosArvore.forEach((k,v)->{if(v>0)s.set("nosArvore."+k,v);});
    }
}
