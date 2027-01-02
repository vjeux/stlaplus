// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Last modified on Mon 30 Apr 2007 at 15:30:03 PST by lamport
//      modified on Fri Feb 16 14:26:21 PST 2001 by yuanyu

package tlc2.util;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Function;

import tla2sany.semantic.SymbolNode;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.Value;
import util.UniqueString;

// Context is used two times:
// 1) To determine the level boundedness of the expression appearing in the spec
//    (see Tool#getLevelBounds*). This is done once as part of parsing.
// 2) To store the variable/name binding at each scope during state exploration.
//    The hierarchy of levels/scopes is represented as a chain of context instances 
//    (link-list or associative list). The Empty context is the outer most scope 
//    (first level).
// 1) is not relevant performance-wise, but 2) has - provided non-trivial level -
// a significant performance impact because of excessive lookups. What makes
// optimizations difficult, is the fact that the context chain is recreated each
// time a state is generated, as part of the next state relation. An optimization
// thus has to ensure that it doesn't trade fast - ideally constant - lookups for
// an equally expensive creation complexity.
//
// The contrived spec at the bottom exhibits this problem. Increasing the level,
// the number of lookups go through the roof.
public final class Context implements Iterator<Context> {
	/**
	 * A link list of name and value pairs. When adding <name, value> to the
	 * context, we assume that name != null.
	 */

	private final SymbolNode name;
	private final Object value;
	/** sTLA+: the value, if it is there already and no operator; else null. So whoever looks for it doesn't have to look at the object itself, which lies somewhere else in the memory. */
	private Value now;
	private final Context next;
	/**
	 * sTLA+: one bit for the name of this context and of all behind it. If the bit of a name is not set, it is in none of them, and nobody has to walk through the
	 * chain. TLC does that for each use of an operator, and in a deep recursion the chain is long. The last three bits say something else, see `isOpen`, `isMixed` and `isCut`: there are very many of these objects, so each of them is small.
	 */
	private final int names;
	private static final int CUT = 1 << 29, OPEN = 1 << 30, MIXED = 1 << 31;
	private static int bit(final SymbolNode name) { if (name == null) return 0; final int k = name.getUid() & 31; return 1 << (k < 29 ? k : k - 8); }

	public final static Context Empty = new Context(null, null, null);
	
	private final static Context BaseBranch = new Context(null, null, Empty);
	
	/**
	 * sTLA+: whether a definition of a module could find a name here that it uses: a constant or a variable that an instance puts something in place of, or a definition that has got a value. The names of arguments, of quantifiers and of LET stand in no definition of a module but their own.
	 */
	public final boolean isOpen() { return (names & OPEN) != 0; }
	/** sTLA+: whether one of these is something else than a constant or a variable. */
	public final boolean isMixed() { return (names & MIXED) != 0; }
	/**
	 * sTLA+: whether this is inside of an ENABLED, and an instance around that puts something in place of a variable. Then the variable has two meanings here: for whoever asks with a prime it is the one of the module, for all others what the instance has put in its place (`lookup` with `cutoff`). An operator that Java asks, such as a LAMBDA, does so without a prime even
	 * where everything around it has one. So an argument has two values, and nobody may have worked it out for all who ask: TLC puts it off, and works it out again for somebody who asks in another way.
	 */
	public final boolean isCut() { return (names & CUT) != 0; }
	/** sTLA+: what a definition of a module sees instead of the names of whoever uses it. It is not empty, because TLCEval keeps what it has worked out where there is no name at all. */
	private static Context shut;
	public final Context shut() {
		if (isDeepEmpty()) return this;
		Context c = shut; if (c == null) shut = c = Empty.let(tlc2.tool.ToolGlobals.EXCEPT_AT, tlc2.value.impl.IntValue.ValOne); return c; // no such definition has an @ outside of its own EXCEPT
	}

