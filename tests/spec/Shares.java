import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Shares CLASSES JAR LIBRARY: with several workers, a specification in which TLC can list a set for all of them stays with TLC, see `Shared`. Each of these models does something with such a set in each step. Whether there is code for it does not depend on the timing, so that is what
 * counts here: none for the first ones, and code for the last ones, in which TLC lists nothing. With one worker there is code for all of them, or TLC does single states.
 */
public class Shares {
  static final String DEFS = "Q == (SUBSET {1, 2}) \\cup (SUBSET {2, 3})\nZ == {x \\in Q : Cardinality(x) > 7}\nId(x) == x\nCnt(x) == Cardinality(x)\nAp(F(_), x) == F(x)\nP == <<Q, 1>>\nPart(z) == Cardinality(z[1])\nRECURSIVE Rc(_, _)\nRc(q, i) == IF i = 0 THEN Cardinality(q) ELSE Rc(q, i - 1)\n"
      + "Fil == {x \\in SUBSET {1} : Cardinality(Q) > 1}\nSum[i \\in Nat] == IF i = 0 THEN 0 ELSE i + Sum[i - 1]\nBad[i \\in 0..70] == IF i = 0 THEN Cardinality(Q) ELSE Bad[i - 1]\nFin[i \\in 0..70] == IF i = 0 THEN 0 ELSE Fin[i - 1] + 1\n"
      + "Nev == [p : Nat, q : {1, 2}]\nTwo == Nev \\cup [p : Nat, r : {1}]\nNon == [p : Nat, q : {}]\nPart2 == [p : Nat, q : Q]\nIs(p, T) == p \\in T\nIt(p, T) == Is(p, T)\nIn(p, T) == p \\in SUBSET T\nSu(p, T) == p \\subseteq T\n";
  /** TLC lists something in each of these, or in what it is made of. */
  static final String[] LISTS = {"Cardinality(Q) > 1", "Cnt(Q) > 1", "Cardinality(Id(Q)) > 1", "Q = Q", "Id(Q) # {n}", "(LET q == Q IN Cardinality(q)) > 1", "(LET q == Q IN LET z == q IN z = z)", "Cardinality(CHOOSE q \\in {Q} : TRUE) > 1", "(\\E q \\in {Q} : Cardinality(q) > 1)", "(\\E x \\in SUBSET Q : x # {n})", "Z = {}",
      "Cardinality({} \\cup Q) > 1", "{Q} # {{n}}", "<<Q>> # <<{n}>>", "(\\A f \\in [Q -> {1}] : f = f)", "(\\A f \\in [{1} -> SUBSET Q] : TRUE)", "ToString(Q) # \"q\"", "Q \\in {Q}", "o \\in {{n}, Q}", "(IF n > 3 THEN Q ELSE {}) # {n}", "Cardinality(SUBSET Q) > 1", "[x \\in {1} |-> Q][1] = Q", "(\\A x \\in {x \\in SUBSET Q : TRUE} : TRUE)",
      "Part(P) > 1", "Rc(Q, 2) > 1", "{1} \\in Fil", "Ap(LAMBDA q : Cardinality(q), Q) > 1", "Ap(Cnt, Q) > 1", "Bad[n] > 1", "Fin = Fin", "Cardinality({Fin}) = 1", "([x \\in Q |-> 1] # <<>>)", "(DOMAIN [x \\in Q |-> n] # {})", "(ENABLED (o' \\in SUBSET Q))",
      "Cardinality(Non) = 0", "Non = {}",
      // x' \\in S goes through S, whatever name stands for x' or for S: see `Shared.goes`.
      "(ENABLED Is(o', SUBSET Q))", "(ENABLED It(o', SUBSET Q))", "(ENABLED In(o', Q))", "(ENABLED Su(o', Q))", "(ENABLED Ap(LAMBDA p : p \\in SUBSET Q, o'))", /* nobody follows what a LAMBDA gets */ "Ap(LAMBDA p : p \\in SUBSET Q, {o})", "(ENABLED (LET z == o' IN z \\in SUBSET Q))"};
  /** Nothing is listed here. */
  static final String[] LOOKS = {"o \\in Q", "o \\subseteq UNION Q", "(\\A x \\in Q : x # {n})", "o \\in SUBSET (1..9)", "{o} \\subseteq Q", "Cardinality({x \\in Q : x # {n}}) > 1", "(CHOOSE x \\in Q : TRUE) # {n}", "Q \\subseteq Q", "o \\notin Z", "{o} \\in SUBSET Q", "<<o, o>> \\in Q \\X Q", "[a |-> o] \\in [a : Q]", "(LET q == Q IN o \\in q)",
      "o \\in Id(Q)", "Cardinality(Q \\ {{n}}) > 1", "Cardinality(Q \\cap Q) > 1", "[x \\in {1} |-> o] \\in [{1} -> Q]", "Sum[n] >= 0", "Fin[n] = n", "(ENABLED (o' \\in Q))", "Is({o}, SUBSET Q)", "In({o}, Q)", "<<>> \\in Seq(Non)", "<<[p |-> n, q |-> {1}]>> \\in Seq(Part2)",
      // TLC never has a list of these sets, whatever somebody does with them: see `Shared.never`.
      "<<[p |-> n, q |-> 1]>> \\in Seq(Nev)", "Nev = Nev", "[p |-> n, r |-> 1] \\in Id(Two)", "<<[p |-> n, r |-> 1]>> \\in Seq(Two)", "{[p |-> n, r |-> 1]} \\in SUBSET Two"};

