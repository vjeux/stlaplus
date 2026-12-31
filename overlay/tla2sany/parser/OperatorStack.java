// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
package tla2sany.parser;

import java.util.Arrays;
import util.UniqueString;

/***************************************************************************
* An OperatorStack object is a stack of stacks of OSelement objects.       *
***************************************************************************/

public class OperatorStack implements tla2sany.st.SyntaxTreeConstants {

  // sTLA+: each expression has a stack of its own, and only the last one is used. So they all stand one after the other in two arrays, one with the nodes and one with the operators, which are null for an expression. That was a vector of vectors
  // of objects, one for each element.
  private SyntaxTreeNode[] nodes = new SyntaxTreeNode[64];
  private Operator[] ops = new Operator[64];
  /** Where the last stack begins, and how many elements it has. */
  private int from, size;
  /** Where those before it begin, and how many stacks there are. */
  private int[] starts = new int[32];
  private int depth;

  private ParseErrors PErrors;

  private Operator fcnOp;
    /***********************************************************************
    * This is a constant set when the OperatorStack object is created to   *
    * the operator entry for "[", which apparently is a dummy operator     *
    * representing function application.                                   *
    ***********************************************************************/
    
  public OperatorStack( ParseErrors pe ) {
    PErrors = pe;
    fcnOp = Operators.getOperator( UniqueString.uniqueStringOf("[") ); }

  /** Checked as in the vector that was here: an element that isn't there is an ArrayIndexOutOfBoundsException without a text. */
  private int at(int i) { if (i < 0 || i >= size) throw new ArrayIndexOutOfBoundsException(); return from + i; }
  private SyntaxTreeNode node(int i) { return nodes[at(i)]; }
  private Operator op(int i) { return ops[at(i)]; }
  private boolean isOp(int i) { return op(i) != null; }
  private void push(SyntaxTreeNode n, Operator o) {
    int k = from + size;
    if (k == nodes.length) { nodes = Arrays.copyOf(nodes, 2 * k); ops = Arrays.copyOf(ops, 2 * k); }
    nodes[k] = n;
    ops[k] = o;
    size++;
  }
  private void set(int i, SyntaxTreeNode n) { nodes[at(i)] = n; ops[at(i)] = null; }
  /** Takes away the elements from `i` on, up to the last but one: the last one is behind the others then. */
  private void remove(int i) {
    nodes[at(i)] = nodes[from + size - 1];
    ops[at(i)] = ops[from + size - 1];
    size = i + 1;
  }
  /** Only for the texts of errors. */
  private OSelement element(int i) { return new OSelement(node(i), op(i)); }

  public final void newStack() {
    /***********************************************************************
    * Adds an empty stack to the top of the OperatorStack.                 *
    ***********************************************************************/
    if (depth == starts.length) starts = Arrays.copyOf(starts, 2 * depth);
    starts[depth++] = from;
    from += size;
    size = 0;
  }

  public final void popStack() {
    /***********************************************************************
    * Removes the element at the top of the operator stack.                *
    ***********************************************************************/
    // The one below ends where this one begins.
    int below = starts[--depth];
    size = from - below;
    from = below;
  }

//
  public final boolean empty() {
    return size == 0;
  }

  public final int size() {
    return size;
  }

/*
  We use the prec and succ relations, as described in the formal specs of the grammar.
  Their definition is embedded in the Operator class.
  One way to look at prec and succ is in term of their effect on the stack:
  if left \prec right, then shift; if left \succ right, then reduce.
                            ^^^^^
What do left and right mean?????? What does shift mean????????
  There are caveats in the case of prefix or postfix operators.
*/

// returns true if the top of the stack holds a prefix or infix op
// used to distinguish [] from [] - or vice versa ?
// also used to distinguish junction from \/ or /\
  final public boolean preInEmptyTop() {
    /***********************************************************************
    * Returns true iff OperatorStack is empty, the stack at the top of     *
    * OperatorStack is empty, or OSElement at the top of the stack at the  *
    * top of OperatorStack is that of a prefix or infix operator.          *
    ***********************************************************************/
    if (size == 0) // empty or holding nothing - lookahead compliant
      return true;
    else {
      Operator op  = op(size - 1);
      if (op != null)
        return op.isPrefix() || op.isInfix();
      else
        return false;
    }
  }

