import java.util.*;
import tla2sany.parser.Plain;
import util.UniqueString;

/**
 * Words SEED COUNT: whether the table of strings for plain data (`tla2sany.parser.Plain.Names`) gives for each text the very string that SANY's own table has, however often it has become larger, and whether it keeps what somebody has put there until it does. When it gave none, the parser read the file once more without plain data: everything was right, and only took twice as long.
 */
public class Words {
  public static void main(String[] a) {
    Random r = new Random(Long.parseLong(a[0])); int count = Integer.parseInt(a[1]), bad = 0, kept = 0, forgot = 0; Plain.Names names = new Plain.Names(); List<String> all = new ArrayList<>(); Map<String, Object> mine = new HashMap<>(); StringBuilder b = new StringBuilder();
    for (int i = 0; i < count; i++) {
      // Some are new, some were there before, some have the same letters in another order: a sum of letters would be the same for these.
      String s = !all.isEmpty() && r.nextInt(3) == 0 ? all.get(r.nextInt(all.size())) : r.nextInt(4) == 0 ? "" + r.nextInt(1000) : new StringBuilder().append((char) ('a' + r.nextInt(26))).append(r.nextInt(1 << 1 + r.nextInt(28))).append(r.nextInt(9) == 0 ? "é" : "").toString();
      b.setLength(0); int at = r.nextInt(5); b.append("     ", 0, at).append(s).append("   "); char[] t = b.toString().toCharArray(); all.add(s); UniqueString want = UniqueString.uniqueStringOf(s), is;
      try { is = names.of(t, at, at + s.length()); } catch (RuntimeException e) { is = null; } if (is != want) { if (bad++ < 5) System.out.println("text " + i + ", \"" + s + "\": " + is); continue; }
      if (r.nextInt(3) > 0) continue; // the table becomes larger at the next question, and that has to be one of the first kind mostly
      int k = names.find(t, at, at + s.length()); if (names.at(k) != want) { bad++; continue; } Object had = names.kept(k); if (had == null) { if (mine.containsKey(s)) forgot++; Object o = new Object(); names.keep(k, o); mine.put(s, o); } else { kept++; if (had != mine.get(s)) bad++; }
    }
    System.out.println(count + " texts, " + bad + " wrong; " + kept + " times something was kept, and " + forgot + " times the table had forgotten it because it had become larger"); if (bad > 0 || forgot == 0 || kept == 0) System.exit(1);
  }
}
