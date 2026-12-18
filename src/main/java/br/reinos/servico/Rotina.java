package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Regras;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Villager;

/**
 * Rotina dos cidadãos (0.4.2): decide o que cada morador faz agora.
 *  - Horário pelo relógio do jogo: acorda, trabalha, almoça na praça, trabalha, tempo livre, volta para casa.
 *    Cada morador tem um pequeno atraso próprio, para não mudarem todos ao mesmo tempo.
 *  - Raças noturnas (elfo sombrio, morto-vivo, licantropo) vivem o horário invertido.
 *  - Modo "livre" (config cidadaos.rotina: livre): trabalham em blocos de alguns minutos com pausas curtas, sem horário.
 *  - Cada raça prefere lugares diferentes no tempo livre (tritão na água, anão na pedra, elfo nas árvores...).
 *  - Em vez de sortear um destino a cada poucos segundos, o morador escolhe um lugar, vai até lá, fica um tempo
 *    (ou conversa com alguém) e só então escolhe outro. Isso acaba com o vai-e-volta repetitivo.
 */
public final class Rotina {
    public enum Fase { TRABALHO, PAUSA, LAZER, CASA }
    public enum Atividade { PASSEAR, CONVERSAR, DESCANSAR, NADAR, ALMOCAR }

    private static final class Estado {
        Atividade atividade;
        Location alvo;
        long ate;              // até quando fica no destino depois de chegar
        long permanencia;      // quanto tempo fica ao chegar
        boolean chegou;
        long ultimoProgresso = System.currentTimeMillis();
        double melhor = Double.MAX_VALUE;
        UUID parceiro;
    }

    private final ReinosPlugin p;
    private final Random rnd = new Random();
    private final Map<UUID, Estado> estados = new HashMap<>();
    private final HabitatCidadao habitat;

