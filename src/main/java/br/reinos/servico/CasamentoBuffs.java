package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Benefícios Reais de Casamento & Dinastia (integra-se diretamente ao /casar):
 *  - /casar tp: teleporte até o cônjuge (fora de combate, recarga de 3 min).
 *  - /casar alianca: entrega a 💍 Aliança de Casamento brilhante personalizada com o nome do casal.
 *  - Vínculo Conjugal (passiva): quando o casal está a <= 24 blocos de distância, ganha +10% XP de aventura
 *    e Regeneração I automática ao ficar com menos de 60% de vida!
 */
public final class CasamentoBuffs {
    private final ReinosPlugin p;
    private final Map<UUID, Long> recargaTp = new HashMap<>();

    public CasamentoBuffs(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 60L);
    }

    public Player conjugeOnline(Player pl) {
        Dados.Casamento c = p.armazem.casamentoDe(pl.getUniqueId());
        if (c == null || c.nobreNpc != null || c.a == null || c.b == null) return null;
        UUID outro = pl.getUniqueId().equals(c.a) ? c.b : c.a;
        return Bukkit.getPlayer(outro);
    }

    public boolean pertoDoConjuge(Player pl) {
        Player par = conjugeOnline(pl);
        if (par == null || !par.getWorld().equals(pl.getWorld())) return false;
        return par.getLocation().distanceSquared(pl.getLocation()) <= 24.0 * 24.0;
    }

    public double multXpConjuge(Player pl) {
        return pertoDoConjuge(pl) ? 1.10 : 1.0;
    }

    public void teleportarConjuge(Player pl) {
        if (p.aventura != null && p.aventura.emCombate(pl)) {
            pl.sendMessage(Component.text("Saia de combate antes de usar /casar tp.", NamedTextColor.RED));
            return;
        }
        Player par = conjugeOnline(pl);
        if (par == null) {
            pl.sendMessage(Component.text("Seu cônjuge precisa estar online para teleportar (não vale para casamento NPC).", NamedTextColor.RED));
            return;
        }
        if (p.aventura != null && p.aventura.emCombate(par)) {
            pl.sendMessage(Component.text(par.getName() + " está em combate no momento!", NamedTextColor.RED));
            return;
        }
        long agora = System.currentTimeMillis();
        long falta = recargaTp.getOrDefault(pl.getUniqueId(), 0L) - agora;
        if (falta > 0) {
            pl.sendMessage(Component.text("Aguarde " + ((falta / 1000L) + 1) + "s para usar /casar tp novamente.", NamedTextColor.YELLOW));
            return;
        }
        recargaTp.put(pl.getUniqueId(), agora + 180_000L);
        pl.teleport(par.getLocation());
        pl.getWorld().spawnParticle(Particle.HEART, par.getLocation().add(0, 1.8, 0), 10, 0.5, 0.4, 0.5);
        pl.sendMessage(Component.text("💍 Teleportado até " + par.getName() + "!", NamedTextColor.LIGHT_PURPLE));
        par.sendMessage(Component.text("💍 " + pl.getName() + " se teleportou até você!", NamedTextColor.LIGHT_PURPLE));
    }

    public void entregarAlianca(Player pl) {
        Dados.Casamento c = p.armazem.casamentoDe(pl.getUniqueId());
        if (c == null) {
            pl.sendMessage(Component.text("Você precisa ser casado(a) para forjar a Aliança!", NamedTextColor.RED));
            return;
        }
        String nomePar;
        if (c.nobreNpc != null) {
            nomePar = c.nobreNpc;
        } else {
            UUID outro = pl.getUniqueId().equals(c.a) ? c.b : c.a;
            Dados.Jogador jPar = p.armazem.jogadores.get(outro);
            nomePar = jPar == null ? "Cônjuge" : jPar.nome;
        }
        ItemStack anel = new ItemStack(Material.GOLD_NUGGET);
        anel.setData(DataComponentTypes.ITEM_NAME, Component.text("💍 Aliança de " + pl.getName() + " & " + nomePar, NamedTextColor.LIGHT_PURPLE));
        anel.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("Símbolo da união eterna em REINOS.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("• /casar tp: teleporte até seu cônjuge", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false),
                Component.text("• Próximos: +10% XP e Regeneração automática!", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
        )));
        anel.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        pl.getInventory().addItem(anel);
        pl.sendMessage(Component.text("💍 Você recebeu sua Aliança de Casamento!", NamedTextColor.LIGHT_PURPLE));
    }

    private void tique() {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (pl.getGameMode() != GameMode.SURVIVAL || pl.isDead()) continue;
            if (!pertoDoConjuge(pl)) continue;
            var max = pl.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            if (max != null && pl.getHealth() < max.getValue() * 0.65) {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
            }
        }
    }
}
