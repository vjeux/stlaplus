import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import tla2sany.parser.TLAplusParser;
import tla2sany.st.TreeNode;
import util.InternTable;
import util.UniqueString;

/**
 * Random short expressions, each in a small module: a number made from the whole tree that the parser makes, or that there is none. Nobody has given the tree a level here, so its nodes have neither a level nor a parent. One line for each 1000 texts. The numbers of the names are in it, too, because TLC orders strings by them.
 *
 * The parser in `overlay/` takes a shorter way for an expression of one token, and in front of nearly everything in a specification there is such a shortcut. So about half of these texts stand in a list of conjunctions, each token may begin a new line, to the left of the list, below its sign or
 * behind it, and a third of them has a token too many or too few. One in ten is right, and most mistakes show in whether one is. The parser is made as SANY makes it: only then its first reading is the one with the shortcuts.
 *
 *   javac -cp CLASSES:tla2tools.jar -d OUT tests/compare/Shorts.java
 *   java -Xss64m -Dstla.plain.check=true -cp OUT:CLASSES:tla2tools.jar Shorts SEED COUNT
 *
 * once with TLC's classes alone and once with those of `overlay/` in front, and compare the two outputs. With a third argument there is a line for each text, with the text in it.
 */
public class Shorts {
  static final String[] P = {"x", "y", "@", "1", "42", "\"s\"", "TRUE", "{1, 2}", "<<1, \"a\", 2>>", "[a |-> 1]", "(", ")", "(", ")", "[", "]", "{", "}", "<<", ">>", ",", ",", ".", ".", "!", "'", "+", "-", "*", "=", "/\\", "\\/", "\\in", "::", ":>", "@@", "IF", "THEN", "ELSE", "LET", "IN", "LAMBDA", ":", "|->", "->", "EXCEPT", "\\E", "CHOOSE", "~", "[]", "^+", "==", "DOMAIN", "SUBSET", "CASE", "OTHER", "x", "y", "1", "f", "f"};
  static long h; static int n;
  /** The names that are new since the last time, in the order of their numbers. Also after a text with an error: the next one that somebody types at the REPL has its strings in the order of these numbers. */
  static int had;
  static void names() throws Exception {
    Field table = UniqueString.class.getDeclaredField("internTbl"), count = InternTable.class.getDeclaredField("tokenCnt"); table.setAccessible(true); count.setAccessible(true);
    InternTable t = (InternTable) table.get(null); int now = count.getInt(t); while (had < now) h = h * 31 + t.get(++had).toString().hashCode();
  }
  static void walk(TreeNode t) { if (t == null) { h = h * 31 + 7; return; } n++; h = h * 1000003 + t.getKind(); h = h * 31 + t.getImage().hashCode(); h = h * 31 + UniqueString.uniqueStringOf(t.getImage()).getTok(); h = h * 31 + (t.heirs() == null ? 1 : 0); h = h * 31 + t.getLevel(); h = h * 31 + t.getProofLevel(); h = h * 31 + (t.getParent() == null ? 1 : 2); h = h * 31 + java.util.Arrays.hashCode(t.getPreComments()); h = h * 31 + t.getLocation().toString().hashCode(); TreeNode[] l = t.heirs(); if (l != null) { h = h * 31 + l.length; for (TreeNode x : l) walk(x); } }
  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); int many = Integer.parseInt(a[1]), good = 0; long all = 0, nodes = 0; PrintStream out = System.out; System.setOut(new PrintStream(OutputStream.nullOutputStream())); boolean show = a.length > 2;
    for (int i = 0; i < many; i++) {
      StringBuilder b = new StringBuilder("---- MODULE M ----\n").append(r.nextInt(4) == 0 ? "(* a comment *) " : "").append("VARIABLES x, y, f\n"); int defs = 1 + r.nextInt(3); if (i == 0) b.append("First == only\nSecond == another\nThird == x + y\n");
      for (int d = 0; d < defs; d++) {
        String[] in = {"D" + d + " == ", "D" + d + " == ", "D" + d + " == ", "D" + d + " == ", "D" + d + " == ", "D" + d + "(a, b) == ", "g" + d + "[z \\in {1}] == ", "ASSUME ", "THEOREM ", "LOCAL D" + d + " == ", "N" + d + " == INSTANCE M WITH x <- ", "ASSUME A" + d + " == "};
        b.append(in[r.nextInt(in.length)]); boolean list = r.nextInt(2) == 0; if (list) b.append("/\\ ");
        // Two of three are made from a good expression, and a third of all gets a word more or loses one.
        List<String> w = new ArrayList<>(); if (r.nextInt(3) > 0) expr(r, w, 3); else for (int k = 1 + r.nextInt(7); k > 0; k--) w.add(P[r.nextInt(P.length)]);
        if (r.nextInt(3) == 0) { int k = r.nextInt(w.size() + 1); if (r.nextInt(2) == 0 && k < w.size()) w.remove(k); else w.add(k, P[r.nextInt(P.length)]); }
        // A name only gets a number the first time that it's there. So some of them are new in each text.
        for (int k = 0; k < w.size(); k++) if ((w.get(k).equals("x") || w.get(k).equals("y") || w.get(k).equals("f")) && r.nextInt(3) == 0) w.set(k, w.get(k) + "_" + i + "_" + d + "_" + k);
        for (String s : w) { int q = r.nextInt(14); b.append(q == 0 ? "\n" : q == 1 ? "\n     " : q == 2 ? "\n       " : q == 3 ? "\n          " : q < 7 ? "" : q == 7 && r.nextInt(4) == 0 ? " (* \u00fcber *) " : " ").append(s); }
        b.append("\n"); if (list && r.nextInt(2) == 0) b.append("      /\\ y\n");
      }
      b.append("====\n"); h = 1; n = 0;
      TLAplusParser p = new TLAplusParser(new tla2sany.output.SilentSanyOutput(), b.toString().getBytes("UTF-8")); boolean ok; try { ok = p.parse(); } catch (Throwable t) { ok = false; h = h * 31 + t.getClass().getName().hashCode(); }
      if (ok) { good++; walk(p.ParseTree); } names(); nodes += n; all = all * 1000003 + h; if (show) out.println(i + " " + ok + " " + Long.toHexString(h) + " " + b.toString().replace("\n", "$")); else if (i % 1000 == 999) out.println(i + " " + Long.toHexString(all));
    }
    out.println(many + " texts, " + good + " with a tree, " + nodes + " nodes");
  }
  static String one(Random r) { String[] s = {"x", "y", "f", "1", "7", "\"s\"", "TRUE", "1.5", "{}", "{1, 2, 3}", "<<1, 2>>", "[a |-> 1, b |-> \"t\"]", "[a |-> 1]", "x [a |-> 1]", "f [b |-> 2]"}; return s[r.nextInt(s.length)]; }
  static void expr(Random r, List<String> w, int deep) {
    int k = deep == 0 ? 0 : r.nextInt(18);
    switch (k) {
      case 1: case 2: case 3: expr(r, w, deep - 1); w.add(new String[] {"+", "-", "=", "/\\", "\\/", "\\in", ":>", "@@", "=>", "..", "*"}[r.nextInt(11)]); expr(r, w, deep - 1); break;
      case 4: w.add("("); expr(r, w, deep - 1); w.add(")"); break;
      case 5: w.add("f"); w.add("["); expr(r, w, deep - 1); w.add("]"); break;
      case 6: w.add("f"); w.add("("); expr(r, w, deep - 1); w.add(","); expr(r, w, deep - 1); w.add(")"); break;
      case 7: w.add("<<"); expr(r, w, deep - 1); w.add(","); expr(r, w, deep - 1); w.add(">>"); break;
      case 8: w.add("{"); expr(r, w, deep - 1); w.add("}"); break;
      case 9: w.add("IF"); expr(r, w, deep - 1); w.add("THEN"); expr(r, w, deep - 1); w.add("ELSE"); expr(r, w, deep - 1); break;
      case 10: w.add("["); w.add("a"); w.add("|->"); expr(r, w, deep - 1); w.add(","); w.add("b"); w.add("|->"); expr(r, w, deep - 1); w.add("]"); break;
      case 11: w.add("x"); w.add("."); w.add("a"); break;
      case 12: expr(r, w, deep - 1); w.add("'"); break;
      case 13: w.add("LET"); w.add("z"); w.add("=="); expr(r, w, deep - 1); w.add("IN"); expr(r, w, deep - 1); break;
      case 14: w.add("x"); w.add("!"); w.add("y"); break;
      case 15: w.add("\\E"); w.add("z"); w.add("\\in"); expr(r, w, deep - 1); w.add(":"); expr(r, w, deep - 1); break;
      case 16: w.add("["); w.add("f"); w.add("EXCEPT"); w.add("!"); w.add("["); expr(r, w, deep - 1); w.add("]"); w.add("="); expr(r, w, deep - 1); w.add("]"); break;
      case 17: w.add("/\\"); expr(r, w, deep - 1); w.add("/\\"); expr(r, w, deep - 1); break;
      default: w.add(one(r));
    }
  }
}
