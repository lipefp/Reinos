package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.*;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

public final class ArmasRaciais implements Listener, CommandExecutor {
    /**
     * Uma arma racial nos quatro estágios (tiers 1–4). dano = dano total por golpe
     * (ou do projétil/magia), igual à escala vanilla. Todas inquebráveis.
     */
    public static final int MAX_TIER = 4;

    public record Arma(String[] nomes, String[] materiais, double[] dano, double[] velocidade, double alcance,
            String[] efeitos) {
        public String nome() {
            return nomes[0];
        }

        public String material() {
            return materiais[0];
        }

        public String nome(int t) {
            return nomes[Math.max(0, Math.min(nomes.length - 1, t - 1))];
        }

        public String material(int t) {
            return materiais[Math.max(0, Math.min(materiais.length - 1, t - 1))];
        }

        public double dano(int t) {
            return dano[Math.max(0, Math.min(dano.length - 1, t - 1))];
        }

        public double velocidade(int t) {
            return velocidade[Math.max(0, Math.min(velocidade.length - 1, t - 1))];
        }

        public String efeito(int t) {
            return efeitos[Math.max(0, Math.min(efeitos.length - 1, t - 1))];
        }

        public boolean corpoACorpo() {
            return velocidade[0] > 0;
        }
    }

    private static String[] s(String... v) {
        return v;
    }

    private static double[] d(double... v) {
        return v;
    }

    public static final int VERSAO = 4;

