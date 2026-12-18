package br.reinos.regras;
import java.util.Set;
/** Unidades de sangue, independentes de frames, cliques ou dano excedente de um abate. */
public final class SangueRegras {
    private SangueRegras() {}
    private static final Set<String> SEM_SANGUE=Set.of("ZOMBIE","HUSK","DROWNED","ZOMBIFIED_PIGLIN","ZOMBIE_VILLAGER","SKELETON","STRAY","BOGGED","WITHER_SKELETON","WITHER","PHANTOM","SKELETON_HORSE","ZOMBIE_HORSE","IRON_GOLEM","SNOW_GOLEM","BLAZE","BREEZE","MAGMA_CUBE","SLIME","VEX","ARMOR_STAND","MANNEQUIN");
    public static boolean fonteValida(String tipo,boolean invocado){return !invocado&&!SEM_SANGUE.contains(tipo);}
    public static double limitar(double valor){return Double.isFinite(valor)?Math.max(0,Math.min(100,valor)):0;}
    public static double consumo(double segundos,double duracaoMinutos,boolean voando,boolean dia){
        if(segundos<=0||!Double.isFinite(segundos))return 0;
        return segundos*(100/(Math.max(1,duracaoMinutos)*60)+(voando?(dia?0.35:0.20):0));
    }
    public static int extrair(double dano,double vida,double reserva,int capacidade){
        if(!Double.isFinite(dano)||!Double.isFinite(vida)||!Double.isFinite(reserva))return 0;
        return Math.max(0,(int)Math.floor(Math.min(Math.min(Math.max(0,dano),Math.max(0,vida))*5,Math.min(Math.max(0,reserva),Math.max(0,capacidade)))));
    }
}
