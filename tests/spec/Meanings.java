import java.nio.file.*; import java.util.*;
/**
 * Meanings DIR SEED COUNT: writes specifications in which a variable has two meanings inside of ENABLED. An instance, or one inside of another, puts something in place of the variables, and its ENABLED asks for definitions with arguments and with names of a LET, in this state and in the next one (`UNCHANGED D(v)`, `D(v)' = D(v)`).
 * Most of these definitions hand a LAMBDA or an operator to one in Java, and that one asks without a prime (`found/EnabledOfAnArgument`, M63). Nothing prints: all answers stand in the variable `out`, so the files of `-dump` have to be the same. `Output.java` or a comparison of all states says so.
 * Of 1,500 with the seeds 1 to 1500, 230 had other states or another exit code without the repair, and 5 more another text of an error.
 */
public class Meanings {
  private static Random r; @SafeVarargs private static <T> T one(T... l) { return l[r.nextInt(l.length)]; }
  /** A condition on the member x and on the names n, k, v, w; `z` is the name of a LET. */
  private static String asks(String x, boolean let) { return one("%s = %s", "%s < %s", "%s # %s", "%s <= %s").formatted(let ? one("n", "n", "n", "k", "v", "w", "z") : one("n", "n", "n", "k", "v", "w"), one(x, "k", "1", "n", "v", "w")); }
  private static String body(int kind, int number, String s, boolean let) {
    return switch (kind) {
      case 0 -> "Len(SelectSeq(" + s + ", LAMBDA x : " + asks("x", let) + "))"; case 1 -> "SelectSeq(" + s + ", LAMBDA x : " + asks("x", let) + ")"; case 2 -> "Len(SelectSeq(" + s + ", T" + number + "))";
      case 3 -> "SortSeq(" + s + ", LAMBDA x, y : IF " + asks("x", let) + " THEN x < y ELSE y < x)"; case 4 -> "FoldFunction(LAMBDA x, y : IF " + asks("x", let) + " THEN x + y ELSE y, 0, " + s + ")"; case 5 -> "Cardinality({x \\in 0..2 : " + asks("x", let) + "})"; case 6 -> "n + k";
      case 7 -> "FoldSet(LAMBDA x, y : IF " + asks("x", let) + " THEN x + y ELSE y, 0, 0..2)"; case 8 -> "(IF " + asks("1", let) + " THEN n ELSE Len(SelectSeq(" + s + ", LAMBDA x : " + asks("x", let) + ")))"; default -> "[x \\in Nat |-> " + one("n", "n + x", "v") + "][1]";
    };
  }
  public static void main(String[] a) throws Exception {
    Path dir = Files.createDirectories(Path.of(a[0])); int seed = Integer.parseInt(a[1]), count = Integer.parseInt(a[2]);
    for (int i = 0; i < count; i++) {
      r = new Random(((long) seed + i) * 0x9E3779B97F4A7C15L); String name = "Me" + (seed + i); StringBuilder d = new StringBuilder(); List<String> names = new ArrayList<>(); int n = 2 + r.nextInt(3);
      for (int j = 0; j < n; j++) {
        int kind = r.nextInt(10); boolean let = r.nextInt(20) < 7 && kind != 2; if (kind == 2) d.append("T" + j + "(x) == " + one("x = v", "x < w", "x = k", "x # v") + "\n"); String e = body(kind, j, one("<<n, 1, 2>>", "<<v, w, k>>", "<<n, n, 0>>", "<<0, 1, 2>>"), let);
        if (let) e = "LET z == " + one("n", "v", "w", "n + 1", "v + n") + " IN " + e; d.append("S" + j + "(n) == " + e + "\n"); names.add("S" + j); if (r.nextInt(10) < 3) { d.append("R" + j + "(n) == S" + j + "(" + one("n", "n", "v", "n + 1") + ")\n"); names.add("R" + j); }
      }
      for (int j = 0; j < 3; j++) {
        String call = names.get(r.nextInt(names.size())) + "(" + one("v", "w", "v", "w", "k", "n", "v + 1", "0") + ")"; List<String> l = new ArrayList<>(List.of("v' = " + one("v", "1", "w", "0"), "w' = " + one("2", "w", "v", "1"))); Collections.shuffle(l, r);
        if (r.nextInt(6) == 0) l.add(call + "' = " + call); else l.add(r.nextInt(15) == 0 ? 1 : 2, one("UNCHANGED %s", "UNCHANGED %s", "UNCHANGED <<%s>>", "UNCHANGED <<%s, v>>", "UNCHANGED <<w, %s>>").formatted(call));
        d.append("E" + j + "(n) == " + one("", "", "\\E m \\in {n, 1} : ") + "ENABLED (" + String.join(" /\\ ", l) + ")\n");
      }
      Files.writeString(dir.resolve(name + "Inst.tla"), "---- MODULE " + name + "Inst ----\nEXTENDS Integers, Sequences, FiniteSets, TLC, Functions, FiniteSetsExt\nCONSTANT k\nVARIABLES v, w\n" + d + "====\n"); boolean two = r.nextInt(5) < 2;
      if (two) Files.writeString(dir.resolve(name + "Mid.tla"), "---- MODULE " + name + "Mid ----\nCONSTANT k\nVARIABLES v, w\nH == INSTANCE " + name + "Inst WITH v <- " + one("v, w <- w", "w, w <- v") + "\nE0(n) == H!E0(n)\nE1(n) == H!E1(n)\nE2(n) == H!E2(n)\n====\n");
      StringBuilder row = new StringBuilder(); for (int j = 0; j < 3; j++) for (int q = 1; q < 3; q++) row.append(row.isEmpty() ? "" : ", ").append("J(" + q + ")!E" + j + "(" + one("0", "1", "v", "w") + ")"); String put = one("v <- w, w <- v", "v <- w, w <- v", "v <- v, w <- w", "v <- w, w <- w", "v <- v + 1, w <- v", "v <- (v + w) % 3, w <- w");
      Files.writeString(dir.resolve(name + ".tla"), "---- MODULE " + name + " ----\nEXTENDS Integers\nVARIABLES v, w, out\nJ(q) == INSTANCE " + name + (two ? "Mid" : "Inst") + " WITH " + put + ", k <- q\nInit == v \\in 0..2 /\\ w \\in 0..2 /\\ out = <<>>\nNext == out = <<>> /\\ v' = v /\\ w' = w /\\ out' = <<" + row + ">>\n====\n");
      Files.writeString(dir.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
    }
  }
}
