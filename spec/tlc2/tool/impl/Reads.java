package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.ToolGlobals;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What a loop reads of the names around it, for `Answers`: with the same values for all of that, it has the same value. \E x \in S : p, \A x \in S : p, {e : x \in S}, {x \in S : p}, [x \in S |-> e] and CHOOSE x \in S : p are worked out member by member, so that is often the most expensive thing that a definition does, and often it only looks at a small
 * part of what the definition has got: `{i \in 1..s.objs.size : At(s.objs, i).state = "failed"}` only reads `s.objs`, whatever else has changed in `s`.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: there, the value of an expression is remembered by all that it reads (src/recall.blood).
 *
 * The loop's text says what it reads. Each name that isn't its own counts as a whole, or for r.f, r.f.g and r.f.g.h only this field of it, if nothing else in the loop asks for more. Whatever isn't known here counts as something that reads more than that, and then there is no answer to keep:
 * a variable, a prime, an operator that the definition has got as an argument, an operator of a LET around the loop, a definition that depends on more than its arguments, and a constant that can still change where it stands (`Stirs.solids`).
 */
final class Reads extends Known implements ToolGlobals {
  /** The loop, what it is (`Forms.EACH`, `FUNCTION` or `CHOOSE`), and its number in `Answers`. */ final Expr loop; final byte kind; final int asked;
  /** How many there are, and each of them: a name, and the fields behind it. `places`: where these were in the last record that came by. */ final int size; private final Object[] names; private final UniqueString[][] fields; private final int[][] places;
  private Reads(final Expr e, final byte k, final List<Object> n, final List<UniqueString[]> f) { loop = e; kind = k; asked = numbers.computeIfAbsent(e.node, x -> Answers.number()); size = n.size(); names = n.toArray(); fields = f.toArray(new UniqueString[0][]); places = new int[size][]; for (int i = 0; i < size; i++) places[i] = new int[fields[i].length]; }

  /** The value of one of these if it is there already, else null. Nothing has happened then. */
  Value value(final Tool t, final int i, final Context c, final Moment m) {
    Value v = c.near(names[i]); if (v == null && (v = Calls.now((SymbolNode) names[i], c, m)) == null) return null; final UniqueString[] f = fields[i]; if (f.length == 0) return v; final int[] at = places[i];
    for (int k = 0; k < f.length; k++) { if (!(v instanceof RecordValue)) return null; final RecordValue r = (RecordValue) v; if (!t.only && !r.stays()) return null; final int had = at[k], p = r.place(f[k], had); if (p < 0) return null; if (p != had && (t.only || had == 0)) at[k] = p; /* several workers have the same places */ v = r.values[p]; } return v;
  }

  /** So many names and fields at most: as many as the arguments of a definition, see `Answers`. */ private static final int MOST = 3;
  /** For a loop that somebody looks at for the first time. Null if its value can't be kept. Whoever asks has the lock of `SymbolNode`. */
  static Reads of(final Tool t, final Expr e, final byte kind) {
    if (!t.keeps() || t.young || e.place == OPCODE_soa) return null; /* {e : x \in S} comes out unsorted, so it can still change */ final Look l = new Look(t); if (!l.look(e.node, Collections.emptySet())) return null;
    // r and r.f: then all of r counts.
    for (int i = l.names.size() - 1; i >= 0; i--) for (int j = 0; j < l.names.size(); j++) if (i != j && l.names.get(i) == l.names.get(j) && begins(l.fields.get(j), l.fields.get(i))) { l.names.remove(i); l.fields.remove(i); break; }
    return l.names.size() > MOST ? null : new Reads(e, kind, l.names, l.fields);
  }
  /** The number of each loop. It stays the same if somebody looks at the loop once more (`Expr.again`). */ private static final Map<SemanticNode, Integer> numbers = new IdentityHashMap<>();
  private static boolean begins(final UniqueString[] a, final UniqueString[] b) { if (a.length > b.length) return false; for (int i = 0; i < a.length; i++) if (!a[i].equals(b[i])) return false; return true; }

