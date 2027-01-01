// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
package tla2sany.semantic;

import java.util.HashSet;

import java.util.function.BiPredicate;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import tla2sany.st.TreeNode;
import util.UniqueString;

/**
 * Abstract class extended by classes that represent the meaning of an
 * identifier, including generalized IDs.
 *
 * Extended by OpDefOrDeclNode (and its subclasses OpDefNode, OpDeclNode),
 * FormalParamNode, and ModuleNode
 */

/***************************************************************************
* Also extended by NewSymbNode and ThmOrAssumpDefNode.                     *
***************************************************************************/

/***************************************************************************
* An object of superclass SymbolNode seems to represent something that     *
* defines or declares a symbol, and hence might appear in a SymbolTable.   *
* The constructors for these objects take a SymbolTable st as an argument  *
* and, if st is non-null, call st.addSymbol to put the symbol in the       *
* SymbolTable st.                                                          *
***************************************************************************/
public abstract class SymbolNode extends LevelNode {

  protected final UniqueString name;    // the name of this symbol

  /**
   * sTLA+: whether a context of TLC has ever had a value for this symbol. TLC looks for the name of each operator in the context before it takes its definition, and most of them are in none. It is set before the context is there, and never taken back, so whoever has the context sees it.
   */
  public boolean bound;
  /** sTLA+: the expressions of which `tlc2.tool.impl.Forms` has found out something that only holds as long as no context has this name. */
  private java.util.ArrayList<tlc2.tool.impl.Expr> counting;
  /**
   * sTLA+: a context has it from now on. If somebody has counted on the opposite, all expressions are looked at again: what is known about one of them also goes into those that it is a part of. Whoever is working out one of them at this moment has a context without the name, so what they know still holds for them, and nobody changes it (`Expr.again`).
   * That is rare: what an instance puts something in place of is `bound` as soon as the parser has read the instance (`Subst`), and the names of arguments, loops and LETs before anybody looks at an expression with them. A definition that gets a value for a POSTCONDITION is what's left.
   */
  public final void bind() { synchronized (SymbolNode.class) { bound = true; if (counting != null) { counting = null; tlc2.tool.impl.Expr.again(); } } }
  /** sTLA+: whether no context has had it. If so, `e` is told as soon as that changes. Whoever asks holds the lock of `SymbolNode` until `e` has its form: else `bind` could come in between. */
  public final boolean unbound(final tlc2.tool.impl.Expr e) { if (bound) return false; if (counting == null) counting = new java.util.ArrayList<>(); counting.add(e); return true; }
  /** sTLA+: all who counted on something about this name have to look again. */
  public final void again() { synchronized (SymbolNode.class) { if (counting != null) for (final tlc2.tool.impl.Expr e : counting) e.renew(); counting = null; } }
  /** sTLA+: it has a value from now on. */
  public final void valued() { synchronized (SymbolNode.class) { this.stands = null; this.again(); } }
  /** sTLA+: 1 if this is a definition of a module that needs no name of whoever uses it. See `Tool.scope`. */
  public byte closed;
  /** sTLA+: whether a name of a LET in this module is declared RECURSIVE and has no arguments. The parser has a list of all these declarations, wherever they stand, also in a LAMBDA. */
  public static boolean odd(ModuleNode m) { for (OpDefNode d : m.recursiveDecls) if (d.letInLevel > 0 && d.getArity() == 0) return true; return false; }
  /** sTLA+: whether calls of it are worked out where they stand: 1 no, 2 yes, 0 as long as nobody has asked. See `tlc2.tool.impl.Small`. */
  public byte small;
  /** sTLA+: which of the operators in Java that the evaluator works out itself this is, or 0. See `tlc2.tool.impl.Operators`. */
  public byte java;
  /** sTLA+: the number of the built-in operator with this name, -1 if there is none, 0 if nobody has asked yet. See `tlc2.tool.impl.Calls`. */
  public int code;
  /** sTLA+: what TLC finds for this name where no context has it: the symbol itself, another definition, or a value. Null if nobody has asked yet. See `tlc2.tool.impl.Calls`. */
  public Object stands;
  /** sTLA+: for a definition of a module: whether nothing that it comes to asks for a value in another state. For a name of a LET: whether that holds for all definitions that it stands in. See `tlc2.tool.impl.Stirs`. */
  public boolean still;
  /** sTLA+: for a definition of a module: whether all constants that it comes to are listed and sorted with all of their parts, nothing in it is a set that is worked out when somebody asks, and nobody can notice whether it is worked out once more. `asked`: 0 as long as nobody has asked whether its last answers can be kept, -1 if not, else its number. See `tlc2.tool.impl.Answers`. */
  public boolean solid; public int asked;
  /** sTLA+: only while `Stirs` works: which definition this is. */
  public int number;
  /** sTLA+: the last definition that has it among its `Contents`. */
  int there;
  /** sTLA+: the arguments that the body asks for before anything else, see `tlc2.tool.impl.Calls`. Null if nobody has looked yet. `names`: the first name of a LET has the same for all names of the LET. */
  public volatile int[] first, names;
  /** sTLA+: the set with this symbol alone, which each use of its name has. */
  private Params alone; final Params alone() { if (alone == null) alone = Params.of(this); return alone; }
  /** sTLA+: for a parameter of a definition: how many parameters are around it, those of the definitions that it stands in included. -1 for all other names. */
  int bit = -1;
  /** sTLA+: what each use of this definition brings in. */
  private Shut params, all; private SetOfLevelConstraints cons, consShut;
  final Params params(final HashSet<SymbolNode> s) { if (s.isEmpty()) return Params.NONE; if (params == null) params = new Shut(); return params.of(s); }
  final Params all(final HashSet<SymbolNode> s) { if (s.isEmpty()) return Params.NONE; if (all == null) all = new Shut(); return all.of(s); }
  final SetOfLevelConstraints cons(final SetOfLevelConstraints s) { if (s.shut() || s.isEmpty()) return SetOfLevelConstraints.of(s); if (cons != s || consShut.size() != s.size()) { cons = s; consShut = SetOfLevelConstraints.of(s); } return consShut; }

