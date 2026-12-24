public class Order {
  int x = 1;
  static int s = 1;
  int[] a = {1, 2, 3};
  int bump() { return ++x; }
  static int sbump() { return ++s; }
  int[] swap() { a = new int[] {7, 8, 9}; return a; }
  static class R { void m(int p, int q) { System.out.println(p + " " + q); } void o(Object p, Object q) { System.out.println(p + " " + q); } }
  static void st(int p, int q, int r) { System.out.println(p + " " + q + " " + r); }
  Object cur = "one";
  Object next() { Object o = cur; cur = "two"; return cur; }
  void run(R r) {
    r.m(x, bump());
    r.m(s, sbump());
    r.o(cur, next());
    int y = 5;
    st(y, x, y = bump());
    st(y, s, y = sbump());
    r.m(a[0], swap()[0]);
    System.out.println(x + bump() * x);
    System.out.println("" + x + bump() + x);
    int[] b = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    b[x] = bump();
    b[x] += bump();
    for (int v : b) System.out.print(v + " ");
    System.out.println();
  }
  static Order first = new Order(5);
  static Object late = null;
  static int lateInt = 0;
  static boolean lateBool = false;
  static int lateFive = 5;
  Order() {}
  Order(int k) { late = "set"; lateInt = 9; lateBool = true; lateFive = 6; }
  static class Up { static int seen = Down.v; static Object o = Down.w; }
  static class Down extends Up { static int v = 5; static Object w = "w"; static int k = 7; }
  public static void main(String[] args) {
    new Order().run(new R());
    System.out.println(late + " " + lateInt + " " + lateBool + " " + lateFive);
    System.out.println(Down.k + " " + Up.seen + " " + Up.o + " " + Down.v);
  }
}
