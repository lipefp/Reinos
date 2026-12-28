package br.reinos.regras;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bukkit.util.Vector;

/** Geometria dos efeitos dos poderes: devolve pontos relativos, sem depender do servidor. */
public final class FormasEfeito {
   private FormasEfeito() {
   }

   /** Direções unitárias dentro do cone; {@code cosseno} é o mesmo limite usado para acertar os alvos. */
   public static List<Vector> cone(Vector dir, double cosseno, int n, Random r) {
      Vector f = dir.clone().normalize();
      Vector lado = lado(f);
      Vector cima = lado.clone().crossProduct(f);
      List<Vector> l = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
         double c = 1.0 - r.nextDouble() * (1.0 - cosseno);
         double s = Math.sqrt(1.0 - c * c);
         double a = r.nextDouble() * Math.PI * 2.0;
         l.add(f.clone().multiply(c).add(lado.clone().multiply(Math.cos(a) * s)).add(cima.clone().multiply(Math.sin(a) * s)));
      }
      return l;
   }

   /** Círculo no chão. */
   public static List<Vector> anel(double raio, int n, double fase) {
      List<Vector> l = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
         double a = fase + i * Math.PI * 2.0 / n;
         l.add(new Vector(Math.cos(a) * raio, 0.0, Math.sin(a) * raio));
      }
      return l;
   }

   /** Meia-lua à frente de quem golpeia, de 70° de um lado a 70° do outro, subindo de {@code -altura} a {@code +altura}. */
   public static List<Vector> corte(Vector dir, double raio, double altura, int n) {
      Vector lado = lado(dir);
      Vector frente = new Vector(0, 1, 0).crossProduct(lado);
      List<Vector> l = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
         double t = n == 1 ? 0.0 : i * 2.0 / (n - 1) - 1.0;
         double a = Math.toRadians(70.0 * t);
         l.add(frente.clone().multiply(Math.cos(a) * raio).add(lado.clone().multiply(Math.sin(a) * raio)).setY(altura * t));
      }
      return l;
   }

   /** Pontos de um círculo com espaço parecido entre eles, sem passar do limite. */
   public static int pontos(double raio, int limite) {
      return Math.max(8, Math.min(limite, (int)Math.round(raio * 8.0)));
   }

   private static Vector lado(Vector dir) {
      Vector l = new Vector(-dir.getZ(), 0.0, dir.getX());
      return l.lengthSquared() < 1.0E-6 ? new Vector(1, 0, 0) : l.normalize();
   }
}
