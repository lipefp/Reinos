package br.reinos.regras;

import br.reinos.modelo.Dados;

/** Estado persistido junto do estoque: reiniciar ou repetir o pedido não cobra novamente. */
public final class Ampliacao {
    private Ampliacao() {}
    public static int trabalhoNecessario(int alvo) {
        return switch(alvo) { case 2 -> 60; case 3 -> 120; case 4 -> 200; default -> 300; };
    }
    public static int populacao(int alvo) { return switch(alvo) { case 2 -> 3; case 3 -> 5; case 4 -> 8; default -> 10; }; }
    public static int lealdade(int alvo) { return Math.min(70, 50+5*alvo); }
    public static boolean iniciar(Dados.Reino r) {
        if(r.ampliacaoAlvo!=0) return r.ampliacaoAlvo==r.nivel+1;
        var custo=Regras.recursosParaNivel(r.nivel+1);
        if(custo.entrySet().stream().anyMatch(e->r.estoque.getOrDefault(e.getKey(),0)<e.getValue()))return false;
        custo.forEach((k,v)->r.estoque.merge(k,-v,Integer::sum));
        r.ampliacaoAlvo=r.nivel+1;r.ampliacaoProgresso=0;
        return true;
    }
    public static void trabalhar(Dados.Reino r,int unidades) {
        if(r.ampliacaoAlvo==r.nivel+1 && unidades>0)
            r.ampliacaoProgresso=(int)Math.min(trabalhoNecessario(r.ampliacaoAlvo),(long)r.ampliacaoProgresso+unidades);
    }
    public static boolean pronta(Dados.Reino r) {
        return r.ampliacaoAlvo==r.nivel+1 && r.ampliacaoProgresso>=trabalhoNecessario(r.ampliacaoAlvo);
    }
    public static boolean concluir(Dados.Reino r,long agora) {
        if(!pronta(r))return false;
        r.nivel=r.ampliacaoAlvo;r.nivelDesde=agora;
        r.obraPagaAte=r.nivel;r.pedidoObra=r.nivel;
        r.ampliacaoAlvo=0;r.ampliacaoProgresso=0;r.patrulhasEtapa=0;
        return true;
    }
}
