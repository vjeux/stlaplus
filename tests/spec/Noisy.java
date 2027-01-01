import java.nio.file.*; import java.util.*; import java.util.regex.*;
/**
 * Noisy FROM TO SEED: copies each specification of the folder FROM, and puts something into one to three of its definitions that can be noticed: PrintT, a draw by chance, a counter, or the level. It stands there itself, in a definition of its own, behind an operator or a LAMBDA that is handed on, in an operator of a LET, or in the body of a loop.
 * So some definitions come to it, and others don't. Whoever keeps an answer where there should be none prints less, or gives another number: `java tests/spec/Partly.java /tmp/partly 1 600`, `java tests/spec/Noisy.java /tmp/partly /tmp/noisy 1`, and then the output has to be TLC's. Also for what `Recalled.java` and `Repeats.java` write.
 */
public class Noisy {
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]), o = Path.of(a[1]); Files.createDirectories(o); int n = 0, k = 0; List<Path> l; try (var f = Files.list(d)) { l = f.filter(p -> p.toString().endsWith(".cfg")).sorted().toList(); }
    for (Path c : l) {
      String m = c.getFileName().toString().replace(".cfg", ""), t = Files.readString(d.resolve(m + ".tla")); Random r = new Random(Long.parseLong(a[2]) * 7919 + m.hashCode()); String[] s = t.split("\n", -1); List<Integer> at = new ArrayList<>(); int first = -1, ext = -1;
      for (int i = 0; i < s.length; i++) { if (ext < 0 && s[i].startsWith("EXTENDS")) ext = i; if (s[i].matches("[A-Z]\\w*\\([a-z]\\w*(, [a-z]\\w*){0,2}\\) == .*") && !s[i].contains("RECURSIVE") && !s[i].contains("INSTANCE")) { at.add(i); if (first < 0) first = i; } }
      if (ext < 0 || at.isEmpty()) continue; if (!s[ext].matches(".*\\bTLC\\b.*")) s[ext] += ", TLC"; Collections.shuffle(at, r); int kind = r.nextInt(4);
      String act = new String[] {"PrintT(<<\"noise\", 1>>)", "RandomElement(1..1000000) > 0 /\\ PrintT(\"drawn\")", "TLCSet(41, TLCGet(41) + 1) /\\ PrintT(TLCGet(41))", "TLCGet(\"level\") >= 0 /\\ PrintT(TLCGet(\"level\"))"}[kind], own = "NoiseHere(nz) == " + act + "\nNoiseAsk(NF(_), nz) == NF(nz)\n";
      for (int j = 0; j < Math.min(1 + r.nextInt(3), at.size()); j++) {
        int i = at.get(j), q = s[i].indexOf(" == ") + 4; String head = s[i].substring(0, q), body = s[i].substring(q); int e = i; while (e + 1 < s.length && s[e + 1].startsWith(" ")) { e++; } if (e > i) continue; // only those on one line
        String is = switch (r.nextInt(6)) { case 0 -> act; case 1 -> "NoiseHere(1)"; case 2 -> "NoiseAsk(NoiseHere, 1)"; case 3 -> "NoiseAsk(LAMBDA nx : " + act + ", 1)"; case 4 -> "(LET NoiseIn(ny) == " + act + " IN NoiseIn(1))"; default -> "(\\A nw \\in {1} : NoiseHere(nw))"; };
        s[i] = head + "IF " + is + " THEN (" + body + ") ELSE (" + body + ")"; k++;
      }
      s[first] = own + s[first]; String u = String.join("\n", s).replace("MODULE " + m + " ", "MODULE N" + m + " "), g = Files.readString(c); if (kind == 2) { if (!u.contains("\nInit == ")) continue; u = u.replaceFirst("\nInit == ", "\nInit == TLCSet(41, 0) /\\\\ "); }
      Files.writeString(o.resolve("N" + m + ".tla"), u); Files.writeString(o.resolve("N" + m + ".cfg"), g); try (var f = Files.list(d)) { for (Path p : f.filter(p -> p.getFileName().toString().startsWith(m) && p.toString().endsWith(".tla") && !p.getFileName().toString().equals(m + ".tla")).toList()) Files.copy(p, o.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING); } n++;
    }
    System.out.println(n + " models, something in " + k + " definitions");
  }
}