	/**
	 * sTLA+: the same if one of the names is open: all that a definition can see stays, as in TLC, and the arguments, quantifiers and tuples in front of it go. Nobody looks for these in another definition than their own. Stopping early is always right, so only the plain ones are left out.
	 */
	public final Context seen() { Context c = this; while (c.name instanceof tla2sany.semantic.FormalParamNode) c = c.next; return c; }

	private Context(SymbolNode name, Object value, final Context next) {
		this(name, value, next, !(name == null || name instanceof tla2sany.semantic.FormalParamNode));
	}
	private Context(SymbolNode name, Object value, final Context next, final boolean opens) {
		this.name = name;
		this.value = value; this.now = plain(value);
		this.next = next;
		this.names = (next == null ? 0 : next.names) | bit(name) | (opens ? name instanceof tla2sany.semantic.OpDeclNode ? OPEN : OPEN | MIXED : 0);
		if (name != null && !name.bound) name.bind();
	}

	// This method is only called within the context of the ENABLED (temporal)
	// operator. A branching context is specially handled during lookup below
	// if cutoff is true.
	public static Context branch(Context base) {
		if (base == Empty) {
			// Avoid new instance if the next context in the chain is the Empty
			// one (Branch -> Empty).
			return BaseBranch;
		}
		if (base.isOpen()) for (Context c = base; c != null && c != Empty; c = c.next) if (c.name != null && c.name.getKind() == tla2sany.semantic.ASTConstants.VariableDeclKind) return new Context(null, null, null, base, base.names | CUT); // sTLA+: see `isCut`
		return new Context(null, null, base);
	}

	public final Context cons(SymbolNode name, Object value) {
		return new Context(name, value, this);
	}

	/**
	 * sTLA+: somebody has worked out what the name stands for: `lazy` has its value now. From now on `near` has it, too. It is the same for everybody who asks: TLC would only work it out once more for somebody who asks in ENABLED or with a prime, in the same states, and in a specification that can't notice that nobody does so. With several workers another one can
	 * have the same link. It sees the value or not, and both are right.
	 */
	public final void settle(final Object n, final Object lazy, final Value v) { Context c = this; for (int left = 16; c.name != n; left--) { c = c.next; if (c == null || left == 0) return; } if (c.value == lazy) c.now = v; }
	/** sTLA+: the value of this very name if it is one of the last sixteen here and is there already, else null. Nearly all are, and then nobody has to look at the name itself. Two of three are one of the last two: these stand in whoever asks, and nothing else does, so the evaluator stays small enough for the processor to have all of it at hand. */
	public final Value near(final Object n) { if (this.name == n) return this.now; final Context c = this.next; return c == null ? null : c.name == n ? c.now : c.farther(n); }
	private Value farther(final Object n) {
		Context c = this.next; if (c == null) return null; for (int left = 14; c.name != n; left--) { c = c.next; if (c == null || left == 0) return null; } return c.now;
	}
	private static Value plain(final Object v) { return v instanceof Value && !(v instanceof tlc2.value.impl.LazyValue) && !(v instanceof tlc2.value.impl.OpValue) ? (Value) v : null; }

