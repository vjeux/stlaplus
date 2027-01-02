package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What an expression is for TLC's evaluator, found out once and kept beside its node (`Expr.form`). TLC asks for that each time: what kind of node it is, whether the operator has arguments, whether a context has ever had its name, whether it is a built-in one and which, whether it is one in Java, and what stands for the name.
 * None of this changes any more once the constants have their values, but for one thing: a name that no context has had yet can come into one later. Whoever counts on that says so (`SymbolNode.unbound`), and as soon as it happens, the node is looked at once more.
 *
 * `Tool.go` and `Tool.form` have a way of their own for each of these, and `Tool.appl` does all others. Only {@link FastTool} does this, and not with -coverage.
 */
final class Forms implements ToolGlobals {
  private Forms() { }
  /** Whatever has no form of its own: the node goes on as it is. */
  static final byte OTHER = 1;
  /** A string: `value`. TLC doesn't count these. A number: `value`, too, and `place` is the number itself. And a constant that has a value: `value`. */
  static final byte VALUE = 2, NUMBER = 3, CONSTANT = 4;
  /** The name of an argument, of a quantifier or of a LET: it is in the context, or TLC fails. And that of a variable. `held` is the symbol. */
  static final byte NAME = 5, VARIABLE = 6;
  /** r.f: `field`, as soon as it was there once; if r is a `NAME`, `held` is its symbol. */
  static final byte FIELD = 7;
  /** A call of a definition that needs nothing of whoever calls it but the arguments, and the same with one, two and three of them: `known` is a `Calls.Site`. */
  static final byte CALL = 8, CALL1 = 9, CALL2 = 10, CALL3 = 11;
  /** An operator in Java that `Operators` works out: `sort` says which. */
  static final byte JAVA = 12;
  /** These always have TRUE or FALSE as their value, see `Tool.test`: x = y, x # y, the same with a second part that stands there (`value`), ~p, x \in S, x \notin S, a comparison in Java (`sort`), and lists of /\ and \/; p /\ q, p \/ q and p => q, too. */
  static final byte EQUAL = 13, UNEQUAL = 14, SAME = 15, DIFFERENT = 16, NOT = 17, IN = 18, NOTIN = 19, ORDER = 20, ALL = 21, ANY = 22, AND = 23, OR = 24, IMPLIES = 25;
  static final byte IF = 26, APPLY = 27, LET = 28, LABEL = 29, AT = 30;
  /** <<a, b>>, {a, b}, [a |-> x, b |-> y], CASE, [f EXCEPT ![a] = b], and DOMAIN f. */
  static final byte TUPLE = 31, SET = 32, RECORD = 33, CASE = 34, EXCEPT = 35, DOMAIN = 36;
  /** \E, \A, {x \in S : p} and {e : x \in S} with one name, see `Loops.each`. */
  static final byte EACH = 37;
  /** The call of a small definition: `one` is a copy of its body with the arguments in it, see `Small`. Whoever has such a call as a part has the copy itself as its part. */
  static final byte COPY = 38;
  /** [x \in S |-> e] for one name, see `Loops.function`. */
  static final byte FUNCTION = 39;
  /** Somebody has come here once, and nobody has looked yet: many expressions are only worked out one time, such as the tables of a constant, and for these it costs more to find out what they are than it brings. So the first time TLC's own way has to do. Nothing else is known about such a node. */
  static final byte ONCE = 40;
  /** The operators of sets: cup, cap, \, \subseteq, SUBSET, UNION, and <=>, see `Sets`; and CHOOSE x \in S : p with one name. `place` is the operator. */
  static final byte SETS = 41, CHOOSE = 42;
  /** A sequence that is always the same, or {}, see `firm`: `value`, and `count` expressions. */
  static final byte FIRM = 43;
  /** F(x) for an operator F that the definition gets as an argument, or an operator of a definition around it: `held` is its symbol. */
  static final byte OPERATOR = 44;
  /** A call of a definition that gets an operator, or of an operator of a LET: the operator, or the body, looks for its names among those at the call, so all of these stay. `known` is a `Calls.Site`, as for `CALL`. */
  static final byte HANDS = 45;
  /** An operator in Java that `Operators` doesn't know: `value` is what calls the method, and `all` its arguments. */
  static final byte METHOD = 46;
  /** A long row of functions with @@, see `Merge`: `value` is what calls the method, and `all` are the functions. */
  static final byte TABLE = 47;

