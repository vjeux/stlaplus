import java.util.*; import java.util.logging.*;
/**
 * RandomLevels SEED COUNT: loggers with names below each other are made in any order, levels are set and taken away, and in between each logger says what it shows and who its parent is. A logger that comes later can be the parent of one that's there already, and its level then counts for that one, too.
 * Loggers without a name have the root as their parent. Prints one line for each hundred steps with a number made from all answers, and at the end how many answers of each kind there were.
 */
public class RandomLevels {
  static final Level[] ALL = {Level.ALL, Level.FINEST, Level.FINER, Level.FINE, Level.CONFIG, Level.INFO, Level.WARNING, Level.SEVERE, Level.OFF, null, null, null, new Level("OWN", 850) {}, new Level("LOW", Integer.MIN_VALUE + 1) {}, new Level("HIGH", Integer.MAX_VALUE - 1) {}};
  static String name(Random r) { StringBuilder b = new StringBuilder("n" + r.nextInt(3)); int d = r.nextInt(4); for (int i = 0; i < d; i++) b.append('.').append((char) ('a' + r.nextInt(3))); return b.toString(); }
  public static void main(String[] a) {
    Random r = new Random(Long.parseLong(a[0])); int c = Integer.parseInt(a[1]); List<Logger> keep = new ArrayList<>(); Logger root = Logger.getLogger(""); long h = 7, yes = 0, no = 0, parents = 0;
    for (int i = 1; i <= c; i++) {
      int w = r.nextInt(12);
      if (w < 3) keep.add(Logger.getLogger(name(r)));
      else if (w == 3) { if (r.nextInt(4) == 0) keep.add(Logger.getAnonymousLogger()); }
      else if (w == 4) { if (r.nextInt(5) == 0) root.setLevel(ALL[r.nextInt(ALL.length)] == null ? Level.INFO : Level.CONFIG); }
      else if (w < 8 && !keep.isEmpty()) keep.get(r.nextInt(keep.size())).setLevel(ALL[r.nextInt(ALL.length)]);
      for (int k = 0; k < 4 && !keep.isEmpty(); k++) { Logger l = keep.get(r.nextInt(keep.size())); Level q = ALL[r.nextInt(ALL.length)]; if (q == null) q = Level.FINER; boolean b = l.isLoggable(q); if (b) yes++; else no++; Logger p = l.getParent(); if (p != root) parents++; h = h * 31 + (b ? 1 : 2); h = h * 31 + (l.getLevel() == null ? 0 : l.getLevel().intValue()); h = h * 31 + (p.getName() == null ? 5 : p.getName().hashCode()); }
      if (i % 100 == 0) System.out.println(i + " " + h);
    }
    System.out.println("shown " + yes + ", not shown " + no + ", with a parent that isn't the root " + parents);
  }
}