    public static Arma perfil(Raca r) {
        return switch (r) {
            case HUMANO -> new Arma(
                    s("Espada Longa do Legado", "Espada Longa do Legado II", "Espada Longa do Legado III",
                            "Espada Longa do Legado IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(5.0, 7.0, 9.0, 11.0),
                    d(1.6, 1.65, 1.7, 1.8), 0,
                    s("Arma inicial equilibrada", "Bônus de XP ao abater", "Bônus crescente contra monstros",
                            "Força e Resistência ao abater"));
            case ANAO -> new Arma(
                    s("Picareta-Martelo da Forja", "Picareta-Martelo da Forja II", "Picareta-Martelo da Forja III",
                            "Picareta-Martelo da Forja IV"),
                    s("IRON_PICKAXE", "DIAMOND_PICKAXE", "NETHERITE_PICKAXE", "NETHERITE_PICKAXE"),
                    d(6.0, 8.5, 11.0, 14.0), d(1.05, 1.1, 1.15, 1.2), 0,
                    s("Minera como ferro; impacto firme", "Minera como diamante; impacto pesado",
                            "Minera como netherite; repulsão de forja", "Mineração 3x3 e atordoa escudos"));
            case GNOMO -> new Arma(s("Cetro Telúrico", "Cetro Telúrico II", "Cetro Telúrico III", "Cetro Telúrico IV"),
                    s("BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD"), d(4.5, 6.5, 8.5, 11.0), d(0, 0, 0, 0), 0,
                    s("Projétil mineral (12 blocos)", "Projétil mineral + Carga Telúrica (14 blocos)",
                            "Carga Telúrica com Lentidão (17 blocos)", "Carga Telúrica com fragmentos (20 blocos)"));
            case ELFO -> new Arma(
                    s("Arco da Madeira Viva", "Arco da Madeira Viva II", "Arco da Madeira Viva III",
                            "Arco da Madeira Viva IV"),
                    s("BOW", "BOW", "BOW", "BOW"), d(5.0, 7.5, 10.0, 12.0), d(0, 0, 0, 0), 0,
                    s("Flecha leve sem queda", "Flecha precisa com Velocidade segurando", "Flecha veloz perfurante",
                            "Flechas infinitas com rajada de vento"));
            case ELFO_SOMBRIO -> new Arma(
                    s("Adaga do Crepúsculo", "Adaga do Crepúsculo II", "Adaga do Crepúsculo III",
                            "Adaga do Crepúsculo IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(4.0, 5.5, 7.5, 9.5),
                    d(1.8, 1.85, 1.9, 2.0), -0.5,
                    s("Lâmina rápida de curta distância", "Crítico pelas costas ou no escuro",
                            "Crítico ampliado nas sombras + cegueira", "Eliminação silenciosa; abate reseta manto"));
            case GOBLIN -> new Arma(
                    s("Faca do Trapaceiro", "Faca do Trapaceiro II", "Faca do Trapaceiro III", "Faca do Trapaceiro IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "DIAMOND_SWORD"), d(4.0, 5.5, 7.5, 9.5),
                    d(1.85, 1.9, 1.95, 2.0), -0.5,
                    s("Golpes muito rápidos", "Chance de veneno leve", "Veneno constante e Saque natural",
                            "Veneno aprimorado e saque em combate"));
            case ORC -> new Arma(
                    s("Machado de Guerra do Clã", "Machado de Guerra do Clã II", "Machado de Guerra do Clã III",
                            "Machado de Guerra do Clã IV"),
                    s("STONE_AXE", "IRON_AXE", "DIAMOND_AXE", "NETHERITE_AXE"), d(6.5, 9.0, 12.0, 15.5),
                    d(0.95, 1.0, 1.05, 1.1), 0,
                    s("Golpe pesado de clã", "Quebra escudos com dano bruto", "Dano em cone e sangramento",
                            "Devastação; abates estendem a Fúria"));
            case MEIO_GIGANTE -> new Arma(
                    s("Clava dos Antigos", "Clava dos Antigos II", "Clava dos Antigos III", "Clava dos Antigos IV"),
                    s("WOODEN_AXE", "STONE_AXE", "IRON_AXE", "NETHERITE_AXE"), d(7.0, 10.0, 13.5, 17.0),
                    d(0.8, 0.85, 0.9, 0.95), .5,
                    s("Clava pesada de alcance extra", "Impacto pesado com lentidão", "Onda de choque em área",
                            "Golpe titânico que arremessa inimigos"));
            case DRACONIANO -> new Arma(
                    s("Cimitarra da Brasa Ancestral", "Cimitarra da Brasa Ancestral II",
                            "Cimitarra da Brasa Ancestral III", "Cimitarra da Brasa Ancestral IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(5.0, 7.5, 10.0, 13.0),
                    d(1.55, 1.6, 1.65, 1.7), 0,
                    s("Lâmina quente de brasa", "Incendeia o alvo em combate", "Dano extra e alcance em chamas",
                            "Ondas de fogo; regenera no calor"));
            case MORTO_VIVO -> new Arma(
                    s("Foice das Criptas", "Foice das Criptas II", "Foice das Criptas III", "Foice das Criptas IV"),
                    s("STONE_HOE", "IRON_HOE", "DIAMOND_HOE", "NETHERITE_HOE"), d(5.0, 7.5, 10.0, 13.0),
                    d(1.45, 1.5, 1.55, 1.6), .5,
                    s("Foice sombria de alcance extra", "Cura ao abater inimigos", "Varredura ampla com cura por abate",
                            "Wither ao bater e ergue esqueleto aliado"));
            case TRITAO -> new Arma(
                    s("Tridente das Marés", "Tridente das Marés II", "Tridente das Marés III", "Tridente das Marés IV"),
                    s("TRIDENT", "TRIDENT", "TRIDENT", "TRIDENT"), d(5.0, 7.5, 10.0, 13.0), d(1.45, 1.5, 1.55, 1.6), .5,
                    s("Tridente leve de combate aquático", "Bônus de dano em combate na água",
                            "Retorno imediato (Lealdade III)", "Raios na água/chuva e domínio das marés"));
            case LICANTROPO -> new Arma(s("Garra da Lua", "Garra da Lua II", "Garra da Lua III", "Garra da Lua IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(4.5, 6.0, 8.0, 10.0),
                    d(1.75, 1.8, 1.9, 2.0), -0.5,
                    s("Garras rápidas de curta distância", "Dano ampliado à noite", "Sangramento em ataques à noite",
                            "Fúria lunar e roubo de vida na fera"));
            case FADA -> new Arma(
                    s("Varinha do Pólen Estelar", "Varinha do Pólen Estelar II", "Varinha do Pólen Estelar III",
                            "Varinha do Pólen Estelar IV"),
                    s("BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD"), d(4.5, 6.5, 9.0, 12.0), d(0, 0, 0, 0), 0,
                    s("Disparo mágico feérico leve", "Disparo mágico com mais alcance",
                            "Acertar inimigos cura aliados próximos", "Esferas de luz em cadeia e suporte"));
            case VAMPIRO -> new Arma(
                    s("Presas Sanguinárias", "Presas Sanguinárias II", "Presas Sanguinárias III",
                            "Presas Sanguinárias IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(5.0, 7.0, 9.5, 12.0),
                    d(1.1, 1.15, 1.2, 1.3), -1.0,
                    s("Mordida curta com sangramento leve", "Sangramento contínuo em combate",
                            "Roubo de vida em curta distância", "Sustentação vampírica e Velocidade à noite"));
            case MUMIA -> new Arma(
                    s("Khopesh dos Selos Antigos", "Khopesh dos Selos Antigos II", "Khopesh dos Selos Antigos III",
                            "Khopesh dos Selos Antigos IV"),
                    s("STONE_SWORD", "IRON_SWORD", "GOLDEN_SWORD", "NETHERITE_SWORD"), d(5.0, 7.5, 10.0, 13.5),
                    d(1.35, 1.4, 1.45, 1.5), 0,
                    s("Lâmina antiga das dunas", "Selo de fome e cegueira breve", "Fraqueza e fome em área",
                            "Maldição e tempestade de areia"));
            case SACI -> new Arma(
                    s("Bastão de Taquara", "Bastão de Taquara II", "Bastão de Taquara III", "Bastão de Taquara IV"),
                    s("WOODEN_SWORD", "STONE_SWORD", "IRON_SWORD", "NETHERITE_SWORD"), d(4.5, 6.0, 8.0, 10.0),
                    d(1.55, 1.6, 1.7, 1.8), .5,
                    s("Bastão leve com mobilidade", "Ataques no salto com Velocidade", "Empurrão de vento e agilidade",
                            "Rajada de vento em campo aberto"));
            case ANANSI -> new Arma(
                    s("Agulha do Tecelão", "Agulha do Tecelão II", "Agulha do Tecelão III", "Agulha do Tecelão IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(4.0, 5.5, 7.5, 9.5),
                    d(1.85, 1.9, 1.95, 2.0), -0.5,
                    s("Golpes rápidos de curta distância", "Aplica Lentidão em emboscada",
                            "Lentidão II e Veneno em alvos presos", "Perfuração letal contra alvos lentos"));
            case KITSUNE -> new Arma(
                    s("Leque das Chamas de Raposa", "Leque das Chamas de Raposa II", "Leque das Chamas de Raposa III",
                            "Leque das Chamas de Raposa IV"),
                    s("BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD", "BLAZE_ROD"), d(4.5, 6.5, 8.5, 11.0), d(0, 0, 0, 0), 0,
                    s("Disparo mágico de fogo-fátuo (14 blocos)", "Disparo ilusório (18 blocos)",
                            "Chamas com cegueira breve (21 blocos)", "Chamas de raposa incendiárias (24 blocos)"));
            case VALHALLA -> new Arma(
                    s("Lança do Salão Dourado", "Lança do Salão Dourado II", "Lança do Salão Dourado III",
                            "Lança do Salão Dourado IV"),
                    s("STONE_SWORD", "IRON_SWORD", "DIAMOND_SWORD", "NETHERITE_SWORD"), d(5.5, 7.5, 10.0, 13.0),
                    d(1.25, 1.3, 1.4, 1.5), 1.0,
                    s("Lança de longo alcance (+1 bloco)", "Resistência breve em combate",
                            "Quebra escudos e protege aliados", "Aura heroica de linha de frente"));
            case ARBOREO -> new Arma(
                    s("Bastão de Seiva Viva", "Bastão de Seiva Viva II", "Bastão de Seiva Viva III",
                            "Bastão de Seiva Viva IV"),
                    s("WOODEN_AXE", "STONE_AXE", "IRON_AXE", "NETHERITE_AXE"), d(5.0, 7.0, 9.5, 12.0),
                    d(1.25, 1.3, 1.4, 1.5), .5,
                    s("Bastão natural de alcance extra", "Aplica Lentidão leve no impacto",
                            "Cura atrasada por seiva viva", "Sustentação forte e controle natural"));
        };
    }

    private final ReinosPlugin p;
    private final NamespacedKey tipo, tier, versao;
    private final Map<UUID, List<ItemStack>> guardadasMorte = new HashMap<>();

    public ArmasRaciais(ReinosPlugin p) {
        this.p = p;
        tipo = new NamespacedKey(p, "arma_racial");
        tier = new NamespacedKey(p, "arma_tier");
        versao = new NamespacedKey(p, "arma_versao");
    }

    public boolean ehArma(ItemStack it) {
        return it != null && !it.isEmpty() && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(tipo, PersistentDataType.STRING);
    }

    public int nivel(ItemStack it) {
        return ehArma(it) ? Math.max(1, Math.min(MAX_TIER,
                it.getItemMeta().getPersistentDataContainer().getOrDefault(tier, PersistentDataType.INTEGER, 1))) : 0;
    }

    public Raca raca(ItemStack it) {
        if (!ehArma(it))
            return null;
        try {
            return Raca.valueOf(it.getItemMeta().getPersistentDataContainer().get(tipo, PersistentDataType.STRING));
        } catch (Exception e) {
            return null;
        }
    }

    public ItemStack criar(Raca r, int n) {
        n = Math.max(1, Math.min(MAX_TIER, n));
        Arma a = perfil(r);
        Material mat = Material.matchMaterial(a.material(n));
        if (mat == null)
            mat = Material.IRON_SWORD;
        ItemStack it = new ItemStack(mat);
        int t = n;
        it.editMeta(m -> {
            m.displayName(Component
                    .text(a.nome(t),
                            List.of(NamedTextColor.WHITE, NamedTextColor.GREEN, NamedTextColor.AQUA,
                                    NamedTextColor.LIGHT_PURPLE).get(t - 1))
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(
                    Component.text(
                            List.of("Estágio 1 · Inicial Racial", "Estágio 2 · Temperada Racial",
                                    "Estágio 3 · Forjada Racial", "Estágio 4 · Relíquia Épica").get(t - 1),
                            NamedTextColor.GOLD));
            if (a.corpoACorpo())
                lore.add(Component.text(
                        fmt(a.dano(t)) + " de dano · " + fmt(a.velocidade(t)) + " de velocidade"
                                + (a.alcance() > 0 ? " · +" + fmt(a.alcance()) + " alcance" : ""),
                        NamedTextColor.GRAY));
            else
                lore.add(Component.text(fmt(a.dano(t)) + " de dano " + (r == Raca.ELFO ? "por flecha" : "mágico"),
                        NamedTextColor.GRAY));
            lore.add(Component.text("◆ " + a.efeito(t), NamedTextColor.YELLOW));
            lore.add(Component.text("Inquebrável · Soulbound · arma de " + r.masculino, NamedTextColor.DARK_GRAY));
            if (t < MAX_TIER)
                lore.add(Component.text("/arma melhorar → estágio " + (t + 1), NamedTextColor.DARK_GRAY));
            m.lore(lore.stream().map(c -> c.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false))
                    .toList());
            m.setUnbreakable(true);
            m.getPersistentDataContainer().set(tipo, PersistentDataType.STRING, r.name());
            m.getPersistentDataContainer().set(tier, PersistentDataType.INTEGER, t);
            m.getPersistentDataContainer().set(versao, PersistentDataType.INTEGER, VERSAO);
            var mods = com.google.common.collect.HashMultimap.<Attribute, AttributeModifier>create();
            if (a.corpoACorpo()) {
                mods.put(Attribute.ATTACK_DAMAGE, new AttributeModifier(new NamespacedKey(p, "arma_dano"),
                        a.dano(t) - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                mods.put(Attribute.ATTACK_SPEED, new AttributeModifier(new NamespacedKey(p, "arma_ritmo"),
                        a.velocidade(t) - 4, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            }
            double alc = a.alcance() + (r == Raca.DRACONIANO && t >= 3 ? 1.5 : 0);
            if (alc > 0)
                mods.put(Attribute.ENTITY_INTERACTION_RANGE, new AttributeModifier(new NamespacedKey(p, "arma_alcance"),
                        alc, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            m.setAttributeModifiers(mods.isEmpty() ? null : mods);
            if (r == Raca.GNOMO && t >= 3)
                m.addEnchant(Enchantment.FORTUNE, 2, true);
            if (r == Raca.GOBLIN && t >= 3)
                m.addEnchant(Enchantment.LOOTING, 1, true);
            if (r == Raca.TRITAO && t >= 3)
                m.addEnchant(Enchantment.LOYALTY, 3, true);
            if (r == Raca.ELFO && t >= 4)
                m.addEnchant(Enchantment.INFINITY, 1, true);
        });
        // Cada estágio muda o visual: 1–3 usam os modelos 1–3 do pack e o 4 é o modelo 3 com brilho.
        // O arco élfico preserva animações vanilla e escolhe o modelo por outro caminho.
        int modeloTier = Math.min(Math.max(n, 1), 3);
        if (r != Raca.ELFO)
            it.setData(DataComponentTypes.ITEM_MODEL, Key.key("reinos", "armas/" + r.chave() + "_" + modeloTier));
        if (n >= 4)
            it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return it;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v).replace('.', ',');
    }

    /**
     * Refaz a arma com os números atuais, mantendo tier e encantamentos (armas
     * antigas viram as novas).
     */
    public ItemStack atualizar(ItemStack it) {
        if (!ehArma(it))
            return it;
        Integer v = it.getItemMeta().getPersistentDataContainer().get(versao, PersistentDataType.INTEGER);
        if (v != null && v == VERSAO)
            return it;
        Raca r = raca(it);
        if (r == null)
            return it;
        ItemStack novo = criar(r, nivel(it));
        it.getEnchantments().forEach((e, l) -> {
            if (novo.getEnchantmentLevel(e) < l)
                novo.addUnsafeEnchantment(e, l);
        });
        return novo;
    }

    public void atualizarInventario(Player pl) {
        var inv = pl.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (ehArma(it)) {
                ItemStack n = atualizar(it);
                if (n != it)
                    inv.setItem(i, n);
            }
        }
        var ec = pl.getEnderChest();
        for (int i = 0; i < ec.getSize(); i++) {
            ItemStack it = ec.getItem(i);
            if (ehArma(it)) {
                ItemStack n = atualizar(it);
                if (n != it)
                    ec.setItem(i, n);
            }
        }
    }

    @EventHandler
    public void entrou(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(p, () -> {
            if (e.getPlayer().isOnline())
                atualizarInventario(e.getPlayer());
        }, 20);
    }

    @EventHandler(ignoreCancelled = true)
    public void abriu(InventoryOpenEvent e) {
        for (int i = 0; i < e.getInventory().getSize(); i++) {
            ItemStack it = e.getInventory().getItem(i);
            if (ehArma(it)) {
                ItemStack n = atualizar(it);
                if (n != it)
                    e.getInventory().setItem(i, n);
            }
        }
    }

    public boolean entregar(Player pl) {
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (j.raca == null || j.armaRecebida)
            return false;
        if (pl.getInventory().firstEmpty() < 0) {
            pl.sendMessage("Libere um espaço e use /arma para receber sua arma inicial.");
            return false;
        }
        pl.getInventory().addItem(criar(j.raca, 1));
        j.armaRecebida = true;
        p.armazem.salvar();
        pl.sendMessage("Arma tradicional recebida. Você pode usar outras armas e qualquer classe.");
        return true;
    }

    /**
     * Estágio 2: 16 ferros + 8 ouros (nível 2). Estágio 3: 24 diamantes + 16 ouros
     * (nível 3). Estágio 4: 4 netherites + 16 diamantes + 1 troféu de chefe (nível
     * 5).
     */
    public static Map<Material, Integer> receita(int tier) {
        return switch (tier) {
            case 2 -> Map.of(Material.IRON_INGOT, 16, Material.GOLD_INGOT, 8);
            case 3 -> Map.of(Material.DIAMOND, 24, Material.GOLD_INGOT, 16);
            default -> Map.of(Material.NETHERITE_INGOT, 4, Material.DIAMOND, 16);
        };
    }

    public static final Set<String> TROFEUS_MUNDO = Set.of("coroa_lich", "coracao_bronze");

    public static String textoReceita(int tier) {
        return switch (tier) {
            case 2 -> "16 lingotes de ferro + 8 lingotes de ouro";
            case 3 -> "24 diamantes + 16 lingotes de ouro";
            default ->
                "4 lingotes de netherite + 16 diamantes + 1 troféu de chefe (Estrela do Nether, Coroa do Rei Lich ou Coração de Bronze)";
        };
    }
    private final NamespacedKey itemMundo=new NamespacedKey("reinosmundo","item");
    private int trofeu(Player pl){
        var inv=pl.getInventory();
        for(int i=0;i<inv.getSize();i++){ItemStack it=inv.getItem(i);if(it==null||it.isEmpty())continue;
            if(it.getType()==Material.NETHER_STAR&&!it.hasItemMeta())return i;
            if(p.chefes!=null&&p.chefes.ehTrofeuChefe(it))return i;
            if(it.hasItemMeta()&&TROFEUS_MUNDO.contains(it.getItemMeta().getPersistentDataContainer().get(itemMundo,PersistentDataType.STRING)))return i;}
        return -1;
    }

    private boolean pagar(Player pl, Map<Material, Integer> custo) {
        for (var e : custo.entrySet())
            if (!pl.getInventory().containsAtLeast(new ItemStack(e.getKey()), e.getValue()))
                return false;
        for (var e : custo.entrySet())
            pl.getInventory().removeItem(new ItemStack(e.getKey(), e.getValue()));
        return true;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player pl)) {
            s.sendMessage("Use dentro do jogo.");
            return true;
        }
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (!p.aventura.jogando(pl)) {
            pl.sendMessage("Conclua sua origem e saia do Salão.");
            return true;
        }
        if (!j.armaRecebida) {
            entregar(pl);
            return true;
        }
        if (a.length == 0) {
            Arma ar = perfil(j.raca);
            pl.sendMessage("Arma tradicional de " + j.raca.masculino + ":");
            for (int t = 1; t <= MAX_TIER; t++)
                pl.sendMessage(" Estágio " + t + " · " + ar.nome(t) + " — "
                        + (ar.corpoACorpo() ? fmt(ar.dano(t)) + " dano / " + fmt(ar.velocidade(t)) + " vel."
                                : fmt(ar.dano(t)) + " dano")
                        + " — " + ar.efeito(t));
            pl.sendMessage("/arma melhorar (segure a arma) · estágio 2: nível 2 + " + textoReceita(2)
                    + " · estágio 3: nível 3 + " + textoReceita(3) + " · estágio 4: nível 5 + " + textoReceita(4)
                    + ". /arma recuperar.");
            return true;
        }
        if (p.aventura.emCombate(pl)) {
            pl.sendMessage("Espere sair de combate.");
            return true;
        }
        if (a[0].equalsIgnoreCase("recuperar")) {
            if (Arrays.stream(pl.getInventory().getContents()).anyMatch(it -> raca(it) == j.raca)) {
                pl.sendMessage("Você já está carregando sua arma tradicional.");
                return true;
            }
            if (pl.hasPermission("reinos.admin")) {
                if (pl.getInventory().firstEmpty() < 0) {
                    pl.sendMessage("Libere um espaço no inventário.");
                    return true;
                }
                pl.getInventory().addItem(criar(j.raca, 1));
                pl.sendMessage("Arma tradicional de " + j.raca.masculino + " entregue.");
                return true;
            }
            NamespacedKey kRec = new NamespacedKey(p, "arma_recuperada_em");
            long ultima = pl.getPersistentDataContainer().getOrDefault(kRec, PersistentDataType.LONG, 0L),
                    espera = 86400000L - (System.currentTimeMillis() - ultima);
            if (espera > 0) {
                pl.sendMessage("Os ferreiros só fabricam outra arma tradicional daqui a "
                        + br.reinos.regras.Regras.duracao(espera) + ".");
                return true;
            }
            if (pl.getInventory().firstEmpty() < 0 || !pagar(pl, Map.of(Material.IRON_INGOT, 2, Material.OAK_LOG, 8))) {
                pl.sendMessage("Requer espaço livre, 2 ferros e 8 troncos de carvalho.");
                return true;
            }
            pl.getInventory().addItem(criar(j.raca, 1));
            pl.getPersistentDataContainer().set(new NamespacedKey(p, "arma_recuperada_em"), PersistentDataType.LONG,
                    System.currentTimeMillis());
            pl.sendMessage("Uma nova versão inicial foi fabricada. A próxima, só em 24 horas.");
            return true;
        }
        if (!a[0].equalsIgnoreCase("melhorar")) {
            pl.sendMessage("/arma melhorar | recuperar");
            return true;
        }
        ItemStack atual = pl.getInventory().getItemInMainHand();
        int n = nivel(atual);
        Raca origem = raca(atual);
        if (origem == null || n >= MAX_TIER) {
            pl.sendMessage("Segure uma arma tradicional abaixo do estágio " + MAX_TIER + ".");
            return true;
        }
        Dados.Reino r = p.armazem.reinoDe(j.id);
        int alvo = n + 1, minimo = alvo == 2 ? 2 : alvo == 3 ? 3 : 5;
        if (r == null || r.nivel < minimo) {
            pl.sendMessage("Seu reino precisa ser " + br.reinos.regras.Regras.nomeNivel(minimo) + " (nível " + minimo
                    + "). Materiais: " + textoReceita(alvo) + ".");
            return true;
        }
        int slotTrofeu = alvo == 4 ? trofeu(pl) : -2;
        if (slotTrofeu == -1) {
            pl.sendMessage("Falta o troféu de chefe: Estrela do Nether, Coroa do Rei Lich ou Coração de Bronze.");
            return true;
        }
        if (!pagar(pl, receita(alvo))) {
            pl.sendMessage("Entregue no inventário: " + textoReceita(alvo) + ".");
            return true;
        }
        if (slotTrofeu >= 0) {
            ItemStack tr = pl.getInventory().getItem(slotTrofeu);
            if (tr != null)
                tr.setAmount(tr.getAmount() - 1);
        }
        ItemStack novo = criar(origem, alvo);
        atual.getEnchantments().forEach((en, lv) -> {
            if (novo.getEnchantmentLevel(en) < lv)
                novo.addUnsafeEnchantment(en, lv);
        });
        pl.getInventory().setItemInMainHand(novo);
        pl.sendMessage("Arma melhorada para estágio " + alvo + ".");
        return true;
    }

    @EventHandler
    public void receita(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix())
            if (ehArma(it)) {
                e.getInventory().setResult(null);
                return;
            }
    }

    /**
     * Bigorna: renomear e encantar com livro continuam; fundir com outra arma
     * tradicional ou consertar com ela, não.
     */
    @EventHandler
    public void bigorna(PrepareAnvilEvent e) {
        ItemStack a = e.getInventory().getFirstItem(), b = e.getInventory().getSecondItem();
        if (ehArma(b) || (ehArma(a) && b != null && !b.isEmpty() && b.getType() == a.getType()))
            e.setResult(null);
    }

    @EventHandler
    public void ferraria(PrepareSmithingEvent e) {
        for (ItemStack it : e.getInventory().getContents())
            if (ehArma(it)) {
                e.setResult(null);
                return;
            }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void naoDropar(org.bukkit.event.player.PlayerDropItemEvent e) {
        if (ehArma(e.getItemDrop().getItemStack()))
            e.setCancelled(true);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void naoJogarFora(org.bukkit.event.inventory.InventoryClickEvent e) {
        if ((e.getSlot() == -999 && ehArma(e.getCursor()))
                || ((e.getClick() == org.bukkit.event.inventory.ClickType.DROP
                        || e.getClick() == org.bukkit.event.inventory.ClickType.CONTROL_DROP)
                        && ehArma(e.getCurrentItem()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void guardarAoMorrer(org.bukkit.event.entity.PlayerDeathEvent e) {
        if (e.getKeepInventory())
            return;
        List<ItemStack> salvas = new ArrayList<>();
        e.getDrops().removeIf(it -> {
            if (ehArma(it)) {
                salvas.add(it.clone());
                return true;
            }
            return false;
        });
        if (!salvas.isEmpty())
            guardadasMorte.computeIfAbsent(e.getEntity().getUniqueId(), k -> new ArrayList<>()).addAll(salvas);
    }

    @EventHandler
    public void devolverAoRenascer(org.bukkit.event.player.PlayerRespawnEvent e) {
        List<ItemStack> salvas = guardadasMorte.remove(e.getPlayer().getUniqueId());
        if (salvas == null || salvas.isEmpty())
            return;
        org.bukkit.Bukkit.getScheduler().runTaskLater(p, () -> {
            if (!e.getPlayer().isOnline())
                return;
            for (ItemStack it : salvas)
                e.getPlayer().getInventory().addItem(it);
        }, 2L);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void imuneADano(org.bukkit.event.entity.EntityDamageEvent e) {
        if (e.getEntity() instanceof org.bukkit.entity.Item item && ehArma(item.getItemStack()))
            e.setCancelled(true);
    }
}