  final private void reduceInfix( Operator op ) {
    /***********************************************************************
    * IF Len(CurrentTop) < 4                                               *
    *   THEN do nothing.                                                   *
    *   ELSE Suppose CurrentTop = <<head, op1, op2, op3>> \o rest          *
    *        and LET rightOp  == op1.node                                  *
    *                opNode   == op2.node                                  *
    *                leftNode == op3.node                                  *
    *        Set CurrentTop to <<head, OSelement(lSTN)>> \o rest, where    *
    *        lSTN = IF op represents an operator of type/kind N_Times      *
    *                 THEN IF leftOp is an operator of type/kind N_Times   *
    *                        THEN A node of type N_Times with heirs        *
    *                             leftOp.heirs \o <<opNode, rightNode>>    *
    *                        ELSE a node of type N_Times with heirs        *
    *                             <<leftOp, opNode, rightOp>>              *
    *                 ELSE a node of type N_InfixExpr with heirs           *
    *                      <<leftOp, opNode, rightOp>>                     *
    ***********************************************************************/
// System.err.println("infix reduction on " + op.toString() );
    int n = size-1;
//    SyntaxTreeNode localTN = new InfixExprNode();
    if (n>=3) {
      SyntaxTreeNode opNode  = node(n-2);
      SyntaxTreeNode leftOp  = node(n-3);
      SyntaxTreeNode rightOp = node(n-1);
      remove(n-2);
      SyntaxTreeNode lSTN;

      if (op.isNfix() && leftOp.isKind( N_Times ) ) {
        SyntaxTreeNode children[] = (SyntaxTreeNode[])leftOp.heirs();
        SyntaxTreeNode newC[] = new SyntaxTreeNode[ children.length + 2];
        System.arraycopy(children, 0, newC, 0, children.length);
        newC[ newC.length-2 ] = opNode;
        newC[ newC.length-1 ] = rightOp;
        lSTN = new SyntaxTreeNode( N_Times, newC );
      } else if (op.isNfix()) { // first \X encountered
        lSTN = new SyntaxTreeNode(N_Times, leftOp , opNode, rightOp );
      } else { // inFix
        lSTN = new SyntaxTreeNode(N_InfixExpr, leftOp , opNode, rightOp );
      }
      set(n-3, lSTN);
    }
  }

  final private void reducePrefix() {
    /***********************************************************************
    * IF Len(CurrentTop) < 3                                               *
    *   THEN do nothing                                                    *
    *   ELSE suppose CurrentTop = <<head, next, third>> \o rest            *
    *        LET opNode == third.node                                      *
    *        Set CurrentTop to <<head, OSelement(lSTN)>> \o rest, where    *
    *        lSTN is a node of kind N_PrefixExpr with heirs                *
    *             third, next.                                             *
    ***********************************************************************/
// Log.log(evalStackLog, "--- reduce prefix");
// System.out.print("prefix reduction ");
    int n = size-1;
//    SyntaxTreeNode localTN = new PrefixExprNode();
    if (n>=2) {
// System.out.println( op.getIdentifier() );
//      if ( op.isInfix() )
//        ((GenOpNode)opNode).register( op.getIdentifier() + ".", STable);
//      else
//        ((GenOpNode)opNode).register( op.getIdentifier(), STable);
        SyntaxTreeNode lSTN = new SyntaxTreeNode(N_PrefixExpr,
          node(n-2),
          node(n-1));
//      localTN.addChild( (CurrentTop.elementAt( n-2)).getNode() ) ;
//      localTN.addChild( (CurrentTop.elementAt( n-1)).getNode() ) ;
      remove(n-1);
      set(n-2, lSTN);
    }
  }

