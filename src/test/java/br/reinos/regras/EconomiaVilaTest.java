package br.reinos.regras;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EconomiaVilaTest {
    @Test
    void divideProducaoEntreVilaECidadao() {
        var meio = EconomiaVila.dividir(10.0, 50);
        assertEquals(5.0, meio.paraVila(), 1e-9);
        assertEquals(5.0, meio.paraCidadao(), 1e-9);

        var generosa = EconomiaVila.dividir(10.0, 20);
        assertEquals(2.0, generosa.paraVila(), 1e-9);
        assertEquals(8.0, generosa.paraCidadao(), 1e-9);

        var tudoVila = EconomiaVila.dividir(10.0, 100);
        assertEquals(10.0, tudoVila.paraVila(), 1e-9);
        assertEquals(0.0, tudoVila.paraCidadao(), 1e-9);

        var tudoCid = EconomiaVila.dividir(10.0, 0);
        assertEquals(0.0, tudoCid.paraVila(), 1e-9);
        assertEquals(10.0, tudoCid.paraCidadao(), 1e-9);
    }

    @Test
    void cotaAfetaFelicidadeEProdutividade() {
        assertEquals(0, EconomiaVila.ajusteFelicidadePorCota(50));
        assertTrue(EconomiaVila.ajusteFelicidadePorCota(10) > 15, "cota baixa aumenta felicidade");
        assertTrue(EconomiaVila.ajusteFelicidadePorCota(90) < -30, "cota abusiva derruba felicidade");

        int feliz = EconomiaVila.alvoFelicidade(5, 1.0, 20, false, false, false, false);
        int justo = EconomiaVila.alvoFelicidade(5, 1.0, 50, false, false, false, false);
        int pesado = EconomiaVila.alvoFelicidade(5, 1.0, 90, false, false, false, false);
        assertTrue(feliz > justo && justo > pesado);
        assertTrue(EconomiaVila.multiplicadorProdutividade(85) > EconomiaVila.multiplicadorProdutividade(60));
        assertTrue(EconomiaVila.multiplicadorProdutividade(60) > EconomiaVila.multiplicadorProdutividade(20));
    }

    @Test
    void impostosEscalamComTaxaEQuedaDeHumor() {
        double normal = EconomiaVila.impostoEfetivoPorHora(6, 2, 1.0, 70);
        double alto = EconomiaVila.impostoEfetivoPorHora(6, 2, 2.0, 70);
        double revoltado = EconomiaVila.impostoEfetivoPorHora(6, 2, 2.0, 15);
        assertEquals(normal * 2.0, alto, 1e-9);
        assertTrue(revoltado < alto * 0.5, "povo revoltado sonega parte dos impostos");
    }

    @Test
    void bairroECasaPrivadaRestringemCasasDeCidadaos() {
        var r = new br.reinos.modelo.Dados.Reino("teste", "Teste");
        assertTrue(br.reinos.servico.Evolucao.casaPermitidaParaCidadao(r, 10, 10));

        r.casasPrivadas.add("10,64,10,8");
        assertFalse(br.reinos.servico.Evolucao.casaPermitidaParaCidadao(r, 12, 12), "dentro da casa privada");
        assertTrue(br.reinos.servico.Evolucao.casaPermitidaParaCidadao(r, 30, 30), "fora da casa privada");

        r.bairroCidadaos = "40,64,40,15";
        assertTrue(br.reinos.servico.Evolucao.casaPermitidaParaCidadao(r, 45, 42), "dentro do bairro");
        assertFalse(br.reinos.servico.Evolucao.casaPermitidaParaCidadao(r, 100, 100), "fora do bairro");
    }
}
