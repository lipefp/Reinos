package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Confirmacao;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Caminho único do jogador para guerra e fim de aliança. As regras continuam em Diplomacia. */
public final class ConfirmacaoDiplomacia {
    private final ReinosPlugin p;

    public ConfirmacaoDiplomacia(ReinosPlugin p) { this.p = p; }

    public void guerra(Player pl, Dados.Reino alvo, Runnable depois) { pedir(pl, alvo, true, depois); }

    public void romper(Player pl, Dados.Reino alvo, Runnable depois) { pedir(pl, alvo, false, depois); }

    private void pedir(Player pl, Dados.Reino alvo, boolean guerra, Runnable depois) {
        Diplomacia d = p.diplomacia;
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        p.confirmacao.abrir(pl, new Confirmacao.Pedido(
            (guerra ? "Guerra contra " : "Romper com ") + alvo.nome,
            guerra ? "Declarar guerra a " + alvo.nome : "Romper a aliança com " + alvo.nome,
            meu == null ? List.of() : muda(meu, alvo, guerra),
            List.of("Terras, construções, estoque e tesouro."),
            // Reputação muda sozinha com o tempo; o que decide é a relação entre os dois.
            () -> meu == null ? "" : d.relacao(meu, alvo).name(),
            () -> impedimento(pl, meu, alvo, guerra),
            () -> {
                Reinos.R r = guerra ? d.declararGuerra(meu, alvo) : d.romperAlianca(meu, alvo);
                if (r.ok()) {
                    p.armazem.salvar();
                    Bukkit.broadcast(Component.text("» " + r.msg(), guerra ? NamedTextColor.RED : NamedTextColor.GOLD));
                }
                pl.sendMessage(Component.text(r.msg(), r.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
                pl.playSound(pl.getLocation(), r.ok() ? Sound.ENTITY_VILLAGER_YES : Sound.ENTITY_VILLAGER_NO, 0.9F, 1.0F);
                depois.run();
            },
            depois));
    }

    private String impedimento(Player pl, Dados.Reino meu, Dados.Reino alvo, boolean guerra) {
        if (meu == null || p.armazem.reinoDe(pl.getUniqueId()) != meu || !pl.getUniqueId().equals(meu.dono)) return "Só o soberano conduz a diplomacia.";
        if (p.armazem.reinos.get(alvo.id) != alvo) return "Esse reino não existe mais.";
        if (guerra) return p.diplomacia.impedimentoGuerra(meu, alvo);
        return p.diplomacia.relacao(meu, alvo) == Mundo.Relacao.ALIANCA ? null : "Vocês não são aliados.";
    }

    private List<String> muda(Dados.Reino meu, Dados.Reino alvo, boolean guerra) {
        List<String> l = new ArrayList<>();
        if (guerra && p.diplomacia.relacao(meu, alvo) == Mundo.Relacao.ALIANCA) l.add("A aliança entre vocês acaba.");
        if (guerra) {
            l.add("Os dois reinos passam a ser inimigos.");
            l.add(alvo.npc ? "Ele para de comprar, vender e dar missão a vocês." : "Membros dos dois reinos podem se atacar.");
            if (alvo.npc) l.add("Ele pode mandar ataques à sua vila.");
            l.add(alvo.npc ? "Para ter paz, ele pode cobrar tributo." : "A paz só vem se " + alvo.nome + " aceitar.");
        } else {
            l.add("Vocês voltam a ser neutros.");
            l.add("Perdem o chat e a proteção de aliados.");
        }
        if (alvo.npc) l.add("Reputação com ele: " + (guerra ? "−30" : "−25") + " (hoje " + p.diplomacia.rep(alvo, meu) + ").");
        l.add("O servidor inteiro recebe o aviso.");
        return l;
    }
}
