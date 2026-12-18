package br.reinos.regras;
import java.util.UUID;
public record PosicaoBloco(UUID mundo,int x,int y,int z) {
    public String chave(){return mundo+"_"+x+"_"+y+"_"+z;}
    public static PosicaoBloco ler(String texto){String[] p=texto.split("_");if(p.length!=4)throw new IllegalArgumentException(texto);return new PosicaoBloco(UUID.fromString(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]));}
}
