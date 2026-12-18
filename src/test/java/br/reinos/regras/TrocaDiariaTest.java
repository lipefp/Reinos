package br.reinos.regras;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrocaDiariaTest {
    @Test void renovaNoAmanhecerESemEsperarVinteEQuatroHorasReais() {
        assertEquals(0,TrocaDiaria.dia(23_999));
        assertEquals(1,TrocaDiaria.dia(24_000));
        assertTrue(TrocaDiaria.disponivel(-1,0));
        assertFalse(TrocaDiaria.disponivel(0,0));
        assertTrue(TrocaDiaria.disponivel(0,1));
        assertFalse(TrocaDiaria.disponivel(4,2),"Recuar o relógio não deve reabrir a cota");
    }
    @Test void ofertaDeOntemNaoPodeSerConfirmadaDepoisDaRenovacao() {
        assertTrue(TrocaDiaria.ofertaAtual(2,2));
        assertFalse(TrocaDiaria.ofertaAtual(2,3));
    }
    @Test void identidadeSobreviveARespawnESeparaMundosReinosECidadaos() {
        UUID mundo=UUID.randomUUID();
        String chave=TrocaDiaria.cidadao(mundo,"reino.a",0);
        assertEquals(chave,TrocaDiaria.cidadao(mundo,"reino.a",0));
        assertFalse(chave.contains("."),"Chave segura em caminhos YAML");
        assertNotEquals(chave,TrocaDiaria.cidadao(mundo,"reino.a",1));
        assertNotEquals(chave,TrocaDiaria.cidadao(mundo,"reino.b",0));
        assertNotEquals(chave,TrocaDiaria.cidadao(UUID.randomUUID(),"reino.a",0));
    }
    @Test void cotaPersisteSemBloquearOutroJogadorOuOutroCidadao() throws Exception {
        UUID mundo=UUID.randomUUID(), ana=UUID.randomUUID(), bia=UUID.randomUUID();
        String cidadao=TrocaDiaria.cidadao(mundo,"reino",0);
        String registro=TrocaDiaria.registro(ana,cidadao);
        var y=new org.bukkit.configuration.file.YamlConfiguration();y.set(registro,3L);
        var recarregado=new org.bukkit.configuration.file.YamlConfiguration();recarregado.loadFromString(y.saveToString());
        assertFalse(TrocaDiaria.disponivel(recarregado.getLong(registro,-1),3));
        assertTrue(TrocaDiaria.disponivel(recarregado.getLong(TrocaDiaria.registro(bia,cidadao),-1),3));
        assertTrue(TrocaDiaria.disponivel(recarregado.getLong(TrocaDiaria.registro(ana,TrocaDiaria.cidadao(mundo,"reino",1)),-1),3));
        assertTrue(TrocaDiaria.disponivel(recarregado.getLong(registro,-1),4));
    }

}
