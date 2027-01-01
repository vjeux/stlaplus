import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Writes modules with the words that SANY looks for to find out whether an algorithm in PlusCal and its translation still belong together: at each place of a line, cut off, twice, after tabs and after letters
 * that need several bytes, before and behind the module, with options, with other checksums. Then run `Trees.java` with `-Dpcal=true` over them.
 *
 *   java PlusCalModules.java DIR SEED COUNT [MODULE...]
 *
 * MODULE: modules with an algorithm and its translation. Half of the new ones are made from these, by changing some lines.
 */
public class PlusCalModules {
  static final String[] WORDS = {"algorithm", "--algorithm", "--fair algorithm", "--algorithm A", "PlusCal", "PlusCal options (-termination)", "PlusCal options (-wf)", "PlusCal options (-label)", "options",
    "PlusCal options", "PlusCal options (", "PlusCal options -wf", "PlusCal options (-wf", "PlusCal options (-none)", "PlusCal options (wf, label)", "PlusCal options (-lineWidth 3)", "PlusCal options (-lineWidth x)", "PlusCal  options()",
    "BEGIN TRANSLATION", "END TRANSLATION", "BEGIN  TRANSLATION", "TRANSLATION", "BEGIN", "END", "algorith", "lgorithm", "aalgorithm", "algoralgorithm", "algorithalgorithm", "PlusCa", "lusCal", "PlusPlusCal", "PlusCalPlusCal",
    "RANSLATION", "TRANSLATIO", "TRANSTRANSLATION", "TRANSLATIONTRANSLATION", "BEGIN TRANSLATION (chksum(pcal) = \"12ab\" /\\ chksum(tla) = \"34cd\")", "Algorithm", "ALGORITHM", "pluscal", "====", "----"};
  static final String[] BEFORE = {"", " ", "  ", "\t", "\t ", "x", "\u00e9", "\u7b97\u6cd5", "\ud835\udc00", "-", "--", "(", "a", "al", "P", "T", "\"", "0123456789 "};

  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[0]);
    Random r = new Random(Long.parseLong(a[1]));
    int count = Integer.parseInt(a[2]);
    for (int i = 0; i < count; i++) {
      String name = "P" + i, text;
      if (a.length > 3 && i % 2 == 0) {
        Path from = Path.of(a[3 + r.nextInt(a.length - 3)]);
        name = from.getFileName().toString().replace(".tla", "");
        text = change(new String(Files.readAllBytes(from), StandardCharsets.UTF_8), r);
      } else text = fresh(name, r);
      Path to = Files.createDirectories(dir.resolve("p" + i)).resolve(name + ".tla");
      Files.write(to, text.getBytes(StandardCharsets.UTF_8));
    }
  }

  static String piece(Random r) { return BEFORE[r.nextInt(BEFORE.length)] + WORDS[r.nextInt(WORDS.length)] + (r.nextInt(3) == 0 ? BEFORE[r.nextInt(BEFORE.length)] : ""); }
  static String comment(Random r) {
    StringBuilder b = new StringBuilder();
    for (int n = r.nextInt(4); n >= 0; n--) b.append(r.nextInt(3) == 0 ? " " : "").append(piece(r));
    String s = b.toString().replace("(*", "(").replace("*)", ")");
    return switch (r.nextInt(3)) { case 0 -> "\\*" + s; case 1 -> "(*" + s + "*)"; default -> "(*\n" + s + "\n*)"; };
  }

  static String fresh(String name, Random r) {
    String end = r.nextInt(4) == 0 ? "\r\n" : "\n";
    StringBuilder b = new StringBuilder();
    if (r.nextInt(3) == 0) b.append(piece(r)).append('\n');
    b.append("---- MODULE ").append(name).append(" ----\n");
    for (int n = r.nextInt(6); n >= 0; n--) b.append(r.nextInt(3) == 0 ? "D" + n + " == " + n + " " : "").append(comment(r)).append('\n');
    b.append("====\n");
    if (r.nextInt(3) == 0) b.append(piece(r)).append('\n');
    return b.toString().replace("\n", end);
  }

  static String change(String text, Random r) {
    List<String> l = new ArrayList<>(List.of(text.split("\n", -1)));
    for (int n = r.nextInt(4); n > 0; n--) {
      List<Integer> with = new ArrayList<>();
      for (int i = 0; i < l.size(); i++) if (l.get(i).contains("algorithm") || l.get(i).contains("PlusCal") || l.get(i).contains("TRANSLATION")) with.add(i);
      int at = with.isEmpty() || r.nextInt(3) == 0 ? r.nextInt(l.size()) : with.get(r.nextInt(with.size()));
      String s = l.get(at);
      switch (r.nextInt(7)) {
        case 0 -> l.add(at, comment(r));
        case 1 -> l.remove(at);
        case 2 -> l.add(at, s);
        case 3 -> l.set(at, s.replace("PlusCal", "").replace("algorithm", r.nextBoolean() ? "algorith" : "algorithm"));
        case 4 -> l.set(at, s.replaceFirst("^ +", "\t"));
        case 5 -> { if (!s.isEmpty()) { int k = r.nextInt(s.length()); l.set(at, s.substring(0, k) + (char) ('a' + r.nextInt(26)) + s.substring(k + 1)); } }
        default -> { for (int i = 0; i < l.size(); i++) if (r.nextInt(2) == 0) l.set(i, l.get(i).replace("PlusCal", "Pluscal")); }
      }
    }
    return String.join("\n", l);
  }
}
