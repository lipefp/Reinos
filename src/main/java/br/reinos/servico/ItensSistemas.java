package br.reinos.servico;
import br.reinos.ReinosPlugin;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;

/** Catálogo único usado pelas receitas do servidor e pela exportação da wiki. */
public final class ItensSistemas implements Listener {
    private final ReinosPlugin p;
    public final NamespacedKey chave,volume;
    private final JsonObject itens;
    private final List<NamespacedKey> receitas=new ArrayList<>();
    public ItensSistemas(ReinosPlugin p){
        this.p=p;chave=new NamespacedKey(p,"item_sistema");volume=new NamespacedKey(p,"sangue_volume");
        try(var in=new InputStreamReader(Objects.requireNonNull(p.getResource("sistemas.json")),StandardCharsets.UTF_8)){
            itens=JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("itens");
        }catch(Exception e){throw new IllegalStateException("Catálogo de sistemas inválido",e);}
        for(var entrada:itens.entrySet()){
            JsonObject d=entrada.getValue().getAsJsonObject();if(!d.has("receita"))continue;
            JsonObject r=d.getAsJsonObject("receita");NamespacedKey k=new NamespacedKey(p,entrada.getKey());
            ShapedRecipe receita=new ShapedRecipe(k,criar(entrada.getKey()));
            receita.shape(r.getAsJsonArray("forma").asList().stream().map(JsonElement::getAsString).toArray(String[]::new));
            r.getAsJsonObject("legenda").entrySet().forEach(e->receita.setIngredient(e.getKey().charAt(0),Material.valueOf(e.getValue().getAsString())));
            Bukkit.removeRecipe(k);if(Bukkit.addRecipe(receita))receitas.add(k);
        }
    }
    public String id(ItemStack item){return item==null||!item.hasItemMeta()?null:item.getItemMeta().getPersistentDataContainer().get(chave,PersistentDataType.STRING);}
    public int sangue(ItemStack item){return item==null||!item.hasItemMeta()?0:Math.max(0,Math.min(capacidade(id(item)),item.getItemMeta().getPersistentDataContainer().getOrDefault(volume,PersistentDataType.INTEGER,0)));}
    public static int capacidade(String id){return "frasco_sangue".equals(id)?25:"balde_sangue".equals(id)?100:0;}
    public ItemStack criar(String id){return criar(id,capacidade(id));}
    public ItemStack criar(String id,int sangue){
        JsonObject d=itens.getAsJsonObject(id);if(d==null)throw new IllegalArgumentException(id);
        ItemStack item=new ItemStack(Material.valueOf(d.get("base").getAsString()));
        item.editMeta(meta->{
            meta.displayName(Component.text(d.get("nome").getAsString(),NamedTextColor.DARK_RED));
            List<Component> lore=new ArrayList<>();lore.add(Component.text(d.get("descricao").getAsString(),NamedTextColor.GRAY));
            meta.getPersistentDataContainer().set(chave,PersistentDataType.STRING,id);
            if(capacidade(id)>0){int valor=Math.max(0,Math.min(capacidade(id),sangue));meta.getPersistentDataContainer().set(volume,PersistentDataType.INTEGER,valor);lore.add(Component.text("Sangue: "+valor+"/"+capacidade(id),NamedTextColor.RED));}
            meta.lore(lore);
            if(meta instanceof PotionMeta pocao)pocao.setColor(Color.fromRGB(125,8,24));
        });
        item.setData(DataComponentTypes.MAX_STACK_SIZE,1);
        item.setData(DataComponentTypes.ITEM_MODEL,Key.key("reinos","sistemas/"+id));
        return item;
    }
    public static void entregar(Player pl,ItemStack item){pl.getInventory().addItem(item).values().forEach(s->pl.getWorld().dropItemNaturally(pl.getLocation(),s));}
    @EventHandler public void entrou(PlayerJoinEvent e){e.getPlayer().discoverRecipes(receitas);}
    @EventHandler(priority=EventPriority.HIGH) public void receita(PrepareItemCraftEvent e){
        Recipe r=e.getRecipe();
        if(r instanceof Keyed k&&receitas.contains(k.getKey())){
            for(ItemStack i:e.getInventory().getMatrix())if(id(i)!=null){e.getInventory().setResult(null);return;}
            return;
        }
        for(ItemStack i:e.getInventory().getMatrix())if(id(i)!=null){e.getInventory().setResult(null);return;}
    }
    @EventHandler(priority=EventPriority.LOW,ignoreCancelled=true) public void colocar(BlockPlaceEvent e){if(id(e.getItemInHand())!=null&&!("balde_sangue".equals(id(e.getItemInHand()))&&e.getBlockPlaced().getType()==Material.WATER))e.setCancelled(true);}
}
