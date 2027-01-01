package pcal;

import java.nio.file.*;
import java.util.*;

/** Whether the shorter ways of `Validator` to take tabs out and to find "PlusCal" do the same as TLC's: `java pcal.PlusCal SEED ROUNDS [FILES...]`, with lines made by chance and with the lines of files. Ends with 1 if not. */
public class PlusCal {
  static int bad, found, none, tabs;
  static String find(boolean ours, Vector<String> l, int one, int two) { IntPair p = new IntPair(one, two); String r; try { if (ours) Validator.findPlusCal(l, p); else ParseAlgorithm.FindToken("PlusCal", l, p, ""); r = "found"; } catch (Throwable e) { r = e.getClass().getName() + " " + e.getMessage(); } return r + " " + p.one + " " + p.two; }
  static void check(List<String> text, Random r) {
    Vector<String> a = trans.removeTabs(text), b = Validator.removeTabs(text); /* the places count as well: an exception in a broken algorithm says how many there are */ if (!a.equals(b) || a.capacity() != b.capacity()) { bad++; System.out.println("TABS " + text + " " + a + " " + b); } for (String l : text) if (l.indexOf('\t') >= 0) tabs++;
    List<int[]> from = new ArrayList<>(); from.add(new int[] {0, 0}); for (int i = 0; i < 4 && !a.isEmpty(); i++) { int one = r.nextInt(a.size()); from.add(new int[] {one, r.nextInt(a.elementAt(one).length() + 1)}); } from.add(new int[] {a.size(), 0});
    for (int[] f : from) { String x = find(false, a, f[0], f[1]), y = find(true, a, f[0], f[1]); if (x.startsWith("found")) found++; else none++; if (!x.equals(y)) { if (bad++ < 5) System.out.println("FIND " + text + " from " + f[0] + "," + f[1] + ": " + x + " | " + y); }
      // the place where the other methods go on
      int k = 0; int one = f[0], two = f[1]; while (k++ < 5) { String u = find(false, a, one, two), v = find(true, a, one, two); if (!u.equals(v)) { bad++; break; } if (!u.startsWith("found")) break; String[] w = u.split(" "); one = Integer.parseInt(w[1]); two = Integer.parseInt(w[2]); } }
  }
  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); String[] parts = {" ", " ", "  ", "\t", "PlusCal", "PlusCal ", "PlusCal options", "PlusCal_", "PlusCalx", "xPlusCal", "PlusCa", "PlusCal(", "PlusCal:", "PlusCal\t", "(*", "*)", "\\*", "a", "é", "Plus", "Cal", "--algorithm", "\"", "", "\u00a0", "PlusCalé", "PlusCal1", "\r"};
    for (int i = 0; i < Integer.parseInt(a[1]); i++) { List<String> t = new ArrayList<>(); for (int n = r.nextInt(5); n > 0; n--) { StringBuilder b = new StringBuilder(); for (int k = r.nextInt(7); k > 0; k--) b.append(parts[r.nextInt(parts.length)]); t.add(b.toString()); } check(t, r); }
    int files = 0; for (int i = 2; i < a.length; i++) { files++; check(Files.readAllLines(Paths.get(a[i])), r); }
    System.out.println(bad + " different; found " + found + ", not found " + none + ", lines with tabs " + tabs + ", files " + files); System.exit(bad == 0 ? 0 : 1);
  }
}