  final private void reducePostfix() {
    /***********************************************************************
    * IF Len(CurrentTop) < 3                                               *
    *   THEN do nothing                                                    *
    *   ELSE suppose CurrentTop = <<head, next, third>> \o rest            *
    *        LET op     == next.op                                         *
    *            opNode == next.node                                       *
    *        Set CurrentTop to <<head, OSelement(lSTN)>> \o rest, where    *
    *        lSTN = IF op = fcnOp                                          *
    *                 THEN a node of kind N_FcnAppl with heirs             *
    *                      third.node \o opNode.heirs                      *
    *                 ELSE a node of kind N_PostfixExpr with heirs         *
    *                      third.node, opNode.                             *
    ***********************************************************************/
// Log.log(evalStackLog, "--- reduce postfix");
// System.out.println("postfix reduction");
    int n = size-1;
    SyntaxTreeNode lSTN;
//    SyntaxTreeNode localTN = new PostfixExprNode();
    if (n>=2) {
      Operator op = op(n-1);
      SyntaxTreeNode opNode = node(n-1);
      if (op != fcnOp ) {
//      ((GenOpNode)opNode).register( op.getIdentifier(), STable);
        lSTN = new SyntaxTreeNode(N_PostfixExpr,
          node(n-2),
          opNode);
//      localTN.addChild( (CurrentTop.elementAt( n-2)).getNode() ) ;
//      localTN.addChild( opNode ) ;
      } else {
// System.out.println("postfix reduction : FcnOp");
        SyntaxTreeNode eSTN = node(n-2);
        lSTN = new SyntaxTreeNode( eSTN.getFN(), N_FcnAppl, eSTN, (SyntaxTreeNode[]) (opNode.heirs()) );
      }
      remove(n-1);
      set(n-2, lSTN);
    }
  }


// we follow case by case the definitions here.
// returns true if reduction succeeded, or was without effect.
  final public void reduceStack () throws ParseException {
    int n;
      /*********************************************************************
      * I presume java initializes n to 0                                  *
      *********************************************************************/
    Operator oR, oL;    // left and right operator
    Operator LastOp = null; // used to remember what we last reduced
    int a1, a2;

    do { // until (n != CurrentTop.size()-1);
      n = size-1; 
         // note !!! n is used as index, not size. XXX lousy identifier.
      oR = op( n );

      if ( oR == null ) break; /* break = return here */
// System.out.println("tm0 est " + oR.toString() + printStack() );
      if ( oR.isPostfix() ) {
        if ( n == 0 ) {
          throw new ParseException("\n  Encountered postfix op " + 
                                   oR.getIdentifier() + " in block " + 
                                   element( n ).getNode().getLocation().toString() + 
                                   " on empty stack");
        } else {
          if ( isOp( n-1 )) {
            oL = op( n-1 );
// System.out.println("tm1 est " + oL.toString() );
            if ( oL.isInfix() || oL.isPrefix() ) {
              throw new ParseException("\n  Encountered postfix op " + 
                                       oR.getIdentifier() + " in block " + 
                                       element( n ).getNode().getLocation().toString() + 
                                       " following prefix or infix op " + 
                                       oL.getIdentifier() + ".");
            } else { // isPostfixOp - must reduce.
              reducePostfix();
            }
          } else { // tm1 is Expression - what's below ?
            if ( n > 1 ) {
              if ( isOp( n-2 ) ) { 
                oL = op( n-2 );
                if ( Operator.succ( oL, oR ) ) { // prefix or infix ?
                   if ( oL.isInfix() ) reduceInfix( oL ); else reducePrefix();
                } else if ( ! Operator.prec( oL, oR ) ) {
                  throw new ParseException(
                           "Precedence conflict between ops " + 
                           oL.getIdentifier() + " in block " + 
                           element( n ).getNode().getLocation().toString() + " and " 
                           + oR.getIdentifier() + ".");
		} else
		  break;
              } else {
                throw new ParseException(
                  "Expression at location " + 
                  element( n-2 ).getNode().getLocation().toString() +
                  " and expression at location " + 
                  element( n-1 ).getNode().getLocation().toString() +
                  " follow each other without any intervening operator.");
              }
            } else
              break; // nothing this time around.
          }
        }
      } else if ( oR.isPrefix() ) {
        if ( n == 0 ) break; // can't do anything yet
        else {
          if ( isOp( n-1 )) { // prefix, or infix
            oL = op( n-1 );
            if ( oL.isPostfix() ) {
              throw new ParseException(
                      "\n  Encountered prefix op " + oR.getIdentifier() + 
                      " in block " + element( n ).getNode().getLocation().toString() + 
                      " following postfix op " + oL.getIdentifier() + ".");
            } else // nothing to do
              break;
          } else { // can't be expression 
            throw new ParseException(
                          "\n  Encountered prefix op " + oR.getIdentifier() + 
                          " in block " + 
                          element( n ).getNode().getLocation().toString() + 
                          " following an expression.");
          }
        }
      } else { // oR.isInfix()
        if ( n == 0 ) {
            Operator mixR  = Operators.getMixfix( oR );
            if ( mixR == null )
              throw new ParseException(
                          "\n  Encountered infix op " + oR.getIdentifier() + 
                          " in block " + 
                          element( n ).getNode().getLocation().toString() + 
                          " on empty stack.");
            else
              break;
        } else {
// System.out.println("infix case: " + oR.getIdentifier());
          if ( isOp( n-1 )) {
            oL = op( n-1 );
            if ( oL.isInfix() || oL.isPrefix() ) { 
                    // new case for mixfix XXX this is not exhaustive.
              Operator mixR  = Operators.getMixfix( oR );
              if ( mixR == null ) { // is infix
                if (oR == Operator.VoidOperator() )
                  throw new ParseException(
                         "\n  Missing expression in block " + 
                         element( n-1 ).getNode().getLocation().toString() + 
                         " following prefix or infix op " + 
                         oL.getIdentifier() + ".");
                else
                  throw new ParseException(
                              "\n  Encountered infix op " + 
                              oR.getIdentifier() + " in block " + 
                              element( n-1 ).getNode().getLocation().toString() + 
                              " following prefix or infix op " + 
                              oL.getIdentifier() + ".");
              } else if (   Operator.succ( oL, mixR ) 
                         || ( oL == mixR && oL.assocLeft() ) ) {
// System.out.println("precedence pbm detected");
                throw new ParseException(
                            "\n  Precedence conflict between ops " + 
                            oL.getIdentifier() + " in block " + 
                            element( n-1 ).getNode().getLocation().toString() + 
                            " and " + mixR.getIdentifier() + ".");
              } // else, skip
            } else // no choice
              reducePostfix();
          } else { // tm1 is Expression - what's below ?
// System.out.println("tm1 is expression");
            if ( n > 1 ) {
// System.out.println("deep stack");
              if ( isOp( n-2 ) ) {
                oL = op( n-2 );
// System.out.println("tm2 is operator: " + oL.getIdentifier());
                Operator mixL = Operators.getMixfix( oL );
                if (  mixL != null && ((n==2) 
                    || 
                     isOp( n-3 ))) {
// System.out.println("identified prefix");
                  oL = mixL;
                } 
                if (  Operator.succ( oL, oR ) 
                    ||
                     ( oL == oR && oL.assocLeft() ) ) { 
                         // prefix or infix ?
// System.out.println("prefix or infix in succ oL, oR");
                   if      ( oL.isInfix() ) reduceInfix(oL);
                   else if ( oL.isPrefix() ) reducePrefix();
                   else {
                     if (   (element( n-2 ).getNode().getLocation().beginLine() < 
                                element( n-1 ).getNode().getLocation().beginLine() )
                         && (oR.getIdentifier() == 
                               UniqueString.uniqueStringOf("=") )) {
// System.out.println("Case 1");
                       throw new ParseException(
                              "\n  *** Hint *** You may have mistyped ==" + 
                              "\n  Illegal combination of operators " + 
                              oL.getIdentifier() + " in block " + 
                              element( n-2 ).getNode().getLocation().toString() + 
                              " and " + oR.getIdentifier() + ".");
		     } else if (oR == Operator.VoidOperator() ) {
// System.out.println("Case 2");
	               throw new ParseException(
                               "\n Error following expression at  " + 
                               element( n-2 ).getNode().getLocation().toString() + 
                               ", missing operator or separator.");
		     } else {
// System.out.println("Case 3");
                       throw new ParseException(
                              "\n  Illegal combination of operators " + 
                              oL.getIdentifier() + " in block " + 
                              element( n-2 ).getNode().getLocation().toString() + 
                              " and " + oR.getIdentifier() + ".");
		     }
                  }
                } else if (   !( Operator.prec( oL, oR ) 
                           || (oL==oR && oL.assocRight())) ) {
// System.out.println("prefix or infix in prec oL, oR+++ throwing exception");
                    throw new ParseException(
                            "\n  Precedence conflict between ops " + 
                            oL.getIdentifier() + " in block " + 
                            element( n-2 ).getNode().getLocation().toString() + 
                            " and " + oR.getIdentifier() + ".");
                } else {
// System.out.println("Case not handled");
                  break;
		}
              } else {
                throw new ParseException(
                        "Expression at location " + 
                        element( n-2 ).getNode().getLocation().toString() +
                        " and expression at location " + 
                        element( n-1 ).getNode().getLocation().toString() +
                        " follow each other without any " + 
                        "intervening operator.");
              }
            } else {
// System.out.println("Other case  not handled");
              break; // nothing this time around.
	    }
          }
        }
      }
    } while (n != size-1);
// System.out.println("exit at size: " + (CurrentTop.size()-1));
  }

