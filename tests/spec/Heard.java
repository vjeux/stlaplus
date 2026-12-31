import java.nio.file.*;
import java.util.*;

/**
 * Heard FOLDER: specifications in which only a constant of the configuration leads to something that can be noticed: `CONSTANT C <- Op`, with an `Op` that prints, counts, draws by chance or warns. TLC works the body of Op out each time that somebody asks for C, although Op has a value of its own. So whoever leaves out the body of a definition that has a value misses it.
 * Each way to replace a constant (with an operator, with one that has arguments, only in one module, in an instance, through a second constant or a second definition, a definition in place of a definition) with each thing that can be noticed and each place where somebody could work something out once instead of twice: an argument for the next state, in a property,
 * in ENABLED, a name of a LET, a filter, a function that is asked for twice, a definition that is asked for the same thing again. What is printed shows how often something was worked out. By chance, `Same` finds two different numbers sooner or later if TLC works them out anew: then it's violated, or the action isn't enabled.
 * Nothing else in a model may print, count or draw: that would hide what this is about.
 */
public class Heard {
  static final String[][] HOW = {{"Print", "Print(<<\"asked\", 0>>, 5)"}, {"Chance", "RandomElement(1..1000000)"}, {"Warns", "[a |-> 5, b |-> [[a |-> 1] EXCEPT !.c = 2]].a"}, {"Nested", "LET q == Print(<<\"asked\", 1>>, 5) IN q"}, {"Filter", "CHOOSE q \\in {4, 5} : IF q = 5 THEN PrintT(<<\"asked\", q>>) ELSE FALSE"}};
  static final String[][] WAY = {
    {"Plain", "CONSTANT C", "OpC == @", "", "C", "C <- OpC"}, {"Args", "CONSTANT C(_)", "OpC(z) == IF z > 90 THEN 0 ELSE @", "", "C(1)", "C <- OpC"},
    {"Second", "CONSTANTS C, B", "OpB == @\nOpC == B", "", "C", "C <- OpC\nB <- OpB"}, {"Behind", "CONSTANT C", "Far == @\nOpC == Far", "", "C", "C <- OpC"}, {"BehindArgs", "CONSTANT C", "Far(z) == IF z > 90 THEN 0 ELSE @\nOpC == Far(1)", "", "C", "C <- OpC"},
    {"Inst", "CONSTANT C", "OpC == @\nI == INSTANCE $a WITH D <- C", "---- MODULE $a ----\nEXTENDS Integers\nCONSTANT D\nGet == D\n====\n", "I!Get", "C <- OpC"}, {"InOne", "", "OpC == @\nI == INSTANCE $a WITH E <- 1", "---- MODULE $a ----\nEXTENDS Integers, TLC\nCONSTANT E\nD == 7\nGet == D + E - 1\n====\n", "I!Get", "D <- [$a] OpC"},
    {"Def", "", "OpC == @\nD == 7", "", "D", "D <- OpC"}, {"ForAnOperator", "CONSTANT C", "OpC == @\nTwo(F(_), z) == F(z) + F(z)", "", "Two(LAMBDA y : y + C, 1)", "C <- OpC"}};
  static final String[][] WHERE = {
    {"Next", "", "", "Twice(% + n)' > 0", "", ""}, {"Prop", "", "Asked == [][Twice(% + n)' > 0]_n", "TRUE", "PROPERTY Asked", ""}, {"Enabled", "", "", "ENABLED (n' = Twice(% + n))", "", ""}, {"Let", "", "", "LET l == % + n IN l' + l' > 0", "", ""}, {"Filter", "", "", "\\E i \\in {j \\in 1..3 : j + % > 7} : i > 2", "", ""},
    {"Func", "", "", "LET f == [i \\in 1..2 |-> i + %] IN f[1] + f[1] + f[2] > 0", "", ""}, {"Again", "", "", "Keeps(1) + Keeps(1) + Keeps(1) > 0", "", ""}, {"Inv", "", "Inv == Twice(%) > 0", "TRUE", "INVARIANT Inv", ""}, {"Two", "", "", "Twice(Twice(% + n))' > 0", "", ""}, {"Init", "", "", "TRUE", "", "Twice(%) > 0"}, {"Same", "", "", "Same(%)'", "", ""}, {"SameProp", "", "Asked == [][Same(%)']_n", "TRUE", "PROPERTY Asked", ""}, {"SameOf", "", "Of(p) == Same(p)\nAsked == [][Of(% + 1)']_n", "TRUE", "PROPERTY Asked", ""}};
  public static void main(final String[] a) throws Exception {
    final Path d = Paths.get(a[0]); Files.createDirectories(d); int n = 0;
    for (final String[] h : HOW) for (final String[] w : WAY) for (final String[] p : WHERE) {
      final String m = "Hd" + h[0] + w[0] + p[0], c = w[4]; final StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS Integers, Sequences, TLC\n" + w[1] + "\nVARIABLE n\n" + w[2].replace("@", h[1]).replace("$", m) + "\n");
      b.append("Twice(p) == p + p + n\nSame(p) == p = p + 0 * n\nKeeps(p) == LET k == p IN k + ").append(c).append(" * 2\n").append(p[2].replace("%", c)).append("\nInit == n = 0").append(p[5].isEmpty() ? "" : " /\\ " + p[5].replace("%", c)).append("\nNext == n < 3 /\\ n' = n + 1 /\\ ").append(p[3].replace("%", c)).append("\n====\n");
      Files.writeString(d.resolve(m + ".tla"), b.toString()); if (!w[3].isEmpty()) Files.writeString(d.resolve(m + "a.tla"), w[3].replace("$", m)); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\nCONSTANTS\n" + w[5].replace("$", m) + "\n" + p[4] + "\n"); n++;
    }
    System.out.println(n + " models");
  }
}