  private static final class Look {
    private final Tool t; final List<Object> names = new ArrayList<>(); final List<UniqueString[]> fields = new ArrayList<>(); /** How many expressions may still come: a loop can have a whole program in it. */ private int left = 600; Look(final Tool t) { this.t = t; }
    private static final UniqueString[] WHOLE = new UniqueString[0]; private static final UniqueString LAMBDA = UniqueString.uniqueStringOf("LAMBDA");
    private boolean reads(final Object n, final UniqueString[] f) { for (int i = 0; i < names.size(); i++) if (names.get(i) == n && Arrays.equals(fields.get(i), f)) return true; names.add(n); fields.add(f); return true; }
    /** `own`: the names that the loop has itself. False if somebody can't say what this reads. */
    boolean look(final SemanticNode e, final Set<Object> own) {
      if (e == null || e instanceof NumeralNode || e instanceof StringNode) return true; if (--left < 0) return false;
      if (e instanceof AtNode) return own.contains(EXCEPT_AT) || reads(EXCEPT_AT, WHOLE); if (e instanceof LabelNode) return look(((LabelNode) e).getBody(), own);
      if (e instanceof LetInNode) { final OpDefNode[] l = ((LetInNode) e).getLets(); final Set<Object> in = new HashSet<>(own); for (final OpDefNode d : l) { in.add(d); in.addAll(Arrays.asList(d.getParams())); } for (final OpDefNode d : l) if (!look(d.getBody(), in)) return false; return look(((LetInNode) e).getBody(), in); }
      if (e instanceof OpArgNode) { final SymbolNode o = ((OpArgNode) e).getOp(); final int k = Calls.code(o); return own.contains(o) || (k != 0 ? !elsewhere(k) : lambda(o, own) || alone(o)); }
      if (!(e instanceof OpApplNode)) return false; final OpApplNode a = (OpApplNode) e; if (a.plain() != null && a.valued(Tool.toolId)) return true; final SymbolNode o = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); final int k = Calls.code(o);
      if (k == 0) {
        if (!own.contains(o) && !alone(o)) return l.length == 0 && outside(o) && reads(o, WHOLE); return all(l, own);
      }
      if (k == OPCODE_rs) { final Object n = name(a, own, 0); if (n != null) return reads(n, path(a)); return look(l[0], own); }
      if (k == OPCODE_exc) { // [f EXCEPT ![a].b = x]: only in a and x there is an @ that belongs to it
        if (!look(l[0], own)) return false; final Set<Object> in = new HashSet<>(own); in.add(EXCEPT_AT); for (int i = 1; i < l.length; i++) { final ExprOrOpArgNode[] p = ((OpApplNode) l[i]).getArgs(); if (!look(p[0], in) || !look(p[1], in)) return false; } return true;
      }
      if (elsewhere(k)) return false;
      Set<Object> in = own; if (a.getBdedQuantBounds() != null) for (final ExprNode b : a.getBdedQuantBounds()) if (!look(b, own)) return false;
      if (a.getBdedQuantSymbolLists() != null || a.getUnbdedQuantSymbols() != null) { in = new HashSet<>(own); if (a.getBdedQuantSymbolLists() != null) for (final FormalParamNode[] q : a.getBdedQuantSymbolLists()) in.addAll(Arrays.asList(q)); if (a.getUnbdedQuantSymbols() != null) in.addAll(Arrays.asList(a.getUnbdedQuantSymbols())); }
      return all(l, in);
    }
    /** Whether this built-in operator asks for something in another state. */
    private static boolean elsewhere(final int k) { return k == OPCODE_enabled || k >= OPCODE_prime; }
    private boolean all(final ExprOrOpArgNode[] l, final Set<Object> own) { for (final ExprOrOpArgNode x : l) if (!look(x, own)) return false; return true; }
    /** LAMBDA x : e. */
    private boolean lambda(final SymbolNode o, final Set<Object> own) { if (!(o instanceof OpDefNode) || o.closed != 0 || o.getName() != LAMBDA) return false; final Set<Object> in = new HashSet<>(own); in.addAll(Arrays.asList(((OpDefNode) o).getParams())); return look(((OpDefNode) o).getBody(), in); }
    /** r.f.g for a name r that isn't the loop's own: this name; else null. */
    private Object name(final OpApplNode a, final Set<Object> own, final int n) {
      if (!(a.getArgs()[1] instanceof StringNode) || n == 3 || !(a.getArgs()[0] instanceof OpApplNode)) return null; final OpApplNode r = (OpApplNode) a.getArgs()[0]; if (r.plain() != null) return null; final SymbolNode o = r.getOperator(); final int k = Calls.code(o); if (k == OPCODE_rs) return name(r, own, n + 1);
      return k == 0 && r.getArgs().length == 0 && !own.contains(o) && outside(o) && !alone(o) ? o : null;
    }
    /** An argument, or the name of a LET or of a loop around this one. */ private static boolean outside(final SymbolNode o) { return o instanceof FormalParamNode || o instanceof OpDefNode && o.closed == 0; }
    private static UniqueString[] path(final OpApplNode a) { final List<UniqueString> l = new ArrayList<>(); for (ExprOrOpArgNode p = a; p instanceof OpApplNode && Calls.code(((OpApplNode) p).getOperator()) == OPCODE_rs; p = ((OpApplNode) p).getArgs()[0]) l.add(0, ((StringNode) ((OpApplNode) p).getArgs()[1]).getRep()); return l.toArray(WHOLE); }
    /** A definition of a module, or a constant: whether what TLC works out for it depends on nothing but its arguments, and can't change any more. That can be another definition, a value, or an operator in Java. */
    private boolean alone(final SymbolNode o) {
      if (!(o instanceof OpDefNode || o instanceof OpDeclNode) || o.getKind() == tla2sany.semantic.ASTConstants.VariableDeclKind) return false; Object v = o.stands; if (v == null) v = Calls.stands(t, o);
      if (v instanceof OpDefNode) { final OpDefNode d = (OpDefNode) v; return d.closed != 0 && d.still && o.solid && Calls.code(d) == 0 && d.getBody() != null; } return v instanceof OpValue ? !(v instanceof OpLambdaValue) && (QuietTool.pure(v) || QuietTool.writes(v)) : v instanceof Value && !(v instanceof LazyValue) && Itself.settled((Value) v);
    }
  }
}