    public Rotina(ReinosPlugin p) { this.p = p; this.habitat = new HabitatCidadao(p); }
    public void iniciar() {
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 60L, 20L);
        Bukkit.getScheduler().runTaskTimer(p, habitat::tiqueNado, 61L, 1L);
    }
    private void devolverIA(Entity e) {
        Dados.Reino r = reinoDe(e);
        if (e instanceof Mob m && (r == null || p.vida.racaDo(r) != Raca.TRITAO)) m.setAware(true);
    }
    public void desligar() { habitat.desligar(); }
    public void preparar(Villager v,Raca raca) { habitat.atributos(v,raca);v.setHealth(v.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue()); }
    public Location localSubmerso(Dados.Reino r, Location perto) { return habitat.localSubmerso(r, perto); }
    public Location nascimento(Dados.Reino r, Location normal) {
        Raca raça = p.vida.racaDo(r);
        if (raça == Raca.TRITAO) return habitat.localSubmerso(r, p.vida.centro(r));
        if (HabitatCidadao.temeSol(raça) && HabitatCidadao.diaSolar(normal.getWorld()))
            return habitat.localAbrigo(r, normal);
        return normal;
    }
    public boolean moverNaAgua(Mob m, Location alvo) { return habitat.irNaAgua(m, alvo); }
    public boolean moverEmObra(Dados.Reino r, Mob m, Location alvo) {
        if (!podeTrabalhar(m)) return false;
        if (p.vida.racaDo(r) == Raca.TRITAO) {
            Location destino = habitat.localSubmerso(r,alvo);
            return destino != null && habitat.irNaAgua(m,destino);
        }
        return m.getPathfinder().moveTo(alvo,.65);
    }
    public void pararNaAgua(Mob m) { habitat.pararNado(m); }

    public boolean ativa() { return !"desligada".equalsIgnoreCase(p.getConfig().getString("cidadaos.rotina", "horario")); }
    private boolean livre() { return "livre".equalsIgnoreCase(p.getConfig().getString("cidadaos.rotina", "horario")); }

    public static boolean noturno(Raca r) { return r == Raca.ELFO_SOMBRIO || r == Raca.MORTO_VIVO || r == Raca.LICANTROPO || r == Raca.VAMPIRO; }

    private static int jeito(UUID u) { return Math.floorMod(u.hashCode(), 1000); }

    /** Hora do jogo (0–23, com minutos em fração) já com o atraso pessoal do morador. */
    public static double hora(World w, UUID u) {
        double h = ((w.getTime() + 6000L) % 24000L) / 1000.0;      // tick 0 = 6h da manhã
        h += (jeito(u) % 90 - 45) / 60.0;                             // até ±45 min de diferença entre moradores
        return (h + 24.0) % 24.0;
    }

    /** Fase do horário para uma hora (0–23) de uma raça diurna. */
    public static Fase faseNaHora(double h) {
        if (h >= 6 && h < 7) return Fase.LAZER;
        if (h >= 7 && h < 12) return Fase.TRABALHO;
        if (h >= 12 && h < 13) return Fase.PAUSA;
        if (h >= 13 && h < 17) return Fase.TRABALHO;
        if (h >= 17 && h < 20) return Fase.LAZER;
        return Fase.CASA;
    }

    public Fase fase(Entity e, Raca raca) {
        UUID u = e.getUniqueId();
        if (livre()) {
            // ~6 min de trabalho, ~2 min de pausa, ciclo próprio de cada morador
            long ciclo = (System.currentTimeMillis() / 1000L + jeito(u) * 7L) % 480L;
            return ciclo < 360 ? Fase.TRABALHO : Fase.LAZER;
        }
        double h = hora(e.getWorld(), u);
        if (noturno(raca)) h = (h + 12.0) % 24.0;
        Fase f = faseNaHora(h);
        // mesmo no expediente, cada um tira uns minutos de folga de vez em quando (1 em cada 8 minutos reais)
        if (f == Fase.TRABALHO && (System.currentTimeMillis() / 60000L + jeito(u)) % 8 == 0) return Fase.LAZER;
        return f;
    }

    private Dados.Reino reinoDe(Entity e) {
        String id = p.vida.reinoDe(e);
        return id == null ? null : p.armazem.reinos.get(id);
    }

    /** Trabalho só manda trabalhar quem está no expediente. */
    public boolean podeTrabalhar(Entity e) {
        if (!habitat.podeTrabalhar(e)) return false;
        if (!ativa() || !"cidadao".equals(p.vida.papel(e))) return true;
        Dados.Reino r = reinoDe(e);
        if (r == null) return true;
        return fase(e, p.vida.racaDo(r)) == Fase.TRABALHO;
    }

    public String descricao(Entity e) {
        Dados.Reino r = reinoDe(e);
        if (r == null || !ativa()) return "Trabalhando para o reino.";
        Raca raca = p.vida.racaDo(r);
        Fase f = fase(e, raca);
        Estado s = estados.get(e.getUniqueId());
        String base = switch (f) {
            case TRABALHO -> "No expediente, trabalhando para o reino.";
            case PAUSA -> "Na pausa do almoço.";
            case LAZER -> s != null && s.atividade == Atividade.CONVERSAR ? "De folga, conversando." : s != null && s.atividade == Atividade.NADAR ? "De folga, nadando." : "De folga, passeando.";
            case CASA -> noturno(raca) ? "Descansando longe do sol (vive à noite)." : "Em casa, descansando.";
        };
        return base;
    }

    // ------------------------------------------------------------------ ciclo

    private void tique() {
        long agora = System.currentTimeMillis();
        Set<UUID> vistos = new HashSet<>();
        for (Dados.Reino r : p.armazem.reinos.values()) {
            Location c = p.vida.centro(r);
            if (c == null || !c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) continue;
            Raca raca = p.vida.racaDo(r);
            List<Entity> cid = p.vida.entidades(r, "cidadao");
            for (Entity e : cid) {
                if (!(e instanceof Villager v)) continue;
                vistos.add(v.getUniqueId());
                if (habitat.priorizar(r, v, raca)) { estados.remove(v.getUniqueId()); continue; }
                if (!ativa()) continue;
                if (p.construtor.ocupadoEmObra(v.getUniqueId())) { devolverIA(v); estados.remove(v.getUniqueId()); continue; }
                Fase f = fase(v, raca);
                if (noturno(raca) && v.isSleeping() && f != Fase.CASA) v.wakeup();
                if (v.isSleeping()) { devolverIA(v); estados.remove(v.getUniqueId()); continue; }
                if (f == Fase.TRABALHO) { devolverIA(v); estados.remove(v.getUniqueId()); continue; }   // Trabalho cuida
                Estado s = estados.get(v.getUniqueId());
                if (s == null || (s.chegou && agora > s.ate) || faseMudou(s, f)) {
                    devolverIA(v);
                    s = planejar(r, raca, v, f, cid);
                    estados.put(v.getUniqueId(), s);
                }
                seguir(r, raca, v, s, agora);
            }
        }
        estados.keySet().retainAll(vistos);
    }

    private static boolean faseMudou(Estado s, Fase f) {
        return switch (f) {
            case CASA -> s.atividade != Atividade.DESCANSAR;
            case PAUSA -> s.atividade != Atividade.ALMOCAR && s.atividade != Atividade.CONVERSAR;
            default -> s.atividade == Atividade.DESCANSAR || s.atividade == Atividade.ALMOCAR;
        };
    }

    /** Escolhe atividade e destino conforme a fase e a raça. */
    private Estado planejar(Dados.Reino r, Raca raca, Villager v, Fase f, List<Entity> cid) {
        Estado s = new Estado();
        Location c = p.vida.centro(r);
        World w = c.getWorld();
        long agora = System.currentTimeMillis();
        int indice = v.getPersistentDataContainer().getOrDefault(p.vida.kIndice, org.bukkit.persistence.PersistentDataType.INTEGER, 0);
        if (raca == Raca.TRITAO) {
            s.atividade = Atividade.NADAR;
            s.alvo = habitat.localSubmerso(r, v.getLocation().clone().add(rnd.nextInt(13)-6, -2, rnd.nextInt(13)-6));
            s.permanencia = 15000;
            return s;
        }
        switch (f) {
            case CASA -> {
                s.atividade = Atividade.DESCANSAR;
                s.alvo = casa(r, indice);
                s.permanencia = 120_000L;
            }
            case PAUSA -> {
                Entity amigo = parceiroLivre(v, cid);
                if (amigo != null && rnd.nextBoolean()) { s.atividade = Atividade.CONVERSAR; s.parceiro = amigo.getUniqueId(); s.alvo = amigo.getLocation(); }
                else { s.atividade = Atividade.ALMOCAR; s.alvo = perto(w, c, 5); }
                s.permanencia = 15_000L + rnd.nextInt(20_000);
            }
            default -> {
                Entity amigo = parceiroLivre(v, cid);
                if (amigo != null && rnd.nextInt(3) == 0 && raca != Raca.TRITAO) {
                    s.atividade = Atividade.CONVERSAR; s.parceiro = amigo.getUniqueId(); s.alvo = amigo.getLocation();
                    s.permanencia = 10_000L + rnd.nextInt(10_000);
                } else {
                    Location l = lugarPreferido(r, raca, v);
                    boolean agua = l != null && l.getBlock().getType() == Material.WATER;
                    s.atividade = agua ? Atividade.NADAR : Atividade.PASSEAR;
                    s.alvo = l == null ? perto(w, c, 8) : l;
                    s.permanencia = 8_000L + rnd.nextInt(17_000);
                }
            }
        }
        if (s.alvo == null) s.alvo = c.clone().add(0, 1, 0);
        return s;
    }

    private Entity parceiroLivre(Villager v, List<Entity> cid) {
        List<Entity> l = new ArrayList<>();
        for (Entity e : cid) {
            if (e == v || !(e instanceof Villager o) || o.isSleeping() || p.construtor.ocupadoEmObra(o.getUniqueId())) continue;
            Estado s = estados.get(e.getUniqueId());
            if (s == null) continue;   // só quem está de folga (quem trabalha não tem estado aqui)
            if (e.getLocation().distanceSquared(v.getLocation()) < 40 * 40) l.add(e);
        }
        return l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
    }

    private Location casa(Dados.Reino r, int indice) {
        List<Location> portas=p.evolucao.locaisDeObra(r);
        if(portas.isEmpty()){p.evolucao.examinar(r,ex->{});return p.vida.centro(r);}
        Location porta=portas.get(Math.floorMod(indice,portas.size()));
        for(int[] delta:new int[][]{{0,1},{1,0},{0,-1},{-1,0}}){
            Location l=porta.clone().add(delta[0],0,delta[1]);
            if(l.getBlock().isPassable()&&l.clone().add(0,1,0).getBlock().isPassable()&&l.clone().subtract(0,1,0).getBlock().getType().isSolid())return l;
        }
        return porta;
    }

    private Location perto(World w, Location c, int raio) {
        for (int t = 0; t < 12; t++) {
            int x = c.getBlockX() + rnd.nextInt(raio * 2 + 1) - raio, z = c.getBlockZ() + rnd.nextInt(raio * 2 + 1) - raio;
            Location l = chao(w, x, z);
            if (l != null) return l;
        }
        return c.clone();
    }

    private Location chao(World w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Material m = w.getBlockAt(x, y, z).getType();
        if (m == Material.WATER || m == Material.LAVA || !m.isSolid()) return null;
        return new Location(w, x + 0.5, y + 1, z + 0.5);
    }

    /** Sorteia alguns lugares no território e fica com o que a raça mais gosta (com um pouco de acaso). */
    private Location lugarPreferido(Dados.Reino r, Raca raca, Villager v) {
        Location c = p.vida.centro(r);
        World w = c.getWorld();
        double raio = Math.max(8.0, r.raio() * 0.75);
        boolean dia = w.isDayTime();
        Location melhor = null;
        double nota = -1e9;
        for (int t = 0; t < 14; t++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * raio;
            int x = (int) Math.floor(c.getX() + Math.cos(a) * d), z = (int) Math.floor(c.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            int topo = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Block b = w.getBlockAt(x, topo, z);
            boolean agua = b.getType() == Material.WATER;
            if (b.getType() == Material.LAVA) continue;
            Location l;
            if (agua) {
                if (raca != Raca.TRITAO) continue;
                int fundo = topo;
                while (fundo > w.getMinHeight() && w.getBlockAt(x, fundo - 1, z).getType() == Material.WATER) fundo--;
                if (topo - fundo < 1) continue;   // água rasa demais para nadar
                l = new Location(w, x + 0.5, fundo + Math.min(1, topo - fundo), z + 0.5);
            } else {
                if (!b.getType().isSolid()) continue;
                l = new Location(w, x + 0.5, topo + 1, z + 0.5);
            }
            double n = rnd.nextDouble() * 2.0 - d / raio;   // acaso + leve preferência por perto do centro
            switch (raca) {
                case TRITAO -> n += agua ? 8 : -2;
                case ANAO -> n += pedra(l) * 0.6 - (l.getY() > r.y + 6 ? 1 : 0);
                case ELFO, FADA -> n += natureza(l) * 0.5;
                case DRACONIANO -> n += perto(l, Material.CAMPFIRE, Material.LAVA, Material.FURNACE) ? 3 : 0;
                case ELFO_SOMBRIO, MORTO_VIVO -> n += dia ? (coberto(l) ? 5 : -3) : natureza(l) * 0.2;
                case LICANTROPO -> n += dia ? (coberto(l) ? 3 : 0) : natureza(l) * 0.4 + d / raio * 2;   // à noite gosta de ir longe
                case ORC, MEIO_GIGANTE -> n += 2.0 - d / raio * 3;   // gostam da praça, todos juntos
                case GOBLIN -> n += perto(l, Material.CHEST, Material.BARREL, Material.COMPOSTER) ? 3 : 0;
                default -> n += 1.5 - d / raio * 2;   // humanos, gnomos: perto da praça e das casas
            }
            if (n > nota) { nota = n; melhor = l; }
        }
        // anão gosta da pedreira quando ela existe
        if (raca == Raca.ANAO && r.pedreira != null && rnd.nextInt(3) == 0) {
            String[] xyz = r.pedreira.split(",");
            try { Location q = chao(w, Integer.parseInt(xyz[0]) + rnd.nextInt(5) - 2, Integer.parseInt(xyz[2]) + rnd.nextInt(5) - 2); if (q != null) return q; } catch (RuntimeException ignored) {}
        }
        return melhor;
    }

    private static int pedra(Location l) {
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 1; dy++) {
            Material m = l.clone().add(dx, dy, dz).getBlock().getType();
            if (Tag.BASE_STONE_OVERWORLD.isTagged(m) || m == Material.COBBLESTONE || m.name().endsWith("_ORE")) n++;
        }
        return Math.min(n, 12);
    }

    private static int natureza(Location l) {
        int n = 0;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = 0; dy <= 5; dy++) {
            Material m = l.clone().add(dx, dy, dz).getBlock().getType();
            if (Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || Tag.FLOWERS.isTagged(m)) n++;
        }
        return Math.min(n, 16);
    }

    private static boolean coberto(Location l) {
        for (int dy = 2; dy <= 8; dy++) if (l.clone().add(0, dy, 0).getBlock().getType().isOccluding()) return true;
        return false;
    }

    private static boolean perto(Location l, Material... ms) {
        Set<Material> s = Set.of(ms);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int dy = -1; dy <= 2; dy++)
            if (s.contains(l.clone().add(dx, dy, dz).getBlock().getType())) return true;
        return false;
    }

    // ------------------------------------------------------------------ movimento

    private void seguir(Dados.Reino r, Raca raca, Villager v, Estado s, long agora) {
        if (s.atividade == Atividade.CONVERSAR && s.parceiro != null) {
            Entity o = Bukkit.getEntity(s.parceiro);
            if (o == null || !o.isValid() || (o instanceof Villager ov && ov.isSleeping())) { s.ate = 0; s.chegou = true; return; }
            s.alvo = o.getLocation();
        }
        if (s.alvo == null || !s.alvo.getWorld().equals(v.getWorld())) { s.ate = 0; s.chegou = true; return; }
        double d = v.getLocation().distance(s.alvo);
        double chegada = s.atividade == Atividade.CONVERSAR ? 2.2 : 1.6;
        if (d <= chegada) {
            if (!s.chegou) { s.chegou = true; s.ate = agora + s.permanencia; }
            v.getPathfinder().stopPathfinding();
            if (raca == Raca.TRITAO) habitat.pararNado(v);
            if (s.atividade == Atividade.CONVERSAR && s.parceiro != null) {
                Entity o = Bukkit.getEntity(s.parceiro);
                if (o instanceof Mob om) {
                    v.lookAt(om);
                    om.lookAt(v);
                    if (rnd.nextInt(6) == 0) v.getWorld().spawnParticle(Particle.NOTE, v.getEyeLocation().add(0, 0.6, 0), 1);
                }
            } else if (rnd.nextInt(8) == 0) {
                // parado olha em volta, sem ficar rodando
                v.setRotation(v.getLocation().getYaw() + (rnd.nextFloat() - 0.5f) * 90f, 0);
            }
            return;
        }
        if (d < s.melhor - 0.5) { s.melhor = d; s.ultimoProgresso = agora; }
        if (s.atividade == Atividade.NADAR && v.isInWater()) {
            habitat.irNaAgua(v, s.alvo);
        } else {
            v.getPathfinder().moveTo(s.alvo, s.atividade == Atividade.CONVERSAR ? 0.55 : 0.5);
        }
        if (agora - s.ultimoProgresso > 12_000L) {
            // empacou: escolhe outro lugar (sem teleporte); se insistir em empacar, o próximo destino resolve
            s.ate = 0;
            s.chegou = true;
        }
    }

    public boolean nadando(Entity e) {
        Estado s = estados.get(e.getUniqueId());
        return e.isInWater() && e instanceof Villager v && v.getEyeLocation().getBlock().getType() == Material.WATER
                && (s == null || s.atividade == Atividade.NADAR || s.atividade == null);
    }

    public String diagnostico(Entity e) {
        Estado s = estados.get(e.getUniqueId());
        Dados.Reino r = reinoDe(e);
        Location l = e.getLocation();
        return String.format(java.util.Locale.ROOT, "%s h=%.1f fase=%s ativ=%s agua=%s olhoAgua=%s pos=%d,%d,%d alvo=%s chegou=%s",
                e.getName(), hora(e.getWorld(), e.getUniqueId()), r == null ? "-" : fase(e, p.vida.racaDo(r)), s == null ? "-" : s.atividade,
                e.isInWater(), e instanceof Villager v && v.getEyeLocation().getBlock().getType() == Material.WATER,
                l.getBlockX(), l.getBlockY(), l.getBlockZ(), s == null || s.alvo == null ? "-" : s.alvo.getBlockX() + "," + s.alvo.getBlockY() + "," + s.alvo.getBlockZ(), s != null && s.chegou);
    }

    // estados para os testes
    public String atividade(Entity e) {
        Estado s = estados.get(e.getUniqueId());
        return s == null ? "-" : s.atividade.name();
    }
}