	/**
	 * sTLA+: `let` for an argument of a definition that sees nothing but its own names, on top of `shut` or of its other arguments. None of these is open or mixed, and there are so few that whoever looks for something else may walk through them. The name has to be known as `bound` already.
	 */
	public final Context arg(final SymbolNode name, final Object value) { return new Context(name, value, plain(value), this, ALL); }
	private static final int ALL = ~(CUT | OPEN | MIXED);
	/** sTLA+: the first argument of such a definition. With at least one of them, the chain is never empty (see `shut`), so nothing has to stand behind it. */
	public static Context first(final SymbolNode name, final Object value) { return new Context(name, value, plain(value), Empty, ALL); }
	/** sTLA+: the same for the name of a LET or of a loop, or for the @ of an EXCEPT: it can stand on top of any other name. It has to be known as `bound`, too. */
	public final Context with(final SymbolNode name, final Object value) { final int n = this.names; return new Context(name, value, plain(value), this, (n & ALL) == ALL ? n : n | bit(name)); }
	private Context(final SymbolNode name, final Object value, final Value now, final Context next, final int names) { this.name = name; this.value = value; this.now = now; this.next = next; this.names = names; }
	/** sTLA+: the same three for a value that is there already, as whoever has just worked it out knows. */
	public final Context arg(final SymbolNode name, final Value value) { return new Context(name, value, value, this, ALL); }
	public static Context first(final SymbolNode name, final Value value) { return new Context(name, value, value, Empty, ALL); }
	public final Context with(final SymbolNode name, final Value value) { final int n = this.names; return new Context(name, value, value, this, (n & ALL) == ALL ? n : n | bit(name)); }

	/**
	 * sTLA+: `cons` for somebody who only wants to know of which level an expression is, see `SymbolNodeValueLookupProvider.getLevelBoundAsWritten`. TLC marks the definitions that it is in the middle of like that, with a value that means nothing. Nobody ever evaluates anything with such a chain, so its names don't count as names that a context has had
	 * (`SymbolNode.bound`): else no definition that an instance has would be called on a short way.
	 */
	public final Context mark(final SymbolNode name, final Object value) { return new Context(name, value, plain(value), this, ANY); }
	/** All bits: every name can be in there, also one that isn't `bound`. */
	private static final int ANY = -1;

	/** sTLA+: `lookup` for the operators that a definition gets as arguments: these are no values, and they are nearly always among the last names. */
	public final Object found(final SymbolNode n) { Context c = this; for (int left = 12; left > 0 && c != null; left--, c = c.next) if (c.name == n) return c.value; return this.lookup(n); }

	/** sTLA+: the same for a name of a LET, or for the @ of an EXCEPT. */
	public final Context let(SymbolNode name, Object value) {
		return new Context(name, value, this, false);
	}

	/**
	 * This method returns the value for the name var. It returns null if this
	 * context does not contain var.
	 */
	public final Object lookup(SymbolNode var) {
		if (var == null || (names & bit(var)) == 0 || !var.bound && names != ANY) return null; // sTLA+: a branch has no name and no value
		Context cur = this;
		// Follow the linked list of Contexts (chain) starting at this context
		// until a Context has been reached whose name (SymbolNode) is identical
		// to the searched for var. Stop if the Empty context (the base of all
		// Context "chains") has been reached.
		while (cur != Empty) {
			// Check identity of value if match (this is slightly simpler
			// compared to the second lookup method. Here we can ignore the else
			// if branch since there is no cutoff.
			if (var == cur.name) {
				return cur.value;
			}
			cur = cur.next;
		}
		return null; // On Empty Context (end of chain), return null value
	}
	
	public final Object lookup(final Function<SymbolNode, Boolean> f) {
		Context cur = this;
		while (cur != Empty) {
			if (f.apply(cur.name)) {
				return cur.value;
			}
			cur = cur.next;
		}
		return null;
	}

	public final SymbolNode lookupName(final Function<SymbolNode, Boolean> f) {
		Context cur = this;
		while (cur != Empty) {
			if (f.apply(cur.name)) {
				return cur.name;
			}
			cur = cur.next;
		}
		return null;
	}

