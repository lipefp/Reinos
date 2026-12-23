package br.reinos.colonia;
public final class AreaTeste {
    static int total;
    static void verifica(boolean ok){if(!ok)throw new AssertionError("Teste "+(total+1));total++;}
    public static void main(String[] args) {
        Area a=Area.entre(8,110,19,1,90,5);
        verifica(a.minX()==1); verifica(a.minY()==90); verifica(a.minZ()==5);
        verifica(a.maxX()==8); verifica(a.maxY()==110); verifica(a.maxZ()==19);
        verifica(a.contem(1,90,5)); verifica(a.contem(8,110,19));
        verifica(!a.contem(9,110,19)); verifica(!a.contem(8,89,19));
        verifica(a.sobrepoe(Area.entre(8,99,19,9,110,22)));
        verifica(!a.sobrepoe(Area.entre(9,90,5,10,110,19)));
        verifica(!a.sobrepoe(Area.entre(1,111,5,8,113,19)));
        verifica(a.tamanhoValido(15,21));verifica(!a.tamanhoValido(14,21));
        verifica(!a.tamanhoValido(15,20));
        System.out.println(total+" verificações de geometria OK");
    }
}
