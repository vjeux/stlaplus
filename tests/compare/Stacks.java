import java.lang.reflect.*;
import java.util.*;
import tla2sany.parser.*;
import tla2sany.st.TreeNode;
import util.UniqueString;

/**
 * Stacks SEED [ROUNDS]: random steps with the parser's stack of operators and with its list of junctions, right ones and wrong ones: new stacks, many in each other and large ones, expressions and operators of all kinds, `r.f`, looks at
 * elements that aren't there. Prints numbers made from every answer, every tree and the text of every exception. In a specification such stacks have only a few elements. Run it with TLC's classes and with those of `overlay/`, compiled with
 * `-g`, because some texts name a variable. Without the option here, Java leaves out the text of an exception that comes often:
 *
 *   java -XX:-OmitStackTraceInFastThrow -cp tla2tools.jar Stacks.java 1 > a; java -XX:-OmitStackTraceInFastThrow -cp CLASSES:tla2tools.jar Stacks.java 1 > b; cmp a b
 */
public class Stacks {
  static Random r;
  static long sum;
  static void add(long x) { sum = sum * 1000003 + x; }
  static void add(String s) { add(s == null ? 5 : s.hashCode()); }

  static void tree(TreeNode n) {
    if (n == null) { add(3); return; }
    add(n.getKind()); add(n.getImage()); add(n.getLocation().toString());
    for (TreeNode h : n.heirs()) tree(h);
    add(4);
  }
  /** What a step does, or how it fails. */
  static void step(java.util.concurrent.Callable<Object> c) {
    try {
      Object x = c.call();
      if (x instanceof SyntaxTreeNode) tree((SyntaxTreeNode) x); else if (x instanceof Boolean || x instanceof Integer) add(x.toString()); else add(x == null ? 1 : 2);
    } catch (Throwable e) { while (e instanceof InvocationTargetException) e = e.getCause(); add(e.getClass().getName()); add(e.getMessage()); fails++; }
  }
  static long fails;

  static UniqueString M = UniqueString.uniqueStringOf("M");
  static int line = 1;
  static SyntaxTreeNode leaf(int kind, String image) {
    Token t = new Token(); t.kind = kind; t.image = image; line = line % 5000 + 1; t.beginLine = t.endLine = line; t.beginColumn = 1 + r.nextInt(9); t.endColumn = t.beginColumn + image.length() - 1;
    return new SyntaxTreeNode(M, t);
  }
  static final String[] OPS = {"+", "-", "*", "=", "\\land", "\\lor", "=>", "~>", "\\X", "\\cup", "..", "^", "'", "^+", "[]", "SUBSET", "~", "-.", "\\in", "<=>", ".", "\\o", "@@", ":>", "ENABLED", "DOMAIN", "%", "/", "<", ">"};

  static SyntaxTreeNode expression() { return r.nextInt(3) == 0 ? new SyntaxTreeNode(M, SyntaxTreeNodeKinds.TIMES, new SyntaxTreeNode[] {leaf(TLAplusParserConstants.IDENTIFIER, "a"), leaf(287, "\\X"), leaf(TLAplusParserConstants.IDENTIFIER, "b")}) : leaf(TLAplusParserConstants.IDENTIFIER, "x" + r.nextInt(9)); }
  static final class SyntaxTreeNodeKinds { static final int TIMES = tla2sany.st.SyntaxTreeConstants.N_Times; }