	/**
	 * @param var
	 *            The SymbolNode to lookup
	 * @param cutoff
	 *            Iff true, lookup stops at a branching Context. Follows
	 *            complete chain if false.
	 * @return value associated with the {@link SymbolNode} var or null if var
	 *         could not be found in the search along the Context "chain"
	 */
	public final Object lookup(final SymbolNode var, final boolean cutoff) {
		if (var == null || (names & bit(var)) == 0 || !var.bound && names != ANY) return null; // sTLA+: the same
		Context cur = this;
		// Follow the linked list of Contexts (chain) starting at this context until a Context has been
		// reached whose name (SymbolNode) is identical to the searched for var. Stop if the Context's
		// name is null, which is the case for a branching Context (see branch(..)
		// above) or the Empty context (the base of all Context "chains") has been reached.
		while (cur != Empty) {
			// Check identity of value if not empty or branching
			if (cur.name != null) {
				if (var == cur.name) {
					return cur.value;
				}
			} else if (cutoff == true) {
				// reached a branching context (value is null)
				assert cur.value == null;
				return null;
			}
			cur = cur.next;
		}
		return null; // On Empty Context (end of chain), return null value
	}

	public final Map<UniqueString, Value> toMap() {
		if (this.name == null) {
			if (this == Empty) {
				return new HashMap<>();
			}
			return this.next.toMap();
		}
		final Map<UniqueString, Value> res = new HashMap<>();
		res.put(this.name.getName(),
				this.value instanceof Value ? (Value) this.value : new StringValue(this.value.toString()));

		Context cur;
		for (cur = this.next; cur.name != null; cur = cur.next) {
			res.put(cur.name.getName(),
					cur.value instanceof Value ? (Value) cur.value : new StringValue(cur.value.toString()));
		}
		res.putAll(cur.toMap());

		return res;
	}
	
	public final StringBuffer toString(StringBuffer sb) {
		if (this.name == null) {
			if (this == Empty) {
				return sb;
			}
			return this.next.toString(sb);
		}
		sb.append(this.name.getName());
		sb.append("->");
		sb.append(this.value);
		Context cur;
		for (cur = this.next; cur.name != null; cur = cur.next) {
			sb.append(", ");
			sb.append(cur.name.getName());
			sb.append("->");
			sb.append(cur.value);
		}
		cur.toString(sb);
		return sb;
	}

	public final String toString() {
		StringBuffer sb = new StringBuffer("[");
		sb = this.toString(sb);
		sb.append("]");
		return sb.toString();
	}

	@Override
	public boolean hasNext() {
		return this.next != null;
	}

	@Override
	public Context next() {
		return this.next;
	}

	/** sTLA+: the value of its name if it is there already, else null: nobody has worked it out yet, or it stands for an operator. */
	public final Value there() { return this.now; }

	public final SymbolNode getName() {
		return name;
	}

	public final Object getValue() {
		return value;
	}
	
	public final boolean isEmpty() {
		return this == Empty;
	}

	public final boolean isDeepEmpty() {
		if (this.isEmpty() || this == BaseBranch) {
			return true;
		}
		return false;
	}

	public final int depth() {
		int depth = 1;
		Context child = next();
		while (child.hasNext()) {
			depth++;
			child = child.next();
		}
		return depth;
	}

	public Context deepCopy() {
		if (this == Empty) {
			return this;
		}
		return new Context(this.name, this.value, this.next.deepCopy());
	}
}
/*
----------------------------- MODULE Scoping -----------------------------
EXTENDS Naturals
CONSTANT Limit
VARIABLE var

A(a) == TRUE
B(b) == A(b)
C(c) == B(c)
D(d) == C(d)
E(e) == D(e)
F(f) == E(f)
G(g) == F(g)
H(h) == G(h)
I(i) == H(i)
J(j) == I(j)
K(k) == J(k)
L(l) == K(l)
M(m) == L(m)
N(n) == M(n) 
O(o) == N(o)
P(p) == O(p)
Q(q) == P(q)
R(r) == Q(r) 
S(s) == R(s)
T(t) == S(t)
U(u) == T(u)
V(v) == U(v)
W(w) == V(w)
X(x) == W(x)
Y(y) == X(y)
Z(z) == U(z)

Next == /\ var' = var + 1
        /\ var < 1
        /\ Z(1)

Spec == var=0 /\ [][Next]_<<var>>
=============================================================================
*/
