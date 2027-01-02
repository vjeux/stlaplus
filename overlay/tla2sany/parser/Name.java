package tla2sany.parser;

import util.UniqueString;

/**
 * sTLA+: a name, an operator or a number in one node. SANY makes three for the `x` in `x + 1`: one for the token, one for what could stand in front of it (`I!J!`), which is nearly always empty, and one around both. It makes three for the `+`, too, and two for the `1`. That was every third node
 * of a large specification, and hardly anybody ever asks for the inner ones: the Generator wants to know how it is called. So this is only the outer one, and whoever asks for its heirs gets the same nodes as always: they are made then ({@link #heirsNow}), as with {@link Plain}.
 *
 * The name gets its number when the parser makes this node, which is when it would have made the one for the token. A token with a comment in front of it gets all nodes at once, because the comment belongs to the inner one.
 */
public final class Name extends SyntaxTreeNode {
  /** How it is called: the image of the token. */
  public final UniqueString name;
  private volatile SyntaxTreeNode[] heirs;

  private Name(final UniqueString module, final int kind, final UniqueString name, final Token t) { super(module, kind, name, t); this.name = name; }

  /** The node for `t`. `kind`: what SANY calls the one around it. */
  static SyntaxTreeNode of(final UniqueString module, final int kind, final Token t) {
    if (t.specialToken == null) return new Name(module, kind, t.unique(), t);
    return new SyntaxTreeNode(module, kind, around(module, kind, new SyntaxTreeNode(module, inner(kind), t)));
  }

  /** The kind of the node for the token. */
  private static int inner(final int kind) {
    switch (kind) {
      case N_GeneralId: return TLAplusParserConstants.IDENTIFIER; case N_Number: return TLAplusParserConstants.NUMBER_LITERAL;
      case N_GenInfixOp: return N_InfixOp; case N_GenPrefixOp: return N_PrefixOp; case N_GenPostfixOp: return N_PostfixOp; default: throw new IllegalArgumentException("kind " + kind);
    }
  }
  /** The heirs, with this node for the token. In front of an operator SANY's prefix has no list of heirs, in front of a name it has an empty one. */
  private static SyntaxTreeNode[] around(final UniqueString module, final int kind, final SyntaxTreeNode t) {
    return kind == N_Number ? new SyntaxTreeNode[] {t} : new SyntaxTreeNode[] {new SyntaxTreeNode(module, N_IdPrefix, kind == N_GeneralId ? new SyntaxTreeNode[0] : null), t};
  }

  @Override SyntaxTreeNode[] heirsNow() {
    SyntaxTreeNode[] h = heirs;
    if (h == null) synchronized (this) { h = heirs; if (h == null) { h = around(getFN(), getKind(), new SyntaxTreeNode(inner(getKind()), name, this)); mine(h); heirs = h; } }
    return h;
  }
}
