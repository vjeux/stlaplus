package tlc2.tool.impl;

import tla2sany.parser.Plain;
import tla2sany.semantic.*;
import tlc2.value.impl.*;

/**
 * The value of a definition that is a piece of plain data (`tla2sany.parser.Plain`), before anybody has asked for it. TLC works out each constant definition before it begins. Programs that write specifications put all tables of their library into each one, and a model only asks for a few of them: of 762,000 characters
 * in 273 definitions, for 126. So these wait.
 *
 * **Nobody can notice that.** Such a value has no errors, prints nothing, and its strings have their numbers since the file was read. What TLC could fail at is sorting: so a piece doesn't wait if it has a set whose members may not be comparable (`Plain.HARD`).
 *
 * **Nobody gets to see one of these.** They only stand in two tables, that of a node (`SemanticNode.getToolObject`) and that of all names (`Defns.get`), and both give the value, which is made then. So whoever doesn't know of this class is right, only slower. Who goes through all definitions, and just wants to know that one has a value, takes `glance`: that gives an empty tuple for it,
 * which is a value as plain and settled as the one that will come.
 */
public final class Later {
  /** `-Dstla.plain.later=false`: for tests: all values come at once. */
  private static final boolean ON = !"false".equals(System.getProperty("stla.plain.later"));
  private final Plain of; private volatile Value is;
  /** The class for records asks for the numbers of ten names as soon as anybody uses it, and TLC orders strings by their numbers. So it has to come now, and not with the value. */ private static Value first;
  private Later(final Plain p) { of = p; if ((p.bits & Plain.RECORD) != 0) first = RecordValue.EmptyRcd; }

  /** Null if the value of this definition has to come now. */
  static Later of(final ExprNode e, final int tool) { if (!ON || !(e instanceof OpApplNode)) return null; final OpApplNode a = (OpApplNode) e; final Plain p = a.plain(); return p != null && (p.bits & Plain.HARD) == 0 && a.valued(tool) && Pieces.truths(p) ? new Later(p) : null; }

  /** All workers share the value, so it's sorted before anybody else sees it, as in `SpecProcessor.evalConstantDefn`. */
  private Value get() {
    Value v = is; if (v != null) return v;
    synchronized (this) { if ((v = is) != null) return v; v = Pieces.value(of); v.deepNormalize(); is = v; return v; }
  }
  /** What stands in a table: the value of one of these, and everything else as it is. */
  public static Object now(final Object o) { return o instanceof Later ? ((Later) o).get() : o; }
  /** Whether this is one that nobody has asked for yet. */
  public static boolean open(final Object o) { return o instanceof Later && ((Later) o).is == null; }

  private static final Value SOME = new TupleValue(new Value[0]);
  /** What a name stands for where no context has it, as `lookup` says; an empty tuple for a value that isn't there yet. */
  public static Object glance(final SymbolNodeValueLookupProvider names, final SymbolNode n, final int tool) { return n.later(tool) ? SOME : names.lookup(n, tlc2.util.Context.Empty, false, tool); }
}
