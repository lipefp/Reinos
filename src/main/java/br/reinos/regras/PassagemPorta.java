package br.reinos.regras;

/** Largura de colisão dos moradores nas portas comuns. */
public final class PassagemPorta {
   private PassagemPorta() {}

   /**
    * A porta de madeira aberta deixa 0,8125 de vão, deslocado para um lado. Quem anda pelo meio do
    * bloco só passa com até 0,625 de largura. O corpo visível conserva o tamanho da raça.
    */
   public static double escala(double daRaca) {
      return daRaca > 1.0 && daRaca <= 1.25 ? 1.0 : daRaca;
   }
}
