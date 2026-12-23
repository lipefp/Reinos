package br.reinos.colonia;

/** Caixa inclusiva: não depende de Bukkit, pode ser testada sem mundo. */
public record Area(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
    public static Area entre(int x,int y,int z,int a,int b,int c) {
        return new Area(Math.min(x,a),Math.min(y,b),Math.min(z,c),Math.max(x,a),Math.max(y,b),Math.max(z,c));
    }
    public boolean contem(int x,int y,int z) {
        return x>=minX&&x<=maxX&&y>=minY&&y<=maxY&&z>=minZ&&z<=maxZ;
    }
    public boolean sobrepoe(Area a) {
        return minX<=a.maxX&&maxX>=a.minX&&minY<=a.maxY&&maxY>=a.minY&&minZ<=a.maxZ&&maxZ>=a.minZ;
    }
    public boolean tamanhoValido(int lado,int altura) {
        return (long)maxX-minX+1<=lado&&(long)maxZ-minZ+1<=lado&&(long)maxY-minY+1<=altura;
    }
}
