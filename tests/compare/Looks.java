import java.lang.reflect.*;
import java.util.*;
import tla2sany.parser.*;

/**
 * Looks SEED [MORE]: the parser of specifications asks in 74 places whether what comes next is of some form (`jj_2_1` to `jj_2_74`). This asks all of these questions itself, with tokens that it makes: each kind as the first token
 * and each as the second one, to the left and to the right of a junction list, with and without an operator on top of the stack; and then MORE times (5 million) with up to seven tokens in a row from those that decide something.
 * It prints for each place a number made from all answers and from what the parser writes down for its error message. The order is random, and the parser in `overlay/` keeps answers, so other seeds check other orders:
 *
 *   java -cp tla2tools.jar Looks.java 1 > a; java -cp CLASSES:tla2tools.jar Looks.java 1 > b; cmp a b
 */
public class Looks {
  static final int M = Integer.MAX_VALUE;
  /** How many tokens each place may look ahead, from the calls in the parser. */
  static final int[] AHEAD = {1, 2, 2, 2, 2, 2, 1, M, M, M, M, 3, 2, 1, 1, 2, 2, 2, 2, 2, 2, 3, 1, 2, 2, 1, 1, 1, 1, 1, 1, 1, 2, M, M, 1, 2, 2, M, 1, M, M, M, 1, 1, M, M, 1, 1, 2, 2, M, M, M, M, M, 1, 1, M, M, M, M, M, M, M, 1, M, 2, M, M, M, 2, 1, 1};
  static final int KINDS = TLAplusParserConstants.tokenImage.length;
  static Object parser, junctions, operators, call0;
  /** Null for TLC's parser. */ static Field draft;
  static Field token, la, rtns, junctionsOf, operatorsOf, gen, arg, first, next;
  static Constructor<?> call, stack, list;
  static Method[] look = new Method[74];
  static Method begin, newStack, push;
  static Random r;

  static Field field(Class<?> c, String n) throws Exception { Field f = c.getDeclaredField(n); f.setAccessible(true); return f; }
  static Method method(Class<?> c, String n, Class<?>... p) throws Exception { Method m = c.getDeclaredMethod(n, p); m.setAccessible(true); return m; }

  static Token make(int kind, int column) {
    Token t = new Token(); t.kind = kind; t.beginLine = t.endLine = 7; t.beginColumn = t.endColumn = column;
    String s = TLAplusParserConstants.tokenImage[kind];
    t.image = kind == TLAplusParserConstants.IDENTIFIER ? r.nextInt(4) == 0 ? "@" : "x" : s.startsWith("\"") && s.length() > 2 ? s.substring(1, s.length() - 1) : "1";
    return t;
  }

  /** The junction list around: none, one further to the left, or one further to the right than the first token. */
  static final int LISTS = 3;
  /** What is on the stack of operators: nothing at all, an empty stack, an expression, an infix, a prefix and a postfix operator. */
  static final int STACKS = 6;
  static Object[] lists = new Object[LISTS], stacks = new Object[STACKS];

  static long answer(int place) throws Exception { try { return (Boolean) look[place].invoke(parser, AHEAD[place]) ? 1 : 2; } catch (InvocationTargetException e) { return e.getCause().getClass().getName().hashCode(); } }
  static long first(Object parser, int place, Object[] all) throws Exception { Object c = all[place]; int a = la.getInt(parser); all[place] = null; draft.setBoolean(parser, true); long g = answer(place); draft.setBoolean(parser, false); all[place] = c; la.setInt(parser, a); return g; }

