package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/**
 * What the compiler knows about a value: its form, and the registers with the rest.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: descriptions stand for values while code is made.
 */
abstract class V {
  /** Whether all of it is listed and sorted, as far as somebody has asked: 1 yes, 2 no. */
  byte plain; /** Whether there is something in it that TLC does not list, see `Compiler.opens`: 1 yes, 2 no. The same part can stand in a value a million times, as in <<a, a>> for an `a` that is made like that itself. */ byte opens;
  /**
   * How many parts there are in it, each counted as often as it stands there. What is made of others can only have so many: definitions that use the one before twice, 24 of them, make a value with 16 million parts, and whoever looks at them goes through all. TLC works out such a value once, and compares it only where somebody asks.
   */
  int size = 1; private static final int MOST_PARTS = 1 << 18;
  final void of(V[] l) { if (l == null) return; long n = 1; for (V v : l) n += v == null ? 1 : v.size; if (n > MOST_PARTS) throw new Code.Ask("a value with too many parts"); size = (int) n; }
  /** A value that is known when the code is made. */
  static final class Known extends V { /** Whether it is plain and nothing in it is wide: 1 yes, 2 no, 0 as long as nobody has asked. */ byte good; final Value v; /** The same as bits, for the code with this number. */ Set set; int in; Known(Value v) { this.v = v; } /** TLC's own object for the same value, which TLC has not sorted yet; null for all others. As long as it is like that, the code has to ask wherever it uses this, see `Compiler.sorted`. */ Value own; /** A list with nothing else, always the same one: see `Lists.of`. */ private Value[] alone; Value[] alone() { return alone != null ? alone : (alone = new Value[] {v}); } }
  /** A value of TLC with a part that is not listed or not sorted. TLC fills in such parts when it needs them, and what it does afterwards can be another
   *  thing. So nobody may ask it for more than its members, and the code answers for nothing else. */
  static final class Other extends V { final Value v; /** The constant of the specification that has this value, or null if it was made here. */ final tla2sany.semantic.SymbolNode name; Other(Value v, tla2sany.semantic.SymbolNode name) { this.v = v; this.name = name; } }
  /** `lo` and `hi`: what the register can have, where the form of a variable says so ({@link Shape#lo}) or where that was tested. */
  static final class Int extends V { final int r; final long lo, hi; Int(int r) { this(r, Integer.MIN_VALUE, Integer.MAX_VALUE); } Int(int r, long lo, long hi) { this.r = r; this.lo = lo; this.hi = hi; } }
  static final class Bool extends V { final int r; Bool(int r) { this.r = r; } }
  /** A string: the number of its text. */
  static final class Str extends V { final int r; Str(int r) { this.r = r; } }
  /** An untyped model value: its index. */
  /** `type`: which model values it can be, see `Shape.atom`. */ static final class Mod extends V { final int r, type; Mod(int r, int type) { this.r = r; this.type = type; } }
  /** Tuple, record or function with a domain that is known, in TLC's order. */
  static final class Fcn extends V { final int kind; final Value[] dom; final V[] vals; util.UniqueString[] names; IntervalValue interval; int words = -1, held; Fcn(int kind, Value[] dom, V[] vals) { this.kind = kind; this.dom = dom; this.vals = vals; of(vals); } }
  static final int TUPLE = 0, RECORD = 1, FUNCTION = 2, INTERVAL = 3;
  /** An enumerated set: one bit for each value of a list that is in TLC's order, 63 of them in a register: none is the number that stands for no answer. `r` is the first register, for lists with one. */
  static final class Set extends V { final Value[] list; final int r; final int[] w; /** If it was written out with only one member: that member. */ V one; Set(Value[] list, int r) { this(list, new int[] {r}); } Set(Value[] list, int[] w) { if (w.length != words(list.length)) throw new IllegalStateException("words of a set"); this.list = list; this.w = w; r = w[0]; } }
  /** One of some values that are known when the code is made, in TLC's order: its place in the list. Behind the end of a sequence that is 0. */
  static final class Place extends V { final Value[] list; final int r; Place(Value[] list, int r) { this.list = list; this.r = r; } }
  static final int EACH = 63, MOST = 256;
  static int words(int n) { return Math.max(1, (n + EACH - 1) / EACH); }
  /** How many bits word number i of a set has. */
  static int bits(int n, int i) { return Math.min(EACH, n - i * EACH); }
  /** The place of a member in one number: its word, and behind that six bits for its bit. */
  static int place(int i) { return i / EACH << 6 | i % EACH; }
  /** A set with one member, which is only known later. */
  static final class One extends V { final V of; One(V of) { this.of = of; size = of == null ? 1 : of.size + 1; } }
  /** A sequence whose length changes: the length, and as many elements as it can have. Those behind its end are all zeros. */
  static final class Seq extends V { final int len; final V[] vals; int words = -1, held; Seq(int len, V[] vals) { this.len = len; this.vals = vals; of(vals); } }
  /**
   * A set whose members can't have a bit each, such as a set of sets: some places, each with a member or without one. In a state it is a row: `len` says how many members there are, they stand in TLC's order, and all words behind the
   * last one are 0. Else `len` is -1, `there` says for each place whether its member is there, and `run` has a number: the places with the same number stand in TLC's order and have different members. Places with other numbers can stand in any order and
   * have equal members. What the description of a member says that is not there means nothing. `holes`: before a member there are at most so many places without one, in each run.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `FEW` and `SMALL`, from src/sets.blood and docs/engine.md, sections 3 and 5.
   */
  static final class Few extends V {
    static final int SLOTS = 32, MOST = SLOTS; final int len; final int[] there, run; final V[] vals; final int holes;
    Few(int len, V[] vals) { this(len, null, vals, null, 0); }
    Few(int[] there, V[] vals, int[] run, int holes) { this(-1, there, vals, run, holes); }
    private Few(int len, int[] there, V[] vals, int[] run, int holes) { this.len = len; this.there = there; this.vals = vals; this.run = run; this.holes = holes; of(vals); }
    boolean row() { return there == null; }
    /** The registers in front of those of the members. */
    int[] head() { return there == null ? new int[] {len} : there; }
    /** The same with other registers. */
    Few with(int[] head, V[] v) { return there == null ? new Few(head[0], v) : new Few(head, v, run, holes); }
    /** Which members are there, if `head` has these values. */
    boolean has(long[] head, int i) { return there == null ? i < head[0] : head[i] != 0; }
  }
  /** The numbers from one to another, in TLC an interval. */
  static final class Range extends V { final int lo, hi; Range(int lo, int hi) { this.lo = lo; this.hi = hi; } }
  /**
   * How many parts such a set may have, the same one counted each time. Whoever looks for a member goes through all of them, and an operator that uses itself can put the same set into the next one twice, as in R(X \\cap X, k - 1): then each level has twice as many. With more, the
   * code asks. As a function of code the operator gets such a set worked out, see `Loose`.
   */
  private static final int PARTS = 200; private static int parts(V v) { return v instanceof Lots ? ((Lots) v).size : v instanceof Filter ? ((Filter) v).size : 1; }
  private static int parts(V[] l) { int n = 1; for (V v : l) n += parts(v); if (n > PARTS) throw new Code.Ask("a set with too many parts that TLC keeps as it was written"); return n; }
  /** A set that TLC does not list, only asks for members: what it is, and its parts. */
  static final class Lots extends V { static final int PRODUCT = 0, FUNCTIONS = 1, RECORDS = 2, SUBSETS = 3, SEQUENCES = 4, CUP = 5, CAP = 6, DIFF = 7, UNION = 8, SET = 9; final int kind, size; final V[] parts; final util.UniqueString[] names; Lots(int kind, V[] parts, util.UniqueString[] names) { this.kind = kind; this.parts = parts; this.names = names; size = kind == SET ? 1 : V.parts(parts); } }
  /** {x \in S : p} for such a set. */
  static final class Filter extends V { final tla2sany.semantic.OpApplNode expr; final Compiler.Scope scope; final V[] s0, s1; final V set; final int size; Filter(tla2sany.semantic.OpApplNode expr, Compiler.Scope scope, V[] s0, V[] s1, V set) { this.expr = expr; this.scope = scope; this.s0 = s0; this.s1 = s1; this.set = set; size = V.parts(new V[] {set}); } }
  /**
   * Such a set that was worked out, with a bit for each member. TLC may have it as it was written, or as a list: nobody can notice which, as long as TLC can compare whatever is looked for in it with all that it is made of. `from` has these values, also those that never get
   * into the set. Everything that could tell the two apart has to ask, so whoever does not know this kind finds nothing in it.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: such sets are worked out at once and ask if something fails, `as_set` in src/code.blood and `filter` in src/sets.blood.
   */
  static final class Loose extends V { final Set set; final Value[] from; Loose(Set set, Value[] from) { this.set = set; this.from = from; } }
  /** A filter that TLC keeps as it was written, of which only the members are known, in TLC's order: for a question to TLC's evaluator, see `Compiler.valued`. Nobody else gets one. */
  static final class Only extends V { final V list; Only(V list) { this.list = list; } }
  /** Any other value with a part that TLC does not list, or may not list: the expression for it, and TLC's EvalControl. */
  static final class Open extends V { /** For a function that TLC keeps without its values, with another one of them: the old function, the argument and the new value there. */ Lam of; V at, is; final tla2sany.semantic.OpApplNode expr; final Compiler.Scope scope; final V[] s0, s1; final int control; Open(tla2sany.semantic.OpApplNode expr, Compiler.Scope scope, V[] s0, V[] s1, int control) { this.expr = expr; this.scope = scope; this.s0 = s0; this.s1 = s1; this.control = control; } }
  /** A function as it was written, without a list of its values: TLC works out only what is asked for. `self`: the name that it has inside of itself, or null. */
  static final class Lam extends V { final tla2sany.semantic.OpApplNode expr; final Compiler.Scope scope; final V[] s0, s1, doms; final tla2sany.semantic.SymbolNode self; /** The same with a list of its values, and where that is there. */ V list; Code in; int at; /** Whether it was made while a function was worked out that is applied. */ boolean kept; /** The form that its variable has, see `Compiler.goal`. */ Shape goal; Lam(tla2sany.semantic.OpApplNode expr, Compiler.Scope scope, V[] s0, V[] s1, V[] doms, tla2sany.semantic.SymbolNode self) { this.expr = expr; this.scope = scope; this.s0 = s0; this.s1 = s1; this.doms = doms; this.self = self; } }
  /** A value of any form: its word, see {@link Terms}. TLC has listed all of it. */
  static final class Any extends V { final int r; Any(int r) { this.r = r; } }
  /** A value that has no number, because a part of it is not listed: a place in the list of the values of the state. It can only be copied. */
  static final class Held extends V { final int r; Held(int r) { this.r = r; } }
}
