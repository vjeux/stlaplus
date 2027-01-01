package tla2sany.semantic;

/**
 * sTLA+: what stands in the body of a definition. After SANY, TLC goes through the whole graph three times and asks the same of each node: whether its operator has a value, whether something in it asks for another state, and how high its level is at most. For all three it only matters which symbols are in there, and not where or how often.
 * `Quick` comes to each node once to find its level, and writes them down on the way. In a specification of 3.7 MB, 246,000 nodes have 40,000 symbols in this sense, and each definition has them side by side.
 *
 * Definitions of a LET and LAMBDAs have contents of their own. A definition that `Quick` hasn't been through has none, and then everybody goes through the nodes as before. So do assumptions and theorems.
 */
public final class Contents {
  /** The operators that are applied, each once: variables, constants, definitions, SANY's own, and parameters that are operators. */ public final SymbolNode[] symbols;
  /** All other parameters, each once. They only say something to `tlc2.tool.impl.Levels`: for TLC, `CHOOSE x : x = 1` isn't constant if the specification has a variable with the name x, wherever that is. */ public final SymbolNode[] names;
  /** The operators that go along as arguments. */ public final SymbolNode[] operators;
  /** The LETs whose definitions have contents of their own. */ public final LetInNode[] lets;
  /** The numbers, strings and pieces of plain data, until they have their values, see `SpecProcessor.processConstants`. */ private SemanticNode[] plain;
  /** For which tool they have them. */ private int tool = -1; private final int turn = now;
  Contents(final SymbolNode[] s, final SymbolNode[] n, final SymbolNode[] o, final LetInNode[] l, final SemanticNode[] p) { symbols = s; names = n; operators = o; lets = l; plain = p; }

  /** Numbers, strings and pieces that have no value for this tool yet; null if they have been forgotten. */
  public SemanticNode[] plain() { return plain; }
  /** From now on they have. */
  public void value(final int t) { tool = t; plain = null; }
  /** Whether they have for this tool. */
  public boolean valued(final int t) { return tool == t; }

  /** An application has got another operator since. TLC does that for a definition that the configuration replaces by one that uses it, and the debugger for its expressions. Then nobody knows which definition it stands in. */
  private static volatile int now; static void changed() { now++; }
  /** Null if they don't count any more. */
  Contents current() { return turn == now ? this : null; }
}