  static String run(String[] a, Path d, String m, int workers) throws Exception {
    Path t = Files.createTempDirectory("shares"), c = t.resolve("count"); List<String> l = List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx1g", "-Xss16m", "-Dstla.compile=true", "-Dstla.compile.after=5", "-Dstla.compile.count=" + c, "-cp", a[0] + ":" + a[1], "InJava", a[2], "-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-metadir", t + "/m", m);
    Process p = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(t.resolve("out").toFile()).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly(); return "no end"; }
    String s = Files.readString(t.resolve("out")), k = Files.exists(c) ? Files.readString(c) : ""; try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
    if (!s.contains("61 states generated, 61 distinct states found, 0 states left")) return "another end: " + s.lines().filter(x -> x.startsWith("Error") || x.contains("states generated")).findFirst().orElse("exit " + p.exitValue()); return k.contains("no code: a set that one of several workers lists") ? "TLC" : k.contains("\nway") || k.startsWith("way") || k.contains(" by code") ? "code" : "no report";
  }
  public static void main(String[] a) throws Exception {
    Path d = Files.createTempDirectory("shared"); ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<String>> f = new ArrayList<>(); int n = 0;
    for (String[] l : new String[][] {LISTS, LOOKS}) for (String u : l) {
      String m = "Shares" + ++n, want = l == LISTS ? "TLC" : "code"; Files.writeString(d.resolve(m + ".tla"), "---- MODULE " + m + " ----\nEXTENDS Integers, FiniteSets, Sequences, TLC\nVARIABLES n, o\n" + DEFS + "Init == n = 0 /\\ o = {}\nNext == n < 60 /\\ n' = n + 1 /\\ o' = (IF " + u + " THEN {n % 3} ELSE {3 + (n % 3)})\n====\n"); Files.writeString(d.resolve(m + ".cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
      f.add(x.submit(() -> { String four = run(a, d, m, 4), one = run(a, d, m, 1); return four.equals(want) && one.equals("code") ? "" : u + ": " + four + " with four workers, " + one + " with one"; }));
    }
    int bad = 0; for (Future<String> q : f) { String s = q.get(); if (!s.isEmpty()) { bad++; System.out.println(s); } } x.shutdown(); try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); } System.out.println(n + " models, " + bad + " different"); System.exit(bad == 0 ? 0 : 1);
  }
}
