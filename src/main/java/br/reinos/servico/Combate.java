package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import org.bukkit.GameMode;
import org.bukkit.entity.*;

/** Mesma política para dano, controle e poderes de raça/classe. */
public final class Combate {
    private final ReinosPlugin p;
    public Combate(ReinosPlugin p){this.p=p;}
    public boolean aliado(Player a,Player b){return a.getUniqueId().equals(b.getUniqueId())||p.reinos.mesmoLado(a.getUniqueId(),b.getUniqueId());}
    public boolean pode(Player a,LivingEntity b){
        if(a==null||b==null||b.isDead()||!b.isValid()||b instanceof ArmorStand||b instanceof Mannequin||b.isInvulnerable()||a.getUniqueId().equals(b.getUniqueId())||!a.getWorld().equals(b.getWorld())||p.salao.dentro(a)||b.getWorld().getName().equals(Salao.MUNDO))return false;
        if(b instanceof Player o){
            if(o.getGameMode()==GameMode.SPECTATOR||o.getGameMode()==GameMode.CREATIVE)return false;
            if(p.duelos!=null&&p.duelos.duelando(a,o))return true;   // duelo combinado vale até entre aliados e sem guerra
            if(p.contratos!=null&&p.contratos.emLutaTorneio(a,o))return true; // luta oficial de torneio de duelos
            if(aliado(a,o))return false;
            return entreReinos(p.armazem.reinoDe(a.getUniqueId()),p.armazem.reinoDe(o.getUniqueId()));
        }
        java.util.UUID invocador=Invocacoes.dono(b);
        if(invocador!=null){if(a.getUniqueId().equals(invocador))return false;return entreReinos(p.armazem.reinoDe(a.getUniqueId()),p.armazem.reinoDe(invocador));}
        if(b instanceof Tameable t&&t.getOwner()!=null){
            if(a.getUniqueId().equals(t.getOwner().getUniqueId()))return false;
            return entreReinos(p.armazem.reinoDe(a.getUniqueId()),p.armazem.reinoDe(t.getOwner().getUniqueId()));
        }
        String papel=p.vida.papel(b);
        if(papel!=null&&!papel.equals("raid"))return entreReinos(p.armazem.reinoDe(a.getUniqueId()),p.armazem.reinos.get(p.vida.reinoDe(b)));
        return true;
    }
    public boolean entreReinos(Dados.Reino a,Dados.Reino b){
        if(a!=null&&b!=null&&a.id.equals(b.id))return false;
        if(a!=null&&b!=null&&p.armazem.relacao(a.id,b.id)==Mundo.Relacao.ALIANCA)return false;
        if(p.getConfig().getBoolean("guerra.pvp-so-em-guerra",true)&&(a==null||b==null||p.armazem.relacao(a.id,b.id)!=Mundo.Relacao.GUERRA))return false;
        return !p.getConfig().getBoolean("guerra.proteger-pequenos",true)||a==null||b==null||a.nivel-b.nivel<2;
    }
}