  static void push(OperatorStack s) {
    if (r.nextBoolean()) { SyntaxTreeNode n = expression(); step(() -> { s.pushOnStack(n, null); return null; }); return; }
    if (r.nextInt(8) == 0) { SyntaxTreeNode n = new SyntaxTreeNode(M, tla2sany.st.SyntaxTreeConstants.N_GenPostfixOp, new SyntaxTreeNode[] {leaf(97, "["), expression(), leaf(99, "]")}); step(() -> { s.pushOnStack(n, Operators.getOperator(UniqueString.uniqueStringOf("["))); return null; }); return; }
    String o = OPS[r.nextInt(OPS.length)]; SyntaxTreeNode n = leaf(193, o); step(() -> { s.pushOnStack(n, Operators.getOperator(UniqueString.uniqueStringOf(o))); return null; });
  }

  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[0]); int rounds = a.length > 1 ? Integer.parseInt(a[1]) : 20000; r = new Random(seed);
    Constructor<ParseErrors> errors = ParseErrors.class.getDeclaredConstructor(); errors.setAccessible(true);
    Method list = ParseErrors.class.getDeclaredMethod("errors"); list.setAccessible(true);
    Class<?> j = Class.forName("tla2sany.parser.JunctionListContext"); Constructor<?> make = j.getDeclaredConstructor(); make.setAccessible(true);
    Method begin = j.getDeclaredMethod("startNewJunctionList", int.class, int.class), end = j.getDeclaredMethod("terminateCurrentJunctionList"), bullet = j.getDeclaredMethod("isNewBullet", int.class, int.class), above = j.getDeclaredMethod("isAboveCurrent", int.class);
    for (Method m : new Method[] {begin, end, bullet, above}) m.setAccessible(true);
    Field op = Class.forName("tla2sany.parser.OSelement").getDeclaredField("op"), node = op.getDeclaringClass().getDeclaredField("node"); op.setAccessible(true); node.setAccessible(true);
    long steps = 0; int deepest = 0, largest = 0;
    for (int k = 1; k <= rounds; k++) {
      ParseErrors e = errors.newInstance(); OperatorStack s = new OperatorStack(e); int deep = 0, plain = r.nextInt(3), many = r.nextInt(20) == 0 ? 600 : 40;
      // Now and then a very large stack, or many in each other: neither comes from a real specification.
      if (r.nextInt(40) == 0) { for (int i = r.nextInt(90); i > 0; i--) { s.newStack(); deep++; int n = r.nextInt(5); for (int m = 0; m < n; m++) push(s); } }
      if (r.nextInt(40) == 0) { if (deep == 0) { s.newStack(); deep++; } for (int i = r.nextInt(300); i > 0; i--) push(s); }
      for (int i = r.nextInt(many); i > 0; i--) {
        steps++; int w = r.nextInt(100);
        if (deep > 0) largest = Math.max(largest, s.size()); deepest = Math.max(deepest, deep);
        // The parser never asks an empty OperatorStack for more than this.
        if (deep == 0 || w < 6) { if (deep == 0) step(() -> s.preInEmptyTop()); s.newStack(); deep++; }
        else if (w < 12) { s.popStack(); deep--; }
        else if (w < 50) push(s);
        else if (w < 66) step(() -> { s.reduceStack(); return null; });
        else if (w < 74) { SyntaxTreeNode dot = leaf(91, "."), f = leaf(TLAplusParserConstants.IDENTIFIER, "f"); step(() -> { s.reduceRecord(dot, f); return null; }); }
        else if (w < 78) step(() -> { SyntaxTreeNode n = s.finalReduce(); return n; });
        else if (w < 84) step(() -> { Object t = s.topOfStack(); if (t == null) return null; Operator o = (Operator) op.get(t); add(o == null ? "none" : "" + o); tree((SyntaxTreeNode) node.get(t)); return 1; });
        else if (w < 87) step(() -> { s.popCurrentTop(); return null; });
        else if (w < 90) step(() -> s.bottomOfStack());
        else if (w < 93) step(() -> s.preInEmptyTop());
        else if (w < 95) step(() -> s.isWellReduced());
        else if (w < 97) step(() -> s.empty());
        else step(() -> s.size());
      }
      // Everything that is still there, from the last stack to the first.
      while (deep > 0) { while (s.size() > 0) { step(() -> { Object t = s.topOfStack(); Operator o = (Operator) op.get(t); add(o == null ? "none" : "" + o); tree((SyntaxTreeNode) node.get(t)); return 1; }); s.popCurrentTop(); } step(() -> s.preInEmptyTop()); s.popStack(); deep--; }
      for (Object x : (Object[]) list.invoke(e)) add(((tla2sany.st.ParseError) x).reportedError());
      Object c = make.newInstance();
      for (int i = r.nextInt(60); i > 0; i--) {
        int w = r.nextInt(10), col = r.nextInt(12) == 0 ? new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE, 0, -1}[r.nextInt(4)] : 1 + r.nextInt(9), kind = r.nextInt(8) == 0 ? 5 : r.nextBoolean() ? TLAplusParserConstants.AND : TLAplusParserConstants.OR; steps++;
        step(() -> w < 3 ? begin.invoke(c, col, kind) : w < 5 ? end.invoke(c) : w < 7 ? bullet.invoke(c, col, kind) : above.invoke(c, col));
      }
      for (String o : OPS) if (k % 50 == 1) step(() -> { Operator x = Operators.getMixfix(Operators.getOperator(UniqueString.uniqueStringOf(o))); return x == null ? null : x.toString().length(); });
      if (k % 1000 == 0) System.out.println("round " + k + " " + Long.toHexString(sum));
    }
    System.out.println(steps + " steps, " + fails + " of them fail; up to " + deepest + " stacks in each other, up to " + largest + " elements in one: " + Long.toHexString(sum));
  }
}
