package br.reinos.regras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.reinos.modelo.Raca;
import org.junit.jupiter.api.Test;

class PassagemPortaTest {
   @Test
   void racasDePorteComumCabemNaPortaDeMadeiraAberta() {
      for (Raca raca : Raca.values()) {
         if (raca.escala <= 1.25) assertTrue(0.6 * PassagemPorta.escala(raca.escala) < 0.625, raca.name());
      }
   }

   @Test
   void corposPequenosEMeioGiganteConservamAEscala() {
      assertEquals(0.55, PassagemPorta.escala(0.55));
      assertEquals(1.0, PassagemPorta.escala(1.0));
      assertEquals(1.5, PassagemPorta.escala(1.5));
   }
}
