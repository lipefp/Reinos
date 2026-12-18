package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * Guardas ("Policiais") da Vila:
 *  - Villagers armados (com corpo/skin da raça, espada, escudo e armadura) que patrulham o território.
 *  - Atacam SOMENTE:
 *      1) Mobs hostis (zumbi, esqueleto, aranha, creeper, phantom, saqueador, etc.) dentro da vila;
 *      2) Jogadores de reinos EM GUERRA (Mundo.Relacao.GUERRA) que entrarem no território;
 *      3) Saqueadores de raid inimiga.
 *  - Nunca atacam membros, aliados, jogadores neutros, animais passivos ou pets/invocações aliadas.
 */
public final class GuardasVila implements Listener {
    private final ReinosPlugin p;
    private final Random rnd = new Random();
    private final Map<UUID, Long> ultimoGolpe = new HashMap<>();
    private final Map<UUID, Location> pontoPatrulha = new HashMap<>();
    private final Map<UUID, Long> proximaPatrulha = new HashMap<>();
    private final Map<UUID, UUID> alvoAtual = new HashMap<>();

    public GuardasVila(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 6L);
    }

    public String status(Entity guarda) {
        UUID alvoId = alvoAtual.get(guarda.getUniqueId());
        if (alvoId != null) {
            Entity a = Bukkit.getEntity(alvoId);
            if (a != null && a.isValid() && !a.isDead()) {
                return "Em combate protegendo a vila!";
            }
        }
        return "Patrulhando a vila contra monstros e inimigos em guerra.";
    }

    /** Verifica se uma entidade é ameaça válida para um guarda deste reino dentro do território. */
    public boolean ehAmeaca(Dados.Reino r, LivingEntity alvo, Location centro) {
        if (r == null || alvo == null || !alvo.isValid() || alvo.isDead() || alvo.isInvulnerable()) return false;
        if (alvo instanceof Mannequin || alvo instanceof ArmorStand) return false;
        if (centro == null || !centro.getWorld().equals(alvo.getWorld())) return false;

        // Só persegue dentro da vila (+ pequena margem na borda)
        double distCentro = Math.hypot(alvo.getLocation().getX() - centro.getX(), alvo.getLocation().getZ() - centro.getZ());
        if (distCentro > r.raio() + 6.0) return false;

        // 1. Jogador: SOMENTE se for de um reino em GUERRA oficial!
        if (alvo instanceof Player pl) {
            if (pl.getGameMode() == GameMode.CREATIVE || pl.getGameMode() == GameMode.SPECTATOR) return false;
            if (r.membros.contains(pl.getUniqueId()) || p.reinos.temAcesso(pl.getUniqueId(), r)) return false;
            Dados.Reino outro = p.armazem.reinoDe(pl.getUniqueId());
            return outro != null && p.diplomacia.relacao(r, outro) == Mundo.Relacao.GUERRA;
        }

        // 2. Entidades do próprio REINOS (cidadãos, guardas, mercadores, reis, raids)
        String papelAlvo = p.vida.papel(alvo);
        if (papelAlvo != null) {
            if ("raid".equals(papelAlvo)) {
                String origem = p.vida.reinoDe(alvo);
                return origem == null || !origem.equals(r.id);
            }
            return false; // nunca ataca cidadãos, guardas, mercadores ou reis
        }

        // 3. Invocações de jogadores: só se o dono estiver em guerra
        UUID invocador = Invocacoes.dono(alvo);
        if (invocador != null) {
            if (p.reinos.temAcesso(invocador, r)) return false;
            Dados.Reino outro = p.armazem.reinoDe(invocador);
            return outro != null && p.diplomacia.relacao(r, outro) == Mundo.Relacao.GUERRA;
        }

        // 4. Pets domesticados: só se o dono estiver em guerra
        if (alvo instanceof Tameable t && t.getOwner() != null) {
            UUID dono = t.getOwner().getUniqueId();
            if (p.reinos.temAcesso(dono, r)) return false;
            Dados.Reino outro = p.armazem.reinoDe(dono);
            return outro != null && p.diplomacia.relacao(r, outro) == Mundo.Relacao.GUERRA;
        }

        // 5. Qualquer mob hostil (zumbi, esqueleto, aranha, creeper, phantom, bruxa, slime, pillager, etc.)
        return alvo instanceof Enemy;
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        Set<UUID> vivos = new HashSet<>();

        for (Dados.Reino r : p.armazem.reinos.values()) {
            Location centro = p.vida.centro(r);
            if (centro == null || !centro.getWorld().isChunkLoaded(centro.getBlockX() >> 4, centro.getBlockZ() >> 4)) continue;

            List<Entity> guardas = p.vida.entidades(r, "guarda");
            if (guardas.isEmpty()) continue;

            // Coleta todas as ameaças no território uma única vez por reino
            double buscaRaio = r.raio() + 6.0;
            List<LivingEntity> ameacas = new ArrayList<>();
            for (Entity en : centro.getWorld().getNearbyEntities(centro, buscaRaio, 32.0, buscaRaio)) {
                if (en instanceof LivingEntity le && ehAmeaca(r, le, centro)) {
                    ameacas.add(le);
                }
            }

            boolean tritao = p.vida.racaDo(r) == Raca.TRITAO;
            boolean temQuartel = p.monumentos != null && p.monumentos.tem(r, Monumentos.TipoMonumento.QUARTEL);
            Material espada = (r.nivel >= 4 || temQuartel) ? Material.DIAMOND_SWORD : Material.IRON_SWORD;
            double dano = (5.0 + Math.min(6, r.nivel) * 1.0) * (p.monumentos != null ? p.monumentos.multDanoGuardas(r) : 1.0);

            for (Entity ge : guardas) {
                if (!(ge instanceof Mob m) || !m.isValid() || m.isDead()) continue;
                UUID gid = m.getUniqueId();
                vivos.add(gid);

                // Mantém a espada equipada e regenera vida fora de combate
                if (m.getEquipment() != null && (m.getEquipment().getItemInMainHand().getType() != espada)) {
                    m.getEquipment().setItemInMainHand(new ItemStack(espada));
                }
                if (m.getFireTicks() > 0 && HabitatCidadao.temeSol(p.vida.racaDo(r))) {
                    m.setFireTicks(0); // elmo/patrulha protege guardas noturnos do sol
                }

                // Escolhe a ameaça mais próxima deste guarda (até 26 blocos)
                LivingEntity melhor = null;
                double md2 = 26.0 * 26.0;
                for (LivingEntity a : ameacas) {
                    if (!a.isValid() || a.isDead()) continue;
                    double d2 = a.getLocation().distanceSquared(m.getLocation());
                    if (d2 < md2) {
                        md2 = d2;
                        melhor = a;
                    }
                }

                if (melhor != null) {
                    alvoAtual.put(gid, melhor.getUniqueId());
                    pontoPatrulha.remove(gid);
                    m.lookAt(melhor);

                    if (md2 <= 2.7 * 2.7) {
                        m.getPathfinder().stopPathfinding();
                        if (tritao && p.rotina != null) p.rotina.pararNaAgua(m);
                        if (agora - ultimoGolpe.getOrDefault(gid, 0L) >= 950L) {
                            ultimoGolpe.put(gid, agora);
                            m.swingMainHand();
                            p.corpos.balancar(m);
                            melhor.damage(dano, m);
                            // Empurrão suave para longe do guarda
                            Vector kb = melhor.getLocation().toVector().subtract(m.getLocation().toVector());
                            kb.setY(0);
                            if (kb.lengthSquared() > 0.01) {
                                melhor.setVelocity(melhor.getVelocity().add(kb.normalize().multiply(0.35).setY(0.18)));
                            }
                            m.getWorld().playSound(m.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.05f);
                            m.getWorld().spawnParticle(Particle.SWEEP_ATTACK, melhor.getLocation().add(0, 1.0, 0), 1);
                            // Se for creeper, reseta o pavio para não explodir a vila!
                            if (melhor instanceof Creeper cr) {
                                cr.setFuseTicks(0);
                            }
                        }
                    } else {
                        if (tritao && p.rotina != null) {
                            Location sub = p.rotina.localSubmerso(r, melhor.getLocation());
                            if (sub != null) p.rotina.moverNaAgua(m, sub);
                        } else {
                            m.getPathfinder().moveTo(melhor, 0.90);
                        }
                    }
                } else {
                    alvoAtual.remove(gid);
                    // Regeneração lenta fora de combate
                    var maxHp = m.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                    if (maxHp != null && m.getHealth() < maxHp.getValue() && agora % 3000L < 350L) {
                        m.setHealth(Math.min(maxHp.getValue(), m.getHealth() + 1.0));
                    }
                    // Patrulha calma pela vila
                    Location dest = pontoPatrulha.get(gid);
                    if (dest == null || m.getLocation().distanceSquared(dest) <= 6.25 || agora >= proximaPatrulha.getOrDefault(gid, 0L)) {
                        if (dest != null && m.getLocation().distanceSquared(dest) <= 6.25 && r.nivel == 3 && r.patrulhasEtapa < 5) {
                            r.patrulhasEtapa = Math.min(5, r.patrulhasEtapa + 1);
                            p.armazem.salvar();
                        }
                        double ang = rnd.nextDouble() * Math.PI * 2.0;
                        double dist = Math.max(4.0, r.raio() * (0.25 + rnd.nextDouble() * 0.55));
                        int px = (int) Math.floor(centro.getX() + Math.cos(ang) * dist);
                        int pz = (int) Math.floor(centro.getZ() + Math.sin(ang) * dist);
                        if (centro.getWorld().isChunkLoaded(px >> 4, pz >> 4)) {
                            int py = centro.getWorld().getHighestBlockYAt(px, pz) + 1;
                            Location novo = new Location(centro.getWorld(), px + 0.5, py, pz + 0.5);
                            if (tritao && p.rotina != null) novo = p.rotina.localSubmerso(r, novo);
                            if (novo != null) {
                                pontoPatrulha.put(gid, novo);
                                proximaPatrulha.put(gid, agora + 16_000L + rnd.nextInt(10_000));
                                if (tritao && p.rotina != null) p.rotina.moverNaAgua(m, novo);
                                else m.getPathfinder().moveTo(novo, 0.58);
                            }
                        }
                    }
                }
            }
        }

        ultimoGolpe.keySet().retainAll(vivos);
        pontoPatrulha.keySet().retainAll(vivos);
        proximaPatrulha.keySet().retainAll(vivos);
        alvoAtual.keySet().retainAll(vivos);
    }

    /** Impede que monstros ignorem ou que guardas sejam alvos errados quando invulneráveis; e avisa se mob hostil mirar cidadão. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void mobMirouCidadao(EntityTargetLivingEntityEvent e) {
        if (!(e.getEntity() instanceof Enemy) || !(e.getTarget() instanceof LivingEntity alvo)) return;
        String pa = p.vida.papel(alvo);
        if (!"cidadao".equals(pa)) return;
        // Chama o guarda mais próximo do mesmo reino para defender o cidadão!
        String rid = p.vida.reinoDe(alvo);
        if (rid == null) return;
        Dados.Reino r = p.armazem.reinos.get(rid);
        if (r == null) return;
        for (Entity g : p.vida.entidades(r, "guarda")) {
            if (g instanceof Mob gm && g.getLocation().distanceSquared(alvo.getLocation()) < 32 * 32) {
                gm.getPathfinder().moveTo(e.getEntity().getLocation(), 0.95);
            }
        }
    }
}