  final public SyntaxTreeNode finalReduce() throws ParseException {

    int n=0;
    pushOnStack( null, Operator.VoidOperator() );
    reduceStack();
    if ( isWellReduced() )
      return node( 0 );
    else {
      StringBuffer msg = new StringBuffer("Couldn't properly parse expression");
      int l[];
      do {
//(CurrentTop.elementAt(n)).getNode().printTree(new java.io.PrintWriter(System.out));  n++;
        msg.append("-- incomplete expression at ");
        msg.append(element( n ).getNode().getLocation().toString() ) ;
        msg.append(".\n");
        n++;
      } while (n < size-1);
      PErrors.push( new ParseError( msg.toString(), "-- --" ));
      return null;
    }
  }

  public boolean isWellReduced () {
     return size == 2;
  }

  final public void pushOnStack( SyntaxTreeNode n, Operator o ) {
    /***********************************************************************
    * Apparently, the operator argument o is null if this is not an        *
    * in/pre/postfix operator.                                             *
    ***********************************************************************/
// System.out.print("pushing");
// if ( n != null )
// System.out.print( " " + n.getImage() );
// if ( o != null )
// System.out.print(" " + o.toString() );
// System.out.println();
    push( n, o );
//    System.out.println(printStack());
  }

  public SyntaxTreeNode bottomOfStack() {
    return node( 0 );
  }

