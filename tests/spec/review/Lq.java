import java.nio.file.*; import java.util.*;
/** Lq DIR SEED COUNT: wide queues of states with large parts that mostly stay as they are: 3 or 4 counters, and one or two large values that some steps change a little. */
public class Lq { static Random r; static String p(String... a) { return a[r.nextInt(a.length)]; }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); long seed = Long.parseLong(a[1]);
    for (int i = 0; i < Integer.parseInt(a[2]); i++) { r = new Random((seed * 900001L + i) * 0x9E3779B97F4A7C15L); int c = 3 + r.nextInt(2), top = c == 3 ? 18 + r.nextInt(14) : 9 + r.nextInt(5); String[] cs = {"a", "b", "c", "e"}; int m = 1 + r.nextInt(2); List<String> v = new ArrayList<>(); for (int j = 0; j < c; j++) v.add(cs[j]); StringBuilder init = new StringBuilder("Init == a = 0"); for (int j = 1; j < c; j++) init.append(" /\\ " + cs[j] + " = 0"); String[] ch = new String[m];
      for (int j = 0; j < m; j++) { String x = "v" + j; v.add(x); int k = 20 + r.nextInt(160), q = 10 + r.nextInt(50); switch (r.nextInt(9)) {
        case 0: init.append(" /\\ " + x + " = [i \\in 0.." + k + " |-> i * 1000]"); ch[j] = "[" + x + " EXCEPT ![#] = 7]"; break;
        case 1: init.append(" /\\ " + x + " = [i \\in 0.." + k + " |-> {j \\in 0.." + q + " : j # i % " + q + "}]"); ch[j] = "[" + x + " EXCEPT ![#] = {1, 2}]"; break;
        case 2: init.append(" /\\ " + x + " = [i \\in 1.." + k + " |-> <<i, i + 1, i + 2>>]"); ch[j] = "[" + x + " EXCEPT ![# + 1] = <<0, 0, 0>>]"; break;
        case 3: init.append(" /\\ " + x + " = {i * 3 : i \\in 0.." + q + "}"); ch[j] = x + " \\cup {#}"; break;
        case 4: init.append(" /\\ " + x + " = {i * 3 : i \\in 0.." + (k * 20) + "}"); ch[j] = x + " \\cup {#}"; break;
        case 5: init.append(" /\\ " + x + " = [i \\in 0.." + (k * 10) + " |-> i]"); ch[j] = "[" + x + " EXCEPT ![#] = 7]"; break;
        case 6: init.append(" /\\ " + x + " = [i \\in 0.." + (k / 4) + " |-> [j \\in 0.." + q + " |-> 0]]"); ch[j] = "[" + x + " EXCEPT ![# % 5][1] = #]"; break;
        case 7: init.append(" /\\ " + x + " = [p |-> [i \\in 0.." + k + " |-> \"text\"], q |-> {{i, i + 1} : i \\in 0.." + q + "}]"); ch[j] = "[" + x + " EXCEPT !.p[#] = \"other\"]"; break;
        default: init.append(" /\\ " + x + " = 0.." + (k * 50)); ch[j] = "0..(" + (k * 50) + " + #)"; } }
      StringBuilder n = new StringBuilder("Next == "); for (int j = 0; j < c; j++) { if (j > 0) n.append("\n        \\/ "); else n.append("\\/ "); n.append(cs[j] + " < " + top + " /\\ " + cs[j] + "' = " + cs[j] + " + 1"); for (int z = 0; z < c; z++) if (z != j) n.append(" /\\ " + cs[z] + "' = " + cs[z]); for (int z = 0; z < m; z++) n.append(j == 0 && r.nextInt(3) == 0 ? " /\\ v" + z + "' = " + ch[z].replace("#", "a") : " /\\ UNCHANGED v" + z); }
      String name = "Q" + i; Files.writeString(d.resolve(name + ".tla"), "---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets\nVARIABLES " + String.join(", ", v) + "\n" + init + "\n" + n + "\n====\n"); Files.writeString(d.resolve(name + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); } } }
