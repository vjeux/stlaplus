import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Writes copies of modules and configurations with small mistakes in them. What the tools say about these is where a port can be
 * wrong without anybody noticing, since the modules that people publish are valid.
 *
 * <pre>
 * java Mutants.java OUT COUNT SEED LINES DIR...
 * java Compare.java ... --only 'm\d+-(\w+)_\1\.' SUITE OUT
 * </pre>
 *
 * Takes modules of at most LINES lines below the directories. Each copy is in a directory of its own, OUT/m17-Name/Name.tla, with the
 * modules beside the original that it uses. The mistakes are in Name.tla or Name.cfg, and nowhere else.
 */
public final class Mutants {
  static Random r;
  static boolean p(int percent) { return r.nextInt(100) < percent; }
  static <T> T pick(List<T> l) { return l.get(r.nextInt(l.size())); }
  static String pick(String... a) { return a[r.nextInt(a.length)]; }

  static final Pattern TOKEN = Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"|\\\\\\*.*|\\\\[A-Za-z]+|[A-Za-z_][A-Za-z0-9_]*|\\d+(?:\\.\\d+)?|-{4,}|={4,}|<=>|\\|->|\\]_|>>_|==|=>|<<|>>|->|/\\\\|\\\\/|\\[\\]|<>|~>|\\.\\.\\.?|:=|\\|\\||::|##|>=|<=|=<|/=|!!|@@|:>|<:|\\(\\*|\\*\\)|[ \\t]+|\\n|.", Pattern.DOTALL);
  static final String[] VALUES = {"\"a\"", "\"\"", "1", "0", "(-1)", "TRUE", "FALSE", "{}", "<<>>", "[a |-> 1]", "{1}", "{1, \"a\"}", "<<1, 2>>", "(CHOOSE x \\in {} : TRUE)", "Nat", "Int", "Real", "STRING", "BOOLEAN", "(1 \\div 0)", "(1 % 0)", "Head(<<>>)", "Tail(<<>>)", "99999999999", "2147483647",
    "<<1>>[2]", "[x \\in {1} |-> x][2]", "[a |-> 1].b", "Cardinality(Nat)", "1.5", "(2 ^ 31)", "(0 ^ 0)", "SUBSET {1, 2}", "UNION {1}", "[{1} -> {2}]", "[a : {1}]", "({1} \\X {2})", "(1..3)", "Len(1)", "(1 + \"a\")", "(\"a\" < \"b\")", "(1 = \"a\")", "({1} = 1)", "(<<1>> \\o 1)", "DOMAIN 1", "[1 EXCEPT ![1] = 2]", "[<<1>> EXCEPT ![2] = @]",
    "Seq({1})", "{x \\in Nat : TRUE}", "(\\E x \\in Nat : FALSE)", "(IF 1 THEN 2 ELSE 3)", "(CASE FALSE -> 1)", "(1 /\\ TRUE)", "(~1)", "({1} \\cup 1)", "(1 \\in 1)", "Append(1, 2)", "SubSeq(<<1>>, 0, 1)", "Assert(FALSE, \"m\")", "@", "(LET x == 1 IN x)", "x'", "(ENABLED TRUE)", "[]TRUE", "<>TRUE", "(TRUE ~> FALSE)", "[TRUE]_x", "WF_x(TRUE)", "(LAMBDA x : x)", "0x1F", "\\b101", "\\o17", "\\hFF"};
  static final String[] ODD = {"(", ")", "[", "]", "{", "}", "<<", ">>", "==", "=", ":", ",", ";", ".", "!", "@", "'", "/\\", "\\/", "~", "=>", "\\in", "\\notin", "\\A", "\\E", "\\EE", "\\AA", "\\X", "\\o", "\\cup", "\\foo", "->", "|->", "..", "...", "-", "+", "*", "^", "#", "::", ":=", "||", "$", "$$", "?", "??", "%%", "&", "&&", "|", "\\", "\"", "`",
    "THEN", "ELSE", "IF", "CASE", "OTHER", "LET", "IN", "EXCEPT", "DOMAIN", "SUBSET", "UNION", "UNCHANGED", "ENABLED", "CHOOSE", "VARIABLE", "VARIABLES", "CONSTANT", "CONSTANTS", "ASSUME", "THEOREM", "LEMMA", "EXTENDS", "INSTANCE", "WITH", "LOCAL", "MODULE", "RECURSIVE", "LAMBDA", "PROOF", "BY", "QED", "OBVIOUS", "NEW", "TEMPORAL", "WF_", "SF_", "_", "----", "====", "\t", "\u00e9", "\u2264", "\u0001"};
  static final String[] ALGO = {"begin", "end", "variables", "variable", "process", "procedure", "macro", "define", "if", "then", "else", "elsif", "while", "do", "either", "or", "with", "await", "when", "print", "assert", "skip", "goto", "call", "return", "algorithm", "fair", "end if", "end while", "end process", "end procedure", "end algorithm", "self", "pc", "stack", "Done", "L:", "L:+", "L:-", ":=", "||", ";", "{", "}", "(", ")", "=", "\\in"};
  static final String[] KEYS = {"INIT", "NEXT", "SPECIFICATION", "INVARIANT", "INVARIANTS", "PROPERTY", "PROPERTIES", "CONSTANT", "CONSTANTS", "CONSTRAINT", "ACTION_CONSTRAINT", "SYMMETRY", "VIEW", "ALIAS", "POSTCONDITION", "CHECK_DEADLOCK", "_PERIODIC"};

  static final class Token { String s; final int part; Token(String s, int part) { this.s = s; this.part = part; } }
  static final int PLAIN = 0, SPACE = 1, COMMENT = 2, ALGORITHM = 3;

  static List<Token> tokens(String text) {
    List<Token> l = new ArrayList<>();
    Matcher m = TOKEN.matcher(text);
    int depth = 0, algo = -1;
    while (m.find()) {
      String s = m.group();
      if (s.equals("(*")) { if (depth++ == 0) algo = -1; }
      if (depth > 0 && (s.equals("algorithm") || s.equals("fair")) && l.size() > 1 && l.get(l.size() - 1).s.equals("-")) algo = depth;
      boolean space = s.isBlank(), line = s.startsWith("\\*") && s.length() > 1;
      l.add(new Token(s, space ? SPACE : line ? COMMENT : depth == 0 ? PLAIN : algo == depth && !s.equals("(*") && !s.equals("*)") ? ALGORITHM : COMMENT));
      if (s.equals("*)") && depth > 0) { if (depth == algo) algo = -1; depth--; }
    }
    return l;
  }
  static int kind(String s) { char c = s.charAt(0); return Character.isLetter(c) || c == '_' ? 0 : Character.isDigit(c) ? 1 : c == '"' ? 2 : 3; }

  static String text(List<Token> l) { StringBuilder b = new StringBuilder(); for (Token t : l) b.append(t.s); return b.toString(); }

  /** One mistake in the tokens of a kind. */
  static void change(List<Token> l, int part, List<String> words) {
    List<Integer> at = new ArrayList<>();
    for (int i = 0; i < l.size(); i++) if (l.get(i).part == part) at.add(i);
    if (at.isEmpty()) return;
    int i = pick(at);
    Token t = l.get(i);
    int k = kind(t.s);
    String[] odd = part == ALGORITHM && p(60) ? ALGO : ODD;
    switch (r.nextInt(16)) {
      case 0: l.remove(i); break;
      case 1: l.add(i, new Token(t.s + (k == 0 ? " " : ""), part)); break;
      case 2: { Token o = l.get(pick(at)); String s = o.s; o.s = t.s; t.s = s; break; }
      case 3: case 4: { List<String> same = new ArrayList<>(); for (int j : at) if (kind(l.get(j).s) == k) same.add(l.get(j).s); t.s = pick(same); break; }
      case 5: t.s = " " + pick(odd) + " "; break;
      case 6: l.add(i, new Token(" " + pick(odd) + " ", part)); break;
      case 7: case 8: case 9: case 10: { // a value of another type
        List<Integer> atoms = new ArrayList<>();
        for (int j : at) if (kind(l.get(j).s) < 3 && !l.get(j).s.matches("[A-Z_]{3,}|begin|end|if|then|else|while|do|with|process|variables?")) atoms.add(j);
        if (!atoms.isEmpty()) l.get(pick(atoms)).s = pick(VALUES);
        break;
      }
      case 11: { // prime or not
        List<Integer> primes = new ArrayList<>(), names = new ArrayList<>();
        for (int j : at) if (l.get(j).s.equals("'")) primes.add(j); else if (kind(l.get(j).s) == 0) names.add(j);
        if (!primes.isEmpty() && p(50)) l.remove((int) pick(primes)); else if (!names.isEmpty()) l.get(pick(names)).s += "'";
        break;
      }
      case 12: if (!words.isEmpty() && k == 0) t.s = pick(words); else l.remove(i); break;
      case 13: { // a line further left or right
        List<Integer> starts = new ArrayList<>();
        for (int j : at) if (j > 1 && l.get(j - 1).part == SPACE && l.get(j - 2).s.equals("\n")) starts.add(j - 1);
        if (!starts.isEmpty()) { Token s = l.get(pick(starts)); int n = 1 + r.nextInt(3); s.s = p(50) ? s.s + " ".repeat(n) : s.s.substring(Math.min(n, s.s.length())); }
        break;
      }
      case 14: { // a line gone, twice, or somewhere else
        int a = i, z = i;
        while (a > 0 && !l.get(a - 1).s.equals("\n")) a--;
        while (z < l.size() - 1 && !l.get(z).s.equals("\n")) z++;
        List<Token> line = new ArrayList<>();
        for (Token x : l.subList(a, z + 1)) line.add(new Token(x.s, x.part));
        int what = r.nextInt(3);
        if (what != 1) l.subList(a, z + 1).clear();
        if (what > 0) { int j = what == 1 ? a : r.nextInt(l.size() + 1); while (j > 0 && !l.get(j - 1).s.equals("\n")) j--; l.addAll(j, line); }
        break;
      }
      default: if (p(10)) l.subList(i, l.size()).clear(); else l.remove(i); break;
    }
  }

  static String config(String s, List<String> words) {
    List<String> l = new ArrayList<>(Arrays.asList(s.split("\n", -1)));
    int i = r.nextInt(l.size());
    switch (r.nextInt(9)) {
      case 0: l.remove(i); break;
      case 1: l.add(i, l.get(i)); break;
      case 2: { List<Token> t = tokens(s); List<Token> w = t.stream().filter(x -> x.part != SPACE && x.part != COMMENT).collect(Collectors.toList()); if (w.isEmpty()) break; pick(w).s = p(50) ? pick(words) : pick(KEYS); return text(t); }
      case 3: { List<Token> t = tokens(s); List<Token> w = t.stream().filter(x -> x.part != SPACE && x.part != COMMENT).collect(Collectors.toList()); if (w.isEmpty()) break; pick(w).s = pick("", "1", "\"a\"", "{}", "{a, b}", "{1, \"a\"}", "TRUE", "<-", "=", "a", "-1", "{", "}", "[", "[Foo]", "@", "\\", "<<1>>", "(*", "Nat"); return text(t); }
      case 4: l.add(i, pick(KEYS) + " " + pick(words)); break;
      case 5: l.add(i, "CONSTANT " + pick(words) + pick(" = ", " <- ", " <- [Naturals] ", " ") + pick(pick(words), "1", "{a1, a2}", "\"s\"", "TRUE", "")); break;
      case 6: l.add(i, "CHECK_DEADLOCK " + pick("TRUE", "FALSE", "1", "")); break;
      case 7: l.add(pick(KEYS)); break;
      default: { List<Token> t = tokens(s); change(t, PLAIN, words); return text(t); }
    }
    return String.join("\n", l);
  }

  static String read(Path f) throws IOException { return Files.readString(f, StandardCharsets.UTF_8); }

  public static void main(String[] a) throws Exception {
    Path out = Paths.get(a[0]);
    int count = Integer.parseInt(a[1]), most = Integer.parseInt(a[3]);
    long seed = Long.parseLong(a[2]);
    List<Path> modules = new ArrayList<>();
    for (int i = 4; i < a.length; i++) try (Stream<Path> s = Files.walk(Paths.get(a[i]))) { s.filter(f -> f.toString().endsWith(".tla") && !f.toString().contains("_TTrace_")).sorted().forEach(modules::add); }
    modules.removeIf(f -> { try { String t = read(f); return t.chars().filter(c -> c == '\n').count() > most || t.length() > 200 * most; } catch (IOException e) { return true; } });
    // Those with a configuration are twice as likely, since the model checker can say something about them.
    for (Path f : new ArrayList<>(modules)) if (Files.exists(f.resolveSibling(f.getFileName().toString().replace(".tla", ".cfg")))) modules.add(f);
    for (int n = 0; n < count; n++) {
      r = new Random((seed * 1000003L + n) * 0x9E3779B97F4A7C15L);
      Path f = pick(modules);
      String name = f.getFileName().toString().replace(".tla", ""), text = read(f);
      if (!name.matches("\\w+")) { continue; }
      Path dir = out.resolve("m" + n + "-" + name), cfg = f.resolveSibling(name + ".cfg");
      Files.createDirectories(dir);
      // The modules that it uses, and those that they use.
      Set<String> seen = new HashSet<>(List.of(name));
      Deque<String> todo = new ArrayDeque<>(List.of(text));
      while (!todo.isEmpty()) { Matcher m = Pattern.compile("\\w+").matcher(todo.pop()); while (m.find()) { Path d = f.resolveSibling(m.group() + ".tla"); if (seen.add(m.group()) && Files.exists(d)) { String t = read(d); Files.writeString(dir.resolve(d.getFileName()), t); todo.push(t); } } }
      List<Token> l = tokens(text);
      List<String> words = l.stream().filter(t -> t.part == PLAIN && kind(t.s) == 0).map(t -> t.s).distinct().collect(Collectors.toList());
      if (words.isEmpty()) words.add("Foo");
      boolean algorithm = l.stream().anyMatch(t -> t.part == ALGORITHM), inConfig = Files.exists(cfg) && p(25);
      int times = p(70) ? 1 : p(70) ? 2 : 3;
      String c = Files.exists(cfg) ? read(cfg) : null;
      for (int i = 0; i < times; i++) if (inConfig) c = config(c, words); else change(l, algorithm && p(60) ? ALGORITHM : PLAIN, words);
      Files.writeString(dir.resolve(name + ".tla"), text(l));
      if (c != null) Files.writeString(dir.resolve(name + ".cfg"), c);
    }
  }
}
