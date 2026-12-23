/** Constructors that write volatile fields, also when others see the object before the constructor has ended. */
public class Volatiles {
  static Volatiles seen;
  volatile int a = 1, b;
  volatile long c = 5;
  volatile Object o = "x";
  volatile boolean z;
  Volatiles() { b = 2; z = true; }
  Volatiles(int n) { this(); a = n; o = null; }
  Volatiles(String s) { seen = this; a = s.length(); o = s; c += a; }
  Volatiles(Volatiles other) { other.a = 9; a = other.a + 1; other.o = this; }
  static class Sub extends Volatiles { volatile int d = a + 1; Sub() { super(7); d += b; } Sub(boolean leak) { super("four"); d = 3; } }
  static class Leak { volatile int v; Leak() { v = 1; start(); v = 3; } void start() { Leak l = this; Thread t = new Thread(() -> { while (l.v == 1) l.v = 2; }); t.start(); try { t.join(); } catch (InterruptedException e) { } System.out.println("in " + v); } }
  public String toString() { return a + " " + b + " " + c + " " + (o == null || o instanceof String ? o : "object") + " " + z; }
  public static void main(String[] x) {
    System.out.println(new Volatiles()); System.out.println(new Volatiles(4)); System.out.println(new Volatiles("abc")); System.out.println(seen);
    Volatiles v = new Volatiles(); System.out.println(new Volatiles(v)); System.out.println(v);
    Sub s = new Sub(); System.out.println(s + " " + s.d); s = new Sub(true); System.out.println(s + " " + s.d + " " + (seen == s));
    System.out.println(new Leak().v);
  }
}