  public final void reduceRecord( SyntaxTreeNode middle, SyntaxTreeNode right ) throws ParseException {
    int index;

    index = size-1;
    if (index < 0)
      throw new ParseException("\n    ``.'' has no left hand side at " + middle.getLocation().toString() + "." );

    if ( isOp( index ) ) {
      boolean ospelt = isOp( index - 1 );
      if ( op( index ).isPostfix() && !ospelt ) {
        push( null, null ); // humour reducePostfix
        reducePostfix();
        size--;             // fix humoring
        index = size-1;
      } else
        throw new ParseException("\n    ``.'' follows operator " + element( index ).getNode().getLocation().toString() + "." );
    } 
    SyntaxTreeNode left = node( index );
    set( index, new SyntaxTreeNode(N_RecordComponent, left, middle, right) );
}

  final public OSelement topOfStack() {
    /***********************************************************************
    * Returns the top element of the top stack, or null if that stack is   *
    * empty.                                                               *
    ***********************************************************************/
    if (size == 0) {return null;} ;
    return new OSelement( node( size - 1 ), op( size - 1 ) ) ;
   }

  final public void popCurrentTop() {
    /***********************************************************************
    * Removes the element currently at the top of the CurrentTop stack.    *
    * Must not be called unless CurrentTop has at least one element.       *
    ***********************************************************************/
    at( size - 1 ) ;
    size-- ;
   }
}