  protected SymbolNode(int kind, TreeNode stn, UniqueString name) {
    super(kind, stn);
    this.name = name;
  }

  /**
   * This method returns the UniqueString for the printable name of
   * the symbol being declared or defined. For example, if this node
   * is an operator definition:
   *
   *   Foo(a, b) == a*b
   *
   * getName() is the UniqueString for "Foo".
   */
  public final UniqueString getName() { return this.name; }

  /* Returns the arity of the operator named by the symbol.  */
  public abstract int getArity();

  /**
   * Returns true iff the symbol is local to its module; does not
   * apply to FormalParamNodes or ModuleNodes.
   */
  public abstract boolean isLocal();

  /**
   * Returns true iff the OpApplNode test has the proper types of
   * arguments for the operator as declared in module mn.
   */
  public abstract boolean match(OpApplNode test, ModuleNode mn, Errors errors) throws AbortException ;

  public final boolean occur(SymbolNode[] params) {
    for (int i = 0; i < params.length; i++) {
      if (this == params[i]) return true;
    }
    return false;
  }

  public final boolean isParam() {
    return (this instanceof OpDeclNode ||
	    this instanceof FormalParamNode);
  }
  
  public String getSignature() {
	  return getName().toString();
  }

  /**
   * Returns true iff this node and otherNode are both OpDefOrDeclNode objects or
   * both ThmOrAssumpDefNode objects and have the same originallyDefinedInModule
   * field.  Added by LL on 31 Oct 2012.
   *
   * Corrected by LL on 1 Nov 2012 by (a) using the originallyDefinedInModule for
   * the source definitions (returned by getSource()), and by adding requirement
   * that their module of origin has no parameters.
   *
   * This method is used to check that two instantiations of a definition
   * are the same.  They may not be if the two instantiations of their module have different
   * substitutions for parameters.  To check that the substitutions are the same
   * would be difficult, so we require that the module has no parameters.  This covers
   * the common case when the definitions come from a standard module.
   *
   * @param otherNode
   * @return
   */
  public final boolean sameOriginallyDefinedInModule(SymbolNode otherNode) {
      if (this.getClass() == otherNode.getClass()) {
          ModuleNode thisModule = null ;
          if (this instanceof OpDefNode) {
              OpDefNode thisSrc = ((OpDefNode) this).getSource() ;
              if (thisSrc != ((OpDefNode) otherNode).getSource()) {
                  return false;
              }
              thisModule  = ((OpDefNode) thisSrc).getOriginallyDefinedInModuleNode();
          }
          else if (this instanceof ThmOrAssumpDefNode) {
              ThmOrAssumpDefNode thisSrc = ((ThmOrAssumpDefNode) this).getSource() ;
              if (thisSrc != ((ThmOrAssumpDefNode) otherNode).getSource()) {
                  return false;
              }
              thisModule  = ((ThmOrAssumpDefNode) thisSrc).getOriginallyDefinedInModuleNode();
          }
          else {
              return false;
          }

          return   (thisModule == null)
                || (   (thisModule.getConstantDecls().length == 0)
                    && (thisModule.getVariableDecls().length == 0)) ;
      }
      return false ; // The compiler doesn't realize this is unreachable.
  }


  /** TL
   * Symbol nodes are exported using their names only. Within a context element,
   * we want to expand their whole definitions and are using this method
   * we need to add location and level information here.
   */
  public Element exportDefinition(Document doc, tla2sany.xml.SymbolContext context, BiPredicate<SemanticNode, SemanticNode> filter) {
    if (!context.isTop_level_entry())
      throw new IllegalArgumentException("Exporting definition "+getName()+" ref "+getNodeRef()+" twice!");
    context.resetTop_level_entry();
    try {
      Element e = getSymbolElement(doc, context, filter);
      // level
      try {
        Element l = appendText(doc,"level",Integer.toString(getLevel()));
        e.insertBefore(l,e.getFirstChild());
      } catch (RuntimeException ee) {
        // not sure it is legal for a LevelNode not to have level, debug it!
      }
      //location
      try {
        Element loc = getLocationElement(doc);
        e.insertBefore(loc,e.getFirstChild());
      } catch (RuntimeException ee) {
        // do nothing if no location
      }
      return e;
    } catch (RuntimeException ee) {
      System.err.println("failed for node.toString(): " + toString() + "\n with error ");
      ee.printStackTrace();
      throw ee;
    }
  }

  protected abstract Element getSymbolElement(Document doc, tla2sany.xml.SymbolContext context, BiPredicate<SemanticNode, SemanticNode> filter);
  protected abstract String getNodeRef();

  /** TL
   * we also override getLevelElement as it should never be called
   */
  protected Element getLevelElement(Document doc, tla2sany.xml.SymbolContext context, BiPredicate<SemanticNode, SemanticNode> filter) {
    throw new UnsupportedOperationException("implementation Error: A symbol node may not be called for its level element.");
  }

  /** TL
   * We override export in order not to export location and level.
   * We only export names.
   */
  public Element export(Document doc, tla2sany.xml.SymbolContext context, BiPredicate<SemanticNode, SemanticNode> filter) {
    // first add symbol to context
    context.put(this, doc, filter);
    Element e = doc.createElement(getNodeRef());
    e.appendChild(appendText(doc,"UID",Integer.toString(myUID)));
    return e;
  }
}