  static { if (!EXCEPT_AT.bound) EXCEPT_AT.bind(); }

  /** For an operator that `Operators` works out: its node knows its parts from now on. That can also be asked while the constants get their values, when the other forms aren't settled yet. */
  static boolean java(final Tool t, final Expr e) {
    if (e.form == JAVA || e.form == ORDER) return true; if (t.young || !t.swift) synchronized (SymbolNode.class) { early.add(e); }
    synchronized (SymbolNode.class) {
      if (e.form == JAVA || e.form == ORDER) return true; /* somebody else has been here meanwhile, and is using it */ final OpApplNode a = (OpApplNode) e.node; final SymbolNode n = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); byte w; int turn;
      do {
        turn = Expr.turn; if (!n.unbound(e)) return false; w = 0; e.sort = n.java; e.all = t.swift ? in(t, e, l) : Expr.of(l); e.one = e.all[0]; if (l.length > 1) e.two = e.all[1];
        if (t.swift) { parts(t, e, e.all); e.known = l.length == 2 && n.java <= Operators.MOD ? Operators.row(e) : null; if (e.known != null) { final Operators.Row r = (Operators.Row) e.known; r.name = name(t, r.base); } w = sum(e); }
      } while (turn != Expr.turn);
      e.form = Operators.orders(n.java) ? ORDER : JAVA; e.way = w; return true;
    }
  }

  /** Nodes that somebody has looked at while the constants got their values. They don't know their parts yet. As soon as a tool is ready, they are looked at once more: often these are the ones that are used most. */
  private static List<Expr> early = new ArrayList<>(); private static List<SymbolNode> names = new ArrayList<>();
  /** What this name stands for was found out while the constants got their values. */
  static void young(final SymbolNode n) { synchronized (SymbolNode.class) { names.add(n); } }
  /** A tool is ready. */
  static void ready() { synchronized (SymbolNode.class) { for (final SymbolNode n : names) n.stands = null; for (final Expr e : early) e.renew(); early = new ArrayList<>(); names = new ArrayList<>(); } }

  /** The names of the first two parts, and the second one itself if it is a number that stands there. */
  private static void parts(final Tool t, final Expr e, final Expr[] l) { e.held = name(t, l[0]); e.also = l.length > 1 ? name(t, l[1]) : null; e.value = null; if (l.length == 2 && stands(t, e, l[1]) && !(e.value instanceof IntValue)) e.value = null; }

  /** Whether this is the first time that somebody comes to this node. */
  static boolean first(final Expr e) { synchronized (SymbolNode.class) { if (e.form != 0 || e.way != 0) return false; e.form = ONCE; firsts++; return true; } }
  /** How often that was so: the first time, a call of a small definition counts as some expressions more than later. Only tests ask for it, see `Answers.checks`. */ static int firsts;
  /** Looks at a node for the first time, or once more after `SymbolNode.bind`. The tool has to be ready. The lock: see `SymbolNode.unbound`. */
  static void look(final Tool t, final Expr e) {
    synchronized (SymbolNode.class) {
      if (e.form != 0 && e.form != ONCE) return; if (t.young) early.add(e); byte k, w; int turn; do { turn = Expr.turn; k = found(t, e); if (k == JAVA || k == ORDER) return; w = straight(e, k); } while (turn != Expr.turn); // these two have theirs from `java`
      e.form = k; e.way = w;
    }
  }
  private static byte found(final Tool t, final Expr e) {
      byte k = OTHER; final SemanticNode n = e.node;
      if (n instanceof NumeralNode || n instanceof StringNode) { final Object v = n.getToolObject(Tool.toolId); if (v instanceof Value) { e.value = (Value) v; k = VALUE; if (v instanceof IntValue) { e.place = ((IntValue) v).val; k = NUMBER; } } }
      else if (n instanceof OpApplNode) k = of(t, e, (OpApplNode) n);
      else if (n instanceof LetInNode) { final Calls.Names l = Calls.names(t, e, (LetInNode) n); if (l != null) { e.known = l; k = LET; } }
      else if (n instanceof AtNode) k = AT;
      else if (n instanceof LabelNode) { e.one = Expr.of(((LabelNode) n).getBody()); k = LABEL; }
      return k;
  }

  /**
   * Expressions for which nothing has to be worked out if all names in them have their values: these only have to be looked up, and nobody needs a frame for that. `SIMPLE`: a name, a number, a string, a constant, or a.b, a.b.c or a.b.c.d for a name a. `SUM`: a number from one of the operators in Java for these. `ENTRY`: f[x], where f is simple and x one of the
   * two before. `ENTRY2`: f[x][y]. `PART`: f[x].b.c. `TEST`: a comparison of two of all these. If something isn't there, or not of the kind that is expected, the expression is worked out from its beginning, as any other; nothing has happened until then, because no part can fail, print, or sort anything before that.
   */
  /** `sort` of x = <<>> and x # <<>>, of x = "a" and x # "a", where `field` is the string, and of x = {} and x # {}. */ static final byte NOTHING = 1, WORD = 2, EMPTY = 3;
  static final byte SIMPLE = 1, SUM = 2, ENTRY = 3, ENTRY2 = 4, PART = 5, TEST = 6;
  /** P /\ Q, P \/ Q, P => Q, ~P and lists of these, where every part is one of those above or such a one itself: `known` is a `Chain`. */
  static final byte CHAIN = 7;
  /** <<a, b>> and [a |-> x, b |-> y] with up to eight parts that only have to be looked up. */
  static final byte ROW = 8;
  /**
   * The parts of such an expression one after the other, without the operators between them: where it goes on if part `i` is TRUE (`yes`) or FALSE (`no`), or `YES` or `NO` if the whole is known then. So it's a loop, however deep they stand in each other, and TLC's order: nobody looks at a part that TLC doesn't get to.
   */
  static final class Chain extends Known { static final int YES = -1, NO = -2; final Expr[] parts; final int[] yes, no; /** How many of the operators begin with this part: TLC counts these before it. */ final int[] more; /** Which operator it is a part of, and which one: for the text of an error. */ final Expr[] of; final int[] at; Chain(final Expr[] p, final int[] y, final int[] n, final int[] m, final Expr[] of, final int[] at) { parts = p; yes = y; no = n; more = m; this.of = of; this.at = at; } }
  /** More than so many are worked out in TLC's way. */ private static final int LONGEST = 24;
  private static byte chain(final Expr e) {
    final List<Expr> p = new ArrayList<>(); final List<int[]> to = new ArrayList<>(); begun = 0; whose.clear(); if (!chain(e, e, p, to, Chain.YES, Chain.NO, null, 0)) return 0; final int n = p.size(); final int[] y = new int[n], z = new int[n], m = new int[n], at = new int[n]; for (int i = 0; i < n; i++) { y[i] = to.get(i)[0]; z[i] = to.get(i)[1]; m[i] = to.get(i)[2]; at[i] = to.get(i)[3]; }
    e.known = new Chain(p.toArray(new Expr[n]), y, z, m, whose.toArray(new Expr[n]), at); whose.clear(); e.count = 0; return CHAIN;
  }
  /**
   * Adds what `p` stands for: `yes` and `no` say where it goes on. A place that comes only later is a number from `LATER` on until then. `whole` knows the parts of its parts from now on: if one of them only stands there because a definition is what it is, `whole` wants to hear of it as well when that changes.
   */
  private static boolean chain(final Expr whole, final Expr p, final List<Expr> l, final List<int[]> to, final int yes, final int no, final Expr of, final int at) {
    final int k = p == whole ? 0 : p.form; if (p != whole && p.way != CHAIN) { if (p.way == 0 || p.way == SUM || p.way == ROW || l.size() == LONGEST) return false; l.add(p); whose.add(of); to.add(new int[] {yes, no, begun, at}); begun = 0; return true; }
    begun++;
    final OpApplNode a = (OpApplNode) p.node; final ExprOrOpArgNode[] was = a.getArgs(); final Expr[] q = p.all; if (p != whole) for (int i = 0; i < q.length; i++) for (Expr x = Expr.of(was[i]); x != q[i]; x = x.one) if (x.form != COPY || !((OpApplNode) x.node).getOperator().unbound(whole)) return false;
    final int op = Calls.code(a.getOperator()); if (op == OPCODE_lnot) return chain(whole, q[0], l, to, no, yes, p, 0); final boolean and = op == OPCODE_land || op == OPCODE_cl;
    for (int i = 0; i < q.length; i++) {
      if (i == q.length - 1) return chain(whole, q[i], l, to, yes, no, p, i); final int next = LATER + later++; final boolean not = op == OPCODE_implies;
      if (!(not ? chain(whole, q[i], l, to, next, yes, p, i) : and ? chain(whole, q[i], l, to, next, no, p, i) : chain(whole, q[i], l, to, yes, next, p, i))) return false;
      for (final int[] t : to) for (int j = 0; j < 2; j++) if (t[j] == next) t[j] = l.size();
    } return false;
  }
  private static final int LATER = 1 << 20; /** Only used while the lock of `SymbolNode` is held. */ private static int later, begun; private static final List<Expr> whose = new ArrayList<>();
  /** Which of these it is, or 0; and `count`. The parts have been looked at. */
  private static byte straight(final Expr e, final byte k) {
    switch (k) {
      case VALUE: case NUMBER: e.count = 0; return SIMPLE;
      case NAME: case CONSTANT: e.count = 1; return SIMPLE;
      case AT: e.held = EXCEPT_AT; e.count = 0; return SIMPLE;
      case FIELD: {
        int n = 0; Expr p = e; for (; p.form == FIELD || p == e; p = p.one) { if (p.field == null || p.one == null || n == 3) return 0; n++; } if (p.form != NAME && p.form != AT && p.way != ENTRY && p.way != ENTRY2) return 0;
        final boolean name = p.form == NAME || p.form == AT; if (n == 1 && name) e.also = p.held; else e.known = new Path(p, name ? p.held : null, n, e); e.count = p.count + n; return name ? SIMPLE : PART;
      }
      case APPLY: if (e.one.way != SIMPLE && e.one.way != ENTRY || e.two.way != SIMPLE && e.two.way != SUM) return 0; e.count = 1 + e.one.count + e.two.count; return e.one.way == SIMPLE ? ENTRY : ENTRY2;
      case EQUAL: case UNEQUAL: e.sort = 0; if (e.one.way == 0) return 0; if (e.two.form == FIRM && e.two.all.length == 0) { e.sort = e.two.value instanceof TupleValue ? NOTHING : EMPTY; e.count = 2 + e.one.count; return TEST; } if (e.two.way == 0) return 0; e.count = 1 + e.one.count + e.two.count; return TEST;
      case AND: case OR: case IMPLIES: case NOT: case ALL: case ANY: return chain(e);
      case FIRM: return SIMPLE;
      case TUPLE: case RECORD: { e.count = 1; if (e.all.length > 8) return 0; for (final Expr x : e.all) { if (x.way == 0 || x.way == SUM || x.way >= TEST) return 0; e.count += x.count; } return ROW; }
      case SAME: case DIFFERENT: e.sort = 0; if (e.value instanceof StringValue) { e.sort = WORD; e.field = ((StringValue) e.value).val; } if (e.one.way == 0) return 0; e.count = 1 + e.one.count + (e.two.form == CONSTANT ? 1 : 0); return TEST;
      case IN: case NOTIN:
        if (e.one.way == 0) return 0;
        if (e.sort == Loops.WORDS && e.known != null) { final Loops.Words w = (Loops.Words) e.known; if (!w.plain && !w.models) return 0; e.count = 1 + e.one.count + w.count; return TEST; }
        if (e.sort == Loops.FIELDS && e.two.node instanceof OpApplNode && e.two.one != null && e.two.one.way != 0) { e.count = 2 + e.one.count + e.two.one.count; return TEST; } return 0;
      default: return 0;
    }
  }
  /** The same for an operator in Java, whose second part can be a number that stands there. */
  private static byte sum(final Expr e) {
    if (e.known != null) { final Operators.Row w = (Operators.Row) e.known; if (w.base.way != SIMPLE) return 0; e.count = w.steps.length / 2 + w.base.count; return SUM; }
    if (e.one.way != SIMPLE && !(Operators.orders(e.sort) && e.one.way != 0) || e.two != null && e.value == null && e.two.way != SIMPLE && !(Operators.orders(e.sort) && e.two.way != 0)) return 0; e.count = 1 + e.one.count + (e.two != null && e.value == null ? e.two.count : 0); return Operators.orders(e.sort) ? TEST : e.sort <= Operators.LEN ? SUM : 0;
  }
  /** [f EXCEPT !.a = x, ![i].b = y]: for each part its path, the field if the path is only one, where that was in the last record that came by, and what is put there. */
  static final class Updates extends Known {
    final Expr[][] paths; final UniqueString[] fields; final int[] places; final Expr[] to;
    Updates(final int n) { paths = new Expr[n][]; fields = new UniqueString[n]; places = new int[n]; to = new Expr[n]; }
  }
  private static Updates updates(final Tool t, final Expr e, final ExprOrOpArgNode[] l) {
    final Updates u = new Updates(l.length - 1);
    for (int i = 1; i < l.length; i++) {
      final ExprOrOpArgNode[] x = ((OpApplNode) l[i]).getArgs(), p = ((OpApplNode) x[0]).getArgs(); u.paths[i - 1] = in(t, e, p); u.to[i - 1] = in(t, e, x[1]);
      if (p.length == 1) { final Object v = p[0].getToolObject(Tool.toolId); if (p[0] instanceof StringNode && v instanceof StringValue) u.fields[i - 1] = ((StringValue) v).val; }
    } return u;
  }
  /**
   * <<>>, <<1, "a">>, <<c, <<1>>>> for a constant c, and {}: a sequence of values that stand there and that nobody can change, or the empty set. It is one object for all who ask, as if it were a constant itself: nobody writes into it, whoever changes a sequence makes a new one, and nobody can ask in TLA+ whether two are the same object. `count`: how many expressions TLC counts for it.
   * A set with members gets a new object each time, as in TLC: that isn't sorted, and `"a" \in {1}` fails with another text as soon as somebody has sorted the set.
   * If a context gets the name of one of the constants, `e` is looked at once more. An operator in Java that the user has brought could write into a value. Then each one who asks gets a new one.
   */
  private static boolean firm(final Tool t, final Expr e, final Expr[] l, final boolean set) {
    if (t.guests) return false; if (set) { if (l.length > 0) return false; e.value = new SetEnumValue(new ValueVec(0), true, tlc2.tool.coverage.CostModel.DO_NOT_RECORD); e.count = 1; return true; } int n = 1; final Value[] v = new Value[l.length];
    for (int i = 0; i < v.length; i++) { final Expr p = l[i]; if (p.form != VALUE && p.form != NUMBER && !(p.form == CONSTANT && ((OpApplNode) p.node).getOperator().unbound(e)) && !(p.form == FIRM && all(p.node, e))) return false; v[i] = p.value; if (!firm(v[i])) return false; n += p.form == CONSTANT ? 1 : p.form == FIRM ? p.count : 0; }
    e.value = new TupleValue(v, tlc2.tool.coverage.CostModel.DO_NOT_RECORD); e.count = n; return true;
  }
  /** Whether no context has the name of a constant in it; `e` hears of it if one gets it. */
  private static boolean all(final SemanticNode p, final Expr e) { for (final ExprOrOpArgNode x : ((OpApplNode) p).getArgs()) if (x instanceof OpApplNode && (((OpApplNode) x).getArgs().length == 0 ? Calls.code(((OpApplNode) x).getOperator()) == 0 && !((OpApplNode) x).getOperator().unbound(e) : !all(x, e))) return false; return true; }
  private static boolean firm(final Value v) { if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue) return true; if (!(v instanceof TupleValue)) return false; for (final Value x : ((TupleValue) v).elems) if (!firm(x)) return false; return true; }
  /** <<1, x, "a">>, {1, x} and [a |-> 1, b |-> x]: the numbers and the strings that stand there, and null for all other parts. TLC doesn't count these, and nobody has to look at them any more. */
  static final class Fixed extends Known { final Value[] values; Fixed(final Value[] v) { values = v; } }
  private static Fixed fixed(final Expr[] l) { return fixed(l, null); }
  /** `n`: for a record whose values stand where their names do in TLC's order, see `Names`. */
  private static Fixed fixed(final Expr[] l, final Names n) { Value[] v = null; for (int i = 0; i < l.length; i++) if (l[i].form == VALUE || l[i].form == NUMBER) { if (v == null) v = new Value[l.length]; v[n == null ? i : n.to[i]] = l[i].value; } return v == null ? null : new Fixed(v); }
  /** a.b.c: what stands in front, and the names of the fields; `places`: where each one was in the last record that came by. */
  /** Where a field was last time, to begin with. */ private static int nowhere() { return Claims.brings ? Expr.NOWHERE : 0; }
  static final class Path extends Known {
    final Expr base; final Object name; final int length; final UniqueString f1, f2, f3; int k1 = nowhere(), k2 = k1, k3 = k1;
    Path(final Expr b, final Object name, final int n, final Expr e) { base = b; this.name = name; length = n; f1 = n == 1 ? e.field : n == 2 ? e.one.field : e.one.one.field; f2 = n == 1 ? null : n == 2 ? e.field : e.one.field; f3 = n == 3 ? e.field : null; }
  }
  /** CASE: the conditions, null for OTHER, and what comes out. */
  static final class Cases extends Known {
    final Expr[] when, then;
    Cases(final Tool t, final Expr e, final ExprOrOpArgNode[] l) { when = new Expr[l.length]; then = new Expr[l.length]; for (int i = 0; i < l.length; i++) { final ExprOrOpArgNode[] p = ((OpApplNode) l[i]).getArgs(); when[i] = in(t, e, p[0]); then[i] = in(t, e, p[1]); } }
  }
  /** Whether this part is a number, a string or a constant that has its value. Then `e` has it from now on, and the number itself; and if a context gets the name of the constant later, `e` is looked at once more. */
  private static boolean stands(final Tool t, final Expr e, final Expr part) {
    look(t, part); final int k = part.form; if (k != VALUE && k != NUMBER && !(k == CONSTANT && ((OpApplNode) part.node).getOperator().unbound(e))) return false; e.value = part.value; e.place = k == CONSTANT ? part.value instanceof IntValue ? ((IntValue) part.value).val : 0 : part.place; return true;
  }
  /** What stands for a part: the part itself, or for the call of a small definition the copy of its body. If a context gets the name of the definition later, `e` is looked at once more, as the call itself is. */
  static Expr in(final Tool t, final Expr e, final SemanticNode n) {
    if (n == null) return null; Expr part = Expr.of(n); look(t, part); while (part.form == COPY && ((OpApplNode) part.node).getOperator().unbound(e)) { part = part.one; look(t, part); } return part;
  }
  /** The same for all parts. */
  private static Expr[] in(final Tool t, final Expr e, final ExprOrOpArgNode[] l) { if (l.length == 0) return Expr.NONE; final Expr[] r = new Expr[l.length]; for (int i = 0; i < l.length; i++) r[i] = in(t, e, l[i]); return r; }
  /** The symbol of a part that is a name; null for everything else. */
  private static Object name(final Tool t, final Expr part) { look(t, part); return part.form == NAME ? part.held : null; }
  private static byte of(final Tool t, final Expr e, final OpApplNode a) {
    final SymbolNode n = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); final int k = Calls.code(n);
    if (k == 0) {
      if (l.length == 0) {
        e.held = n; if (n.getKind() == VariableDeclKind) return VARIABLE; if (n instanceof FormalParamNode) return NAME;
        Object v = n.stands; if (v == null) v = Calls.stands(t, n);
        if (v instanceof Value && !(v instanceof OpValue) && !(v instanceof LazyValue) && n.unbound(e)) { e.value = (Value) v; return CONSTANT; }
        if (n.bound) return NAME; if (v != n || !calls(t, e, n)) return OTHER; e.known = new Calls.Site(t, (OpDefNode) n, Expr.NONE); return CALL;
      }
      if (n.java != 0) return java(t, e) ? e.form : OTHER; if (t.hands && n instanceof FormalParamNode && e.node.getToolObject(Once.ID) == null) { e.held = n; e.all = in(t, e, l); return OPERATOR; }
      Object v = n.stands; if (v == null) v = Calls.stands(t, n);
      if (v instanceof MethodValue && e.node.getToolObject(Once.ID) == null && n.unbound(e)) { e.value = (Value) v; if (l.length == 2 && Merge.is(a, v)) { e.all = in(t, e, Merge.parts(a)); return TABLE; } e.all = in(t, e, l); return METHOD; }
      if (v == n && hands(t, e, n)) { e.known = new Calls.Site(t, (OpDefNode) n, in(t, e, l)); return HANDS; }
      if (v != n || !calls(t, e, n)) return OTHER; final SemanticNode x = Small.of(t, a, (OpDefNode) n); if (x != null) { e.one = Expr.of(x); return COPY; }
      e.known = new Calls.Site(t, (OpDefNode) n, in(t, e, l)); return l.length == 1 ? CALL1 : l.length == 2 ? CALL2 : l.length == 3 ? CALL3 : CALL;
    }
    // In these three, the parts are pairs, and whoever works them out looks into each one.
    final boolean pairs = k == OPCODE_rc || k == OPCODE_case || k == OPCODE_exc, binds = k == OPCODE_be || k == OPCODE_bf || k == OPCODE_soa || k == OPCODE_sso || k == OPCODE_fc || k == OPCODE_nrfs; final Expr[] q = pairs || binds ? Expr.NONE : in(t, e, l);
    if (q.length > 0) e.one = q[0]; if (q.length > 1) e.two = q[1]; if (q.length > 2) e.three = q[2]; e.all = q; e.held = q.length > 0 ? name(t, q[0]) : null; e.also = q.length > 1 && k != OPCODE_rs ? name(t, q[1]) : null;
    switch (k) {
      case OPCODE_rs: { final Object v = l[1].getToolObject(Tool.toolId); if (v instanceof StringValue) e.selects(((StringValue) v).val); e.known = null; return FIELD; }
      case OPCODE_eq: return stands(t, e, q[1]) ? SAME : EQUAL; case OPCODE_noteq: return stands(t, e, q[1]) ? DIFFERENT : UNEQUAL; case OPCODE_land: return AND; case OPCODE_lor: return OR; case OPCODE_implies: return IMPLIES; case OPCODE_lnot: return NOT; case OPCODE_ite: return IF;
      case OPCODE_cl: return ALL; case OPCODE_dl: return ANY; case OPCODE_se: if (firm(t, e, q, true)) return FIRM; e.value = null; e.known = fixed(q); return SET; case OPCODE_exc: e.one = in(t, e, l[0]); e.known = updates(t, e, l); return EXCEPT; case OPCODE_domain: return DOMAIN;
      case OPCODE_fa: if (l.length != 2) return OTHER; if (!stands(t, e, q[1])) e.value = null; return APPLY;
      case OPCODE_in: case OPCODE_notin: e.sort = (byte) Loops.of(a, k); if (e.sort == Loops.FIELDS && Claims.brings) e.sort = Loops.NONE; /* a record from an operator of the user's can say that its names are in order when they aren't, and then TLC doesn't find each of them */ if (e.sort == Loops.WORDS) e.known = Loops.words(t, e, ((OpApplNode) l[1]).getArgs()); return k == OPCODE_in ? IN : NOTIN;
      case OPCODE_be: case OPCODE_bf: case OPCODE_soa: case OPCODE_sso: if (Loops.of(a, k) < Loops.PLACES) return OTHER; e.sort = (byte) Loops.of(a, k); e.place = k; e.held = Loops.bound(a); e.one = Expr.of(a.getBdedQuantBounds()[0]); e.two = Expr.of(l[0]); if (e.sort == Loops.PLACES) e.three = Expr.of(((OpApplNode) e.one.node).getArgs()[0]); e.known = Reads.of(t, e, EACH); e.also = Parts.LATER; return EACH;
      case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: case OPCODE_subseteq: case OPCODE_equiv: case OPCODE_subset: case OPCODE_union: e.place = k; return SETS;
      case OPCODE_bc: if (Loops.of(a, k) != Loops.EACH) return OTHER; e.held = Loops.bound(a); e.one = in(t, e, a.getBdedQuantBounds()[0]); e.two = in(t, e, l[0]); e.known = Reads.of(t, e, CHOOSE); return CHOOSE;
      case OPCODE_fc: case OPCODE_nrfs: if (Loops.of(a, k) != Loops.EACH) return OTHER; e.held = Loops.bound(a); e.one = in(t, e, a.getBdedQuantBounds()[0]); e.two = in(t, e, l[0]); e.known = Reads.of(t, e, FUNCTION); return FUNCTION;
      case OPCODE_tup: if (firm(t, e, q, false)) return FIRM; e.value = null; e.known = fixed(q); return TUPLE; case OPCODE_case: e.sort = 0; if (Loops.of(a, k) == Loops.CASE) { e.sort = 1; e.known = new Loops.Choice(a); } else e.known = new Cases(t, e, l); return CASE;
      case OPCODE_rc: {
        final UniqueString[] s = new UniqueString[l.length]; final Expr[] p = new Expr[l.length];
        for (int i = 0; i < s.length; i++) { final ExprOrOpArgNode[] x = ((OpApplNode) l[i]).getArgs(); final Object v = x[0].getToolObject(Tool.toolId); if (!(v instanceof StringValue)) return OTHER; s[i] = ((StringValue) v).getVal(); p[i] = in(t, e, x[1]); }
        final Names order = t.guests ? null : Names.of(s); e.sort = (byte) (order != null ? 1 : 0); e.held = order != null ? order : s; e.all = p; e.known = fixed(p, order); return RECORD;
      }
      default: return OTHER;
    }
  }
  /** Whether `n` keeps all names that there are at the call, and everybody who asks for one of its arguments does so in the same states, see `Stirs.tame`. */
  private static boolean hands(final Tool t, final Expr e, final SymbolNode n) {
    if (!t.hands || !(n instanceof OpDefNode) || !n.still || n.closed != 0 || Calls.code(n) != 0 || ((OpDefNode) n).getBody() == null || e.node.getToolObject(Once.ID) != null) return false; return ((OpApplNode) e.node).getArgs().length == ((OpDefNode) n).getParams().length && n.unbound(e);
  }
  /** Whether each call of `n` here gets a chain with nothing but its arguments, and everybody who asks for one of these does so in the same states, see `Tool.scope`. And nobody has marked this place, see `Once`. */
  private static boolean calls(final Tool t, final Expr e, final SymbolNode n) {
    if (!(n instanceof OpDefNode) || !t.calm || !n.still || n.closed == 0 || Calls.code(n) != 0 || e.node.getToolObject(Once.ID) != null) return false;
    final OpDefNode d = (OpDefNode) n; return ((OpApplNode) e.node).getArgs().length == d.getParams().length && n.unbound(e);
  }
}