  static long ask(int place, Token[] l, int list, int ops) throws Exception {
    Token at = make(TLAplusParserConstants.IDENTIFIER, 1);
    Token t = at; for (Token x : l) { t.next = x; t = x; } t.next = null;
    token.set(parser, at); junctionsOf.set(parser, lists[list]); operatorsOf.set(parser, stacks[ops]);
    Object[] all = (Object[]) rtns.get(parser); all[place] = call.newInstance();
    // The first reading of the parser in `overlay/` writes nothing down for messages. It has to give the same answer. It is asked first, because it takes answers from before, and then once more.
    long g = draft == null ? 0 : first(parser, place, all); long h = answer(place); if (draft != null && (g != h || first(parser, place, all) != h)) h = h * 31 + 55;
    h = h * 31 + la.getInt(parser); Object c = all[place];
    h = h * 31 + gen.getInt(c); h = h * 31 + arg.getInt(c); h = h * 31 + (first.get(c) == at ? 1 : 0); h = h * 31 + (next.get(c) == null ? 1 : 0);
    // Nobody else may have changed the tokens.
    t = at.next; for (Token x : l) { if (t != x) h = h * 31 + 77; t = t == null ? null : t.next; }
    return h;
  }

  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[0]); int more = a.length > 1 ? Integer.parseInt(a[1]) : 5000000; r = new Random(seed);
    parser = new TLAplusParser(new java.io.ByteArrayInputStream(new byte[0]), "UTF-8"); Class<?> c = TLAplusParser.class;
    try { draft = field(c, "draft"); } catch (NoSuchFieldException e) { } token = field(c, "token"); la = field(c, "jj_la"); rtns = field(c, "jj_2_rtns"); junctionsOf = field(c, "junctionListCtx"); operatorsOf = field(c, "OperatorStack");
    Class<?> calls = ((Object[]) rtns.get(parser)).getClass().getComponentType(); call = calls.getDeclaredConstructor(); call.setAccessible(true);
    gen = field(calls, "gen"); arg = field(calls, "arg"); first = field(calls, "first"); next = field(calls, "next");
    for (int i = 0; i < 74; i++) look[i] = method(c, "jj_2_" + (i + 1), int.class);
    Class<?> j = junctionsOf.getType(); list = j.getDeclaredConstructor(); list.setAccessible(true); begin = method(j, "startNewJunctionList", int.class, int.class);
    for (int i = 0; i < LISTS; i++) { lists[i] = list.newInstance(); if (i > 0) begin.invoke(lists[i], i == 1 ? 3 : 7, TLAplusParserConstants.AND); }
    Constructor<ParseErrors> errors = ParseErrors.class.getDeclaredConstructor(); errors.setAccessible(true);
    SyntaxTreeNode node = new SyntaxTreeNode(util.UniqueString.uniqueStringOf("M"), make(TLAplusParserConstants.IDENTIFIER, 5));
    String[] ops = {null, null, null, "+", "SUBSET", "'"};
    for (int i = 0; i < STACKS; i++) { OperatorStack s = new OperatorStack(errors.newInstance()); if (i > 0) s.newStack(); if (i > 1) s.pushOnStack(node, ops[i] == null ? null : Operators.getOperator(util.UniqueString.uniqueStringOf(ops[i]))); stacks[i] = s; }

    long[] sum = new long[74]; long n = 0;
    // Each kind first and each second, in a random order. A third one is there, too, so that a longer look finds something.
    int size = 74 * KINDS, step = 1000003; while (gcd(step, size) != 1) step++;
    for (int round = 0; round < KINDS; round++) {
      int from = r.nextInt(size);
      for (int k = 0; k < size; k++) {
        int x = (int) ((from + (long) k * step) % size), place = x / KINDS, kind = x % KINDS, second = (kind * 7 + round) % KINDS;
        sum[place] = sum[place] * 1000003 + ask(place, new Token[] {make(kind, 5), make(second, r.nextInt(12)), make(r.nextInt(KINDS), r.nextInt(12))}, r.nextInt(LISTS), r.nextInt(STACKS)); n++;
        // The same two in a junction list, and the second one stands to the right of it, to the left of it, and to the right again: the first answer mustn't come back for the second question.
        for (int side = 0; side < 3; side++) { sum[place] = sum[place] * 1000003 + ask(place, new Token[] {make(kind, 5), make(second, side == 1 ? 2 : 9), make(r.nextInt(KINDS), 9)}, 1, r.nextInt(STACKS)); n++; }
      }
    }
    int[] few = {TLAplusParserConstants.IDENTIFIER, TLAplusParserConstants.IDENTIFIER, TLAplusParserConstants.IDENTIFIER, TLAplusParserConstants.NUMBER_LITERAL, TLAplusParserConstants.STRING_LITERAL, TLAplusParserConstants.LAB, TLAplusParserConstants.RAB, TLAplusParserConstants.LSB, TLAplusParserConstants.RSB, TLAplusParserConstants.LBC, TLAplusParserConstants.RBC, TLAplusParserConstants.LBR, TLAplusParserConstants.RBR, TLAplusParserConstants.COMMA, TLAplusParserConstants.COMMA, TLAplusParserConstants.COLON, TLAplusParserConstants.COLONCOLON, TLAplusParserConstants.DOT, TLAplusParserConstants.BANG, TLAplusParserConstants.MAPTO, TLAplusParserConstants.IN, TLAplusParserConstants.AND, TLAplusParserConstants.OR, TLAplusParserConstants.DEF, TLAplusParserConstants.USE, TLAplusParserConstants.ONLY, TLAplusParserConstants.HIDE, TLAplusParserConstants.ASSUME, TLAplusParserConstants.BOXASSUME, TLAplusParserConstants.PROVE, TLAplusParserConstants.DEFBREAK, TLAplusParserConstants.CASE, TLAplusParserConstants.OTHER, TLAplusParserConstants.ARROW, TLAplusParserConstants.LET, TLAplusParserConstants.IF, TLAplusParserConstants.CHOOSE, TLAplusParserConstants.EXISTS, TLAplusParserConstants.FORALL, TLAplusParserConstants.SUBSTITUTE, TLAplusParserConstants.EXCEPT, TLAplusParserConstants.WF, TLAplusParserConstants.SF, TLAplusParserConstants.US, TLAplusParserConstants.ARSB, TLAplusParserConstants.op_57, TLAplusParserConstants.op_76, TLAplusParserConstants.ProofStepLexeme, TLAplusParserConstants.BareLevelLexeme, TLAplusParserConstants.UnnumberedStepLexeme, TLAplusParserConstants.EOF, TLAplusParserConstants.CASESEP, TLAplusParserConstants.THEOREM, TLAplusParserConstants.INSTANCE, TLAplusParserConstants.LOCAL, TLAplusParserConstants.EXTENDS, TLAplusParserConstants.VARIABLE, TLAplusParserConstants.CONSTANT, TLAplusParserConstants.RECURSIVE, TLAplusParserConstants.LAMBDA};
    // Every second time these are the tokens of the question before, and only the last one is another: whoever keeps an answer has to know how many tokens it is about.
    Token[] l = null; int place = 0;
    for (int k = 0; k < more; k++) {
      if (l != null && r.nextInt(2) == 0) { l = l.clone(); l[l.length - 1] = make(few[r.nextInt(few.length)], l.length == 1 ? 5 : r.nextInt(12)); } else { l = new Token[1 + r.nextInt(7)]; for (int i = 0; i < l.length; i++) l[i] = make(few[r.nextInt(few.length)], i == 0 ? 5 : r.nextInt(12)); place = r.nextInt(74); }
      sum[place] = sum[place] * 1000003 + ask(place, l, r.nextInt(LISTS), r.nextInt(STACKS)); n++;
    }
    for (int i = 0; i < 74; i++) System.out.println("jj_2_" + (i + 1) + " " + Long.toHexString(sum[i]));
    System.out.println(n + " questions");
  }
  static int gcd(int a, int b) { return b == 0 ? a : gcd(b, a % b); }
}
