package br.reinos.regras;

import java.util.*;
import java.util.function.Predicate;

/** Caminho limitado a células submersas; não atravessa paredes ou atalha pela superfície. */
public final class CaminhoAquatico {
    private CaminhoAquatico() {}
    public record Ponto(int x,int y,int z) {
        public int distancia(Ponto p) { return Math.abs(x-p.x)+Math.abs(y-p.y)+Math.abs(z-p.z); }
    }
    private record Passo(Ponto ponto,int custo,int estimativa) {}
    public static List<Ponto> buscar(Ponto inicio,Ponto fim,Predicate<Ponto> livre,int limite) {
        if(inicio.equals(fim))return List.of();
        if(!livre.test(fim))return List.of();
        PriorityQueue<Passo> fila=new PriorityQueue<>(Comparator.comparingInt(Passo::estimativa));
        Map<Ponto,Integer> custo=new HashMap<>();Map<Ponto,Ponto> anterior=new HashMap<>();
        custo.put(inicio,0);fila.add(new Passo(inicio,0,inicio.distancia(fim)));
        int[][] direcoes={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(int visitados=0;!fila.isEmpty()&&visitados<limite;visitados++) {
            Passo p=fila.poll();
            if(p.custo()!=custo.getOrDefault(p.ponto(),Integer.MAX_VALUE))continue;
            if(p.ponto().equals(fim)) {
                LinkedList<Ponto> caminho=new LinkedList<>();Ponto atual=fim;
                while(!atual.equals(inicio)){caminho.addFirst(atual);atual=anterior.get(atual);}
                return List.copyOf(caminho);
            }
            for(int[] d:direcoes) {
                Ponto q=new Ponto(p.ponto().x()+d[0],p.ponto().y()+d[1],p.ponto().z()+d[2]);
                int novo=p.custo()+1;
                if(novo>=custo.getOrDefault(q,Integer.MAX_VALUE)||!livre.test(q))continue;
                custo.put(q,novo);anterior.put(q,p.ponto());fila.add(new Passo(q,novo,novo+q.distancia(fim)));
            }
        }
        return List.of();
    }
}
