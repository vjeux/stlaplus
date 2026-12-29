import java.nio.file.*;
import java.util.*;
import tlc2.value.IMVPerm;
import tlc2.value.impl.*;

/**
 * The permutations that TLC makes of a SYMMETRY (`tlc2.value.impl.Symmetries`) beside TLC's own class. The same program runs twice, with the classes of the port in front of the jar and with the jar alone, and writes for each random set of functions how many permutations come out, a number for the whole list in its order, or
 * the error. Some of the first ones give the whole group, some only a part of it, some leave a model value where it is, and some are no permutations at all. Some names have a type, and some of these have the same hash: there TLC can fail when it compares two permutations, and whoever stops early must not hide that.
 *
 * `java -cp CLASSES:tla2tools.jar tests/spec/Groups.java COUNT [SEED]`. The last lines say how many groups have all permutations that are possible, how many are smaller, and which errors came: if one of these is missing, the test says nothing about it.
 */
public class Groups {
  static Random r;
  static int n(int k) { return r.nextInt(k); }
  static final String[] PLAIN = {"a", "b", "c", "d", "e", "f", "g"}, HASHED = {"Aa", "BB", "C", "D", "E", "F", "G"}, TYPED = {"t_a", "t_b", "t_c", "t_d", "t_e", "t_f", "t_g"}, BOTH = {"t_Aa", "t_BB", "t_C", "t_D", "t_E", "t_F", "t_G"};

  static List<int[]> all(int from, int k, int size) {
    List<int[]> l = new ArrayList<>();
    int[] p = new int[size];
    for (int i = 0; i < size; i++) p[i] = i;
    each(l, p, from, from + k, from);
    return l;
  }
  static void each(List<int[]> l, int[] p, int from, int to, int at) {
    if (at == to) { l.add(p.clone()); return; }
    for (int i = at; i < to; i++) { int x = p[at]; p[at] = p[i]; p[i] = x; each(l, p, from, to, at + 1); x = p[at]; p[at] = p[i]; p[i] = x; }
  }
  /** Where each of `size` values goes, for one of the first permutations. */
  static int[] one(int size) {
    int[] p = new int[size];
    for (int i = 0; i < size; i++) p[i] = i;
    int k = 2 + n(size - 1);
    if (n(3) == 0) { int[] at = r.ints(0, size).distinct().limit(k).toArray(); for (int i = 0; i < k; i++) p[at[i]] = at[(i + 1) % k]; }
    else for (int i = size - 1; i > 0; i--) { int j = n(i + 1), x = p[i]; p[i] = p[j]; p[j] = x; }
    if (n(12) == 0) p[n(size)] = n(size);
    return p;
  }

  static String of(long seed) {
    r = new Random(seed * 0x9E3779B97F4A7C15L); // the first numbers for seeds that are close to each other are close, too
    String[] names = n(4) > 0 ? PLAIN : n(3) == 0 ? HASHED : n(2) == 0 ? TYPED : BOTH;
    names = names.clone();
    if (names[0].length() > 1) Collections.shuffle(Arrays.asList(names), r);
    int size = 2 + n(5);
    List<int[]> l = new ArrayList<>();
    switch (n(4)) {
      case 0: { int a = 1 + n(size); l.addAll(all(0, a, size)); if (a < size) l.addAll(all(a, size - a, size)); break; }
      case 1: l.addAll(all(n(size - 1), 2, size)); // and the others as below
      default: for (int i = 1 + n(3); i > 0; i--) l.add(one(size));
    }
    boolean whole = n(3) > 0;
    Value[] f = new Value[l.size()];
    for (int i = 0; i < f.length; i++) {
      List<Value> d = new ArrayList<>(), v = new ArrayList<>();
      for (int j = 0; j < size; j++) if (whole || l.get(i)[j] != j) { d.add(ModelValue.make(names[j])); v.add(ModelValue.make(names[l.get(i)[j]])); }
      f[i] = new FcnRcdValue(d.toArray(new Value[0]), v.toArray(new Value[0]), false);
    }
    try {
      IMVPerm[] p = MVPerms.permutationSubgroup(new SetEnumValue(f, n(2) == 0));
      long h = 7;
      for (IMVPerm q : p) h = h * 1000003 + q.toString().hashCode();
      return size + " values, " + f.length + " functions: " + p.length + " permutations, " + Long.toHexString(h);
    } catch (RuntimeException | AssertionError e) { return size + " values, " + f.length + " functions: FAILS " + e; }
  }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("write")) {
      for (String[] l : new String[][] {PLAIN, HASHED, TYPED, BOTH}) for (String s : l) ModelValue.make(s);
      ModelValue.setValues();
      StringBuilder b = new StringBuilder();
      long t = System.nanoTime();
      for (int i = 0; i < Integer.parseInt(a[1]); i++) b.append(i).append(' ').append(of(Long.parseLong(a[2]) * 1000003 + i)).append('\n');
      Files.writeString(Path.of(a[3]), b);
      System.out.println((System.nanoTime() - t) / 1000000 + " ms");
      return;
    }
    String cp = System.getProperty("java.class.path");
    int cut = cp.lastIndexOf(java.io.File.pathSeparator);
    if (cut < 0) throw new Error("CLASSES and the jar");
    Path[] f = new Path[2];
    for (int i = 0; i < 2; i++) {
      f[i] = Files.createTempFile("groups", ".txt");
      Process p = new ProcessBuilder(ProcessHandle.current().info().command().get(), "-XX:-OmitStackTraceInFastThrow", "-cp", i == 0 ? cp.substring(cut + 1) : cp, System.getProperty("groups", "tests/spec/Groups.java"), "write", a[0], a.length > 1 ? a[1] : "1", f[i].toString()).redirectErrorStream(true).start();
      System.out.print((i == 0 ? "TLC: " : "here: ") + new String(p.getInputStream().readAllBytes()));
      if (p.waitFor() != 0) System.exit(1);
    }
    List<String> x = Files.readAllLines(f[0]), y = Files.readAllLines(f[1]);
    int bad = 0, part = 0, full = 0;
    Map<String, Integer> fails = new TreeMap<>();
    for (int i = 0; i < Math.max(x.size(), y.size()); i++) {
      String p = i < x.size() ? x.get(i) : "-", q = i < y.size() ? y.get(i) : "-";
      if (p.contains("FAILS")) fails.merge(p.replaceAll(".*FAILS |:.*", ""), 1, Integer::sum);
      else { String[] w = p.split(" "); int m = 1; for (int j = 2; j <= Integer.parseInt(w[1]); j++) m *= j; if (Integer.parseInt(w[5]) == m - 1) full++; else part++; }
      if (!p.equals(q) && bad++ < 10) System.out.println("DIFFERENT: " + p + "\n  and here " + q);
    }
    for (Path p : f) Files.delete(p);
    System.out.println(x.size() + " sets of functions, " + bad + " different; " + full + " give all permutations of their values, " + part + " only some; errors: " + fails);
    if (bad > 0) System.exit(1);
  }
}
