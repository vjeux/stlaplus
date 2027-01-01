import java.nio.file.*; import java.util.*;

/**
 * Printing DIR [PART]: writes specifications in which exactly one place prints, with each kind of POSTCONDITION and each way in which a run can end: all of these together, and not some by chance. Who leaves out something that nobody seems to need changes how often such a place prints.
 *
 * After an error TLC makes the whole trace a second time, for a POSTCONDITION that may ask for it, and then everything on the way prints once more. It also does that for one that it refuses afterwards, because it is a constant. 1.54.0 asked for the POSTCONDITION first, and then left the trace out: an ALIAS and the next-state relation printed too little. No list
 * had a POSTCONDITION that is a constant together with something that prints, so nobody saw it.
 *
 * Run them with `Found.java DIR`, once as they are and once with `-Dusual=true`, for the start without `-noTE`. What is printed has to be the same as in TLC, line by line. PART: only the models whose first line has this text.
 */
public class Printing {
  /** A name, what stands in the module for it, and the line in the configuration. `next`: what the next-state relation has besides, `C`: whether a constant takes part. */
  record Place(String name, String module, String cfg, String next, String init) { }
  static final Place[] PLACES = {
    new Place("nothing", "", "", "", ""), new Place("the initial predicate", "", "", "", " /\\ PrintT(<<\"init\", 1>>)"), new Place("the next-state relation", "", "", " /\\ PrintT(<<\"next\", n>>)", ""),
    new Place("an invariant", "Loud == PrintT(<<\"invariant\", n>>)\n", "INVARIANT Loud\n", "", ""), new Place("the ALIAS", "Al == [n |-> n, twice |-> Print(<<\"alias\", n>>, 2 * n)]\n", "ALIAS Al\n", "", ""),
    new Place("a constraint", "Con == PrintT(<<\"constraint\", n>>)\n", "CONSTRAINT Con\n", "", ""), new Place("an action constraint", "Act == PrintT(<<\"action constraint\", n, n'>>)\n", "ACTION_CONSTRAINT Act\n", "", ""), new Place("the VIEW", "View == Print(<<\"view\", n>>, <<n, m>>)\n", "VIEW View\n", "", ""),
    new Place("a constant", "OpC == Print(\"constant\", 50)\n", "CONSTANT C <- OpC\n", " /\\ n < C", ""), new Place("a step that is always allowed", "Always == [][PrintT(<<\"step\", n, n'>>)]_<<n, m>>\n", "PROPERTY Always\n", "", ""), new Place("a promise", "Soon == <>(PrintT(<<\"promise\", n>>) /\\ n > 1)\n", "PROPERTY Soon\n", "", "")};
  static final String[][] POSTS = {
    {"none", ""}, {"a constant", "Post == TRUE\n"}, {"a constant that is false", "Post == FALSE\n"}, {"a constant that prints", "Post == PrintT(\"post\")\n"}, {"one that holds", "Post == TLCGet(\"level\") >= 0\n"}, {"one that prints", "Post == PrintT(<<\"post\", TLCGet(\"distinct\")>>)\n"},
    {"one that asks for the trace", "Post == PrintT(<<\"trace\", Cardinality(CounterExample.state)>>)\n"}, {"one that doesn't hold", "Post == TLCGet(\"level\") < 0\n"}, {"one that fails", "Post == Head(<<>>) = TLCGet(\"level\")\n"}};
  /** A name, what stands in the module, the line in the configuration, how far `n` goes, and what the next-state relation has besides. */
  record End(String name, String module, String cfg, int top, String next) { }
  static final End[] ENDS = {
    new End("without an error", "", "CHECK_DEADLOCK FALSE\n", 4, ""), new End("with a deadlock", "", "", 4, ""), new End("with a violated invariant", "Inv == n < 4\n", "INVARIANT Inv\n", 9, ""), new End("with a violated first state", "Inv == n # 0\n", "INVARIANT Inv\n", 9, ""), new End("with a violated step", "Slow == [][n' # 4]_<<n, m>>\n", "PROPERTY Slow\n", 9, ""),
    new End("with an Assert", "", "", 9, " /\\ Assert(n < 4, \"too far\")"), new End("with a value that doesn't exist", "", "", 9, " /\\ (n < 4 \\/ Head(<<>>) = n)"), new End("with a violated promise", "Late == <>(n > 99)\n", "PROPERTY Late\nCHECK_DEADLOCK FALSE\n", 4, "")};
  /** In turns. Not `-tool`: then TLC puts two lines around each message, and `Found.java` only takes the message about Java's collector and the one with the speed away, and not these lines. With temporal properties TLC looks at them in between, by the clock: not with the last one of them. */
  static final String[] OPTIONS = {"", "", "-difftrace", "-continue", "", "-coverage 1"};
  public static void main(final String[] a) throws Exception {
    final Path d = Files.createDirectories(Path.of(a[0])); int all = 0, k = 0;
    for (final Place p : PLACES) for (final String[] q : POSTS) for (final End e : ENDS) {
      final String said = "what prints: " + p.name() + "; POSTCONDITION: " + q[0] + "; it ends " + e.name(), o = (OPTIONS[k++ % OPTIONS.length] + " -lncheck final").trim(); if (a.length > 1 && !said.contains(a[1])) continue; final String n = "Printing" + all++;
      Files.writeString(d.resolve(n + ".tla"), "---- MODULE " + n + " ----\n\\* " + said + "\n\\* options: " + o + "\nEXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt\n" + (p.name().equals("a constant") ? "CONSTANT C\n" : "") + "VARIABLES n, m\nInit == n = 0 /\\ m = 0" + p.init() + "\nNext == n < " + e.top() + " /\\ n' = n + 1 /\\ m' \\in {0, n % 2}" + p.next() + e.next() + "\nSpec == Init /\\ [][Next]_<<n, m>> /\\ WF_<<n, m>>(Next)\n"
        + p.module() + q[1] + e.module() + "====\n");
      Files.writeString(d.resolve(n + ".cfg"), "SPECIFICATION Spec\n" + p.cfg() + (q[1].isEmpty() ? "" : "POSTCONDITION Post\n") + e.cfg());
    }
    System.out.println(all + " models");
  }
}
