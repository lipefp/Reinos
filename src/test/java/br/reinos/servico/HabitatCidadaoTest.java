package br.reinos.servico;

import br.reinos.modelo.Raca;
import java.lang.reflect.Proxy;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Testa a política com interfaces simuladas; não representa navegação observada no Minecraft. */
class HabitatCidadaoTest {
    private Location local(long hora, boolean chuva, int teto, int luz, Material material, World.Environment ambiente) {
        Block bloco=(Block)Proxy.newProxyInstance(Block.class.getClassLoader(),new Class<?>[]{Block.class},(p,m,a)->switch(m.getName()){
            case "getType" -> material;
            case "getBlockData" -> null;
            case "getLightFromSky" -> (byte)luz;
            default -> throw new UnsupportedOperationException(m.getName());
        });
        World mundo=(World)Proxy.newProxyInstance(World.class.getClassLoader(),new Class<?>[]{World.class},(p,m,a)->switch(m.getName()){
            case "getEnvironment" -> ambiente;
            case "getTime" -> hora;
            case "hasStorm" -> chuva;
            case "getHighestBlockYAt" -> teto;
            case "getBlockAt" -> bloco;
            default -> throw new UnsupportedOperationException(m.getName());
        });
        return new Location(mundo,0,65.6,0);
    }
    @Test void queimaSoComSolDiretoESemAguaOuTeto() {
        assertTrue(HabitatCidadao.exposto(local(1000,false,64,15,Material.AIR,World.Environment.NORMAL)));
        assertFalse(HabitatCidadao.exposto(local(13000,false,64,15,Material.AIR,World.Environment.NORMAL)));
        assertFalse(HabitatCidadao.exposto(local(1000,true,64,15,Material.AIR,World.Environment.NORMAL)));
        assertFalse(HabitatCidadao.exposto(local(1000,false,66,14,Material.AIR,World.Environment.NORMAL)),"Teto baixo acima dos olhos já é abrigo");
        assertFalse(HabitatCidadao.exposto(local(1000,false,64,15,Material.WATER,World.Environment.NORMAL)));
        assertFalse(HabitatCidadao.exposto(local(1000,false,64,15,Material.AIR,World.Environment.NETHER)));
    }
    @Test void sensibilidadeSolarNaoConfundeMumiaOuElfoComVampiro() {
        assertTrue(HabitatCidadao.temeSol(Raca.VAMPIRO));
        assertTrue(HabitatCidadao.temeSol(Raca.MORTO_VIVO));
        assertFalse(HabitatCidadao.temeSol(Raca.MUMIA));
        assertFalse(HabitatCidadao.temeSol(Raca.ELFO));
    }
}
