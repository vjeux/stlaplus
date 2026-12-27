package stla.spec;

import java.util.*;

/**
 * FewT SEED COUNT: the possible error models of a temporal property, put together again (`Live.Few`), against the plain list of them. The models are made as TLC makes them, from conditions that each hold in one way or another, and also at random; the tests that hold in a component are random.
 */
public final class FewT {
  public static void main(String[] a) {
    Random r = new Random(Long.parseLong(a[0])); int count = Integer.parseInt(a[1]); long asked = 0, yes = 0, shorter = 0, all = 0, places = 0;
    for (int t = 0; t < count; t++) {
      int sw = 1 + r.nextInt(2), pw = 1 + r.nextInt(2), n = (sw + pw) * Records.WORD, kinds = 2 + r.nextInt(Math.min(40, n - 2)); List<Integer> names = new ArrayList<>(); for (int i = 0; i < n; i++) names.add(i); Collections.shuffle(names, r); names = names.subList(0, kinds); List<Set<Integer>> m = new ArrayList<>(); m.add(new HashSet<>());
      if (r.nextInt(3) > 0) for (int c = 0, z = 1 + r.nextInt(9); c < z && m.size() < 3000; c++) { List<Set<Integer>> next = new ArrayList<>(); int ways = 1 + r.nextInt(3); for (int w = 0; w < ways; w++) { Set<Integer> x = new HashSet<>(); for (int i = 0, k = r.nextInt(3); i < k; i++) x.add(names.get(r.nextInt(kinds))); for (Set<Integer> y : m) { Set<Integer> u = new HashSet<>(y); u.addAll(x); next.add(u); } } m = next; }
      else { m.clear(); for (int i = 0, z = 1 + r.nextInt(300); i < z; i++) { Set<Integer> x = new HashSet<>(); for (int k = r.nextInt(6); k > 0; k--) x.add(names.get(r.nextInt(kinds))); m.add(x); } }
      long[][] state = new long[m.size()][sw], step = new long[m.size()][pw]; for (int i = 0; i < m.size(); i++) for (int x : m.get(i)) if (x < sw * Records.WORD) state[i][x / Records.WORD] |= 1L << x % Records.WORD; else { int y = x - sw * Records.WORD; step[i][y / Records.WORD] |= 1L << y % Records.WORD; }
      Live.Few f = Live.Few.of(state, step); all++; if (f == null) continue; shorter++; places += f.size();
      for (int q = 0; q < 200; q++) {
        long[] st = new long[sw], sp = new long[pw]; int p = r.nextInt(101); for (int x : names) if (r.nextInt(100) < p) { if (x < sw * Records.WORD) st[x / Records.WORD] |= 1L << x % Records.WORD; else { int y = x - sw * Records.WORD; sp[y / Records.WORD] |= 1L << y % Records.WORD; } }
        boolean want = false; for (int i = 0; i < state.length && !want; i++) { boolean g = true; for (int w = 0; w < sw; w++) g &= (state[i][w] & ~st[w]) == 0; for (int w = 0; w < pw; w++) g &= (step[i][w] & ~sp[w]) == 0; want = g; }
        asked++; if (want) yes++; if (f.may(st, sp) != want) { System.out.println("DIFFERENT: set " + t + ", " + state.length + " models, the list says " + want); System.exit(1); }
      }
    }
    System.out.println("ok " + asked + " questions, " + yes + " of them true; " + shorter + " of " + all + " sets of models were put together, with " + places / Math.max(1, shorter) + " places on average");
  }
}
