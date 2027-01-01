/*******************************************************************************
 * Copyright (c) 2025 NVIDIA Corp. All rights reserved. 
 *
 * The MIT License (MIT)
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a copy 
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is furnished to do
 * so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software. 
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN
 * AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 *
 * Contributors:
 *   Markus Alexander Kuppe - initial API and implementation
 ******************************************************************************/
package tla2sany.linter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tla2sany.parser.Plain;
import tla2sany.semantic.ASTConstants;
import tla2sany.semantic.ErrorCode;
import tla2sany.semantic.Errors;
import tla2sany.semantic.ExprNode;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.ExternalModuleTable;
import tla2sany.semantic.FormalParamNode;
import tla2sany.semantic.ModuleNode;
import tla2sany.semantic.NumeralNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.StringNode;
import tla2sany.semantic.SymbolNode;
import util.UniqueString;

public class Linter {

	private static class Records {

		// Returns true if two records share the same DOMAIN.
		public static boolean sameDomain(final OpApplNode r1, final OpApplNode r2) {
			if (r1 == r2) {
				return true;
			}
			if (r1.getArgs().length != r2.getArgs().length) {
				return false;
			}
			OUTER: for (int i = 0; i < r1.getArgs().length; i++) {
				OpApplNode f1 = (OpApplNode) r1.getArgs()[i];
				StringNode s1 = (StringNode) f1.getArgs()[0];

				for (int j = 0; j < r2.getArgs().length; j++) {
					OpApplNode f2 = (OpApplNode) r2.getArgs()[j];
					StringNode s2 = (StringNode) f2.getArgs()[0];
					if (s1.getRep() == s2.getRep()) {
						continue OUTER;
					}
				}
				return false;
			}
			return true;
		}

		// sTLA+: the records by the names of their fields, and for each set of names whether one of them is built from declarations. TLC compares each record
		// that has the name of a definition in it with all others: 0.2 of 2.9 seconds for a specification with 32,000 records.
		private final Linter linter; private final List<OpApplNode> all; private Map<Names, List<OpApplNode>> same; private final Map<Names, Boolean> built = new HashMap<>();
		private boolean twice; // Whether a record has two fields with the same name. Then `sameDomain` can say yes for r1, r2 and no for r2, r1, so TLC's own loop answers. SANY never comes here with such a record: it is an error, and one that can't be suppressed.

		Records(final Linter linter, final List<OpApplNode> all) { this.linter = linter; this.all = all; }

		/** The names of a record's fields, sorted by their numbers: each name has one of its own. */
		private static final class Names {
			final int[] l; final int hash;
			Names(final int[] l) { this.l = l; int h = 0; for (int i : l) { h = h * 31 + i; } hash = h; }
			@Override public int hashCode() { return hash; }
			@Override public boolean equals(final Object o) { return o instanceof Names && Arrays.equals(l, ((Names) o).l); }
		}
		private static Names names(final OpApplNode r) {
			final ExprOrOpArgNode[] a = r.getArgs(); final int[] l = new int[a.length];
			for (int i = 0; i < l.length; i++) { l[i] = ((StringNode) ((OpApplNode) a[i]).getArgs()[0]).getRep().getTok(); }
			if (l.length > 1) { Arrays.sort(l); }
			for (int i = 1; i < l.length; i++) { if (l[i - 1] == l[i]) { return null; } }
			return new Names(l);
		}

		/** For the first few questions it goes through all records, as TLC does. Only if there are more, it is worth while to sort them by their names. */
		private int asked; private static final int FEW = 8;

		boolean isBuiltFromDeclarations(final OpApplNode record) {
			if (same == null && !twice && asked < FEW) {
				final Names n = names(record);
				if (n != null) {
					final Boolean known = built.get(n); if (known != null) { return known; } asked++;
					boolean b = false; for (final OpApplNode r : all) { if (sameDomain(r, record) && linter.isOneBuiltFromDeclarations(r)) { b = true; break; } }
					built.put(n, b); return b;
				}
			}
			if (same == null) {
				same = new HashMap<>();
				for (final OpApplNode r : all) { final Names n = names(r); if (n == null) { twice = true; break; } same.computeIfAbsent(n, k -> new ArrayList<>()).add(r); }
			}
			final Names n = twice ? null : names(record); final Boolean known = n == null ? null : built.get(n); if (known != null) { return known; }
			boolean b = false; for (final OpApplNode r : n == null ? all : same.getOrDefault(n, List.of())) { if ((n != null || sameDomain(r, record)) && linter.isOneBuiltFromDeclarations(r)) { b = true; break; } }
			if (n != null) { built.put(n, b); } return b;
		}

	}

	public void lint(ModuleNode m, ExternalModuleTable moduleTable, Errors errors) {
		lintRecords(m, errors);
	}

	// Raise a warning if SANY encounters the following construct, which suggests
	// that the user expects the value of R to be [i \in {23} |-> 42], i.e. 23 :>
	// 42:
	//
	// bar == 23
	// R == [bar |-> 42]
	//
	// This may indicate a misunderstanding of the semantics of record construction.
	//
	// However, do NOT raise a warning in cases like the following, which imply that
	// she understands the semantics correctly:
	//
	// CONSTANT bar
	// R == [bar |-> bar]
	//
	// (see https://github.com/tlaplus/tlaplus/issues/1184#issuecomment-2889363740)
	private void lintRecords(ModuleNode m, Errors errors) {
		// sTLA+: a piece of plain data only has to be opened if a field in it has the name of something in the module.
		final Names names = new Names(m); final java.util.Set<UniqueString> clash = new java.util.HashSet<>(); for (final UniqueString u : m.fields) { if (names.has(u)) { clash.add(u); } }
		List<OpApplNode> records = m.records(true);
		if (!clash.isEmpty()) {
			records = new ArrayList<>(); final Plain.Names plain = new Plain.Names(); for (final OpApplNode r : m.records(true)) { if (!r.piece()) { records.add(r); } else if (r.plain() == null || r.plain().has(plain, clash)) { r.records(records); } }
		}

		Records known = null; // sTLA+

		for (final OpApplNode record : records) {
			if (clash.isEmpty() && record.piece() || !named(names, record)) { continue; } // sTLA+
			final List<OpApplNode> fieldPairs = getFieldPairs(record);
			for (final OpApplNode fp : fieldPairs) {
				final StringNode lhs = (StringNode) fp.getArgs()[0];
				final ExprOrOpArgNode rhs = fp.getArgs()[1];
				final SymbolNode s = m.getContext().getSymbol(lhs.getRep());
				if (s != null) {
					if (known == null) { // sTLA+: only now
						// All records across all modules.
						// sTLA+: but for those in pieces of plain data: nothing in them is built from a declaration, so they say nothing to this question.
						final List<OpApplNode> allRecords = new ArrayList<>();
						for (final ModuleNode mod : m.getExtendedModuleSet(true)) { allRecords.addAll(mod.records(false)); }
						allRecords.addAll(m.records(false));
						known = new Records(this, allRecords);
					}
					if (!isBuiltFromDeclarations(rhs)
							// Suppress the warning for the current record component if the right-hand side
							// of any other component of this record is built from a CONSTANT, VARIABLE, or
							// bound variable, suggesting that the user understands the semantics.
							&& !isOneBuiltFromDeclarations(record)
							// Suppress the warning for the current record component if the right-hand side
							// of any other record with the same components is built from a CONSTANT,
							// VARIABLE, or bound variable, suggesting that the user understands the
							// semantics.
							&& !known.isBuiltFromDeclarations(record)) { // sTLA+
						errors.addMessage(ErrorCode.RECORD_CONSTRUCTOR_FIELD_NAME_CLASH, lhs.getLocation(),
										"The field name \"%1$s\" in the record constructor is identical to the existing definition or declaration\n"
										+ "named %1$s, located at %2$s.\n"
										+ "The field in the record will not take the value of the %1$s definition or declaration.\n"
										+ "In TLA+, field names in records are strings, regardless of any similarly named declarations or definitions.\n"
												+ "Therefore, DOMAIN [%1$s |-> ...] = {\"%1$s\"} holds true.",
										lhs.getRep(),
										s.getLocation());
					}
				}
			}
		}
	}

	/** sTLA+: whether something in the module has this name. The fields of records have the same few names again and again, so the answers are kept: one bit for each name that somebody has asked for, and one for what came out. */
	private static final class Names {
		private final ModuleNode m; private final java.util.BitSet asked = new java.util.BitSet(), yes = new java.util.BitSet();
		Names(final ModuleNode m) { this.m = m; }
		boolean has(final UniqueString u) {
			final int k = u.getTok(); if (k < 0) { return m.getContext().getSymbol(u) != null; }
			if (!asked.get(k)) { asked.set(k); if (m.getContext().getSymbol(u) != null) { yes.set(k); } } return yes.get(k);
		}
	}

	/** sTLA+: whether one of the fields has the name of something in the module. Nothing is done for all others below. */
	private static boolean named(final Names names, final OpApplNode record) {
		for (final ExprOrOpArgNode arg : record.getArgs()) {
			if (arg instanceof OpApplNode && names.has(((StringNode) ((OpApplNode) arg).getArgs()[0]).getRep())) { return true; }
		}
		return false;
	}

	private static List<OpApplNode> getFieldPairs(OpApplNode record) {
		final List<OpApplNode> l = new ArrayList<>(record.getArgs().length); // sTLA+: a loop
		for (final ExprOrOpArgNode arg : record.getArgs()) {
			if (arg instanceof OpApplNode) { l.add((OpApplNode) arg); }
		}
		return l;
	}

	/** sTLA+: whether one of a record's fields is built from a declaration. */
	private boolean isOneBuiltFromDeclarations(final OpApplNode record) {
		for (final ExprOrOpArgNode arg : record.getArgs()) {
			if (arg instanceof OpApplNode && isBuiltFromDeclarations(arg)) { return true; }
		}
		return false;
	}

	// sTLA+: the names that are looked for below, for each operator that comes along.
	private static final UniqueString.Kept BOOLEAN = new UniqueString.Kept("BOOLEAN"), INTEGERS = new UniqueString.Kept("Integers"), INT = new UniqueString.Kept("Int"), NATURALS = new UniqueString.Kept("Naturals"), NAT = new UniqueString.Kept("Nat"), REALS = new UniqueString.Kept("Reals");

	// true if the ExprOrOpArgNode is (transitively) built from a parameter
	// (FormalParameterNode), CONSTANT (OpDeclNode), or a VARIABLE (OpDeclNode)
	// declaration.
	// TODO: Should this become API of SemanticNode?
	// sTLA+: TLC makes a list of its children for each node on the way. This asks the nodes in the same order, and stops at the first one that answers yes.
	private boolean isBuiltFromDeclarations(final SemanticNode node) {
		if (node instanceof OpApplNode) {
			final OpApplNode a = (OpApplNode) node;
			if (a.piece()) {
				return false; // plain data: nothing but TLA+'s own operators, numbers, strings, TRUE and FALSE
			}
			final SymbolNode operator = a.getOperator();
			if (operator instanceof OpDeclNode || operator instanceof FormalParamNode) {
				return true;
			}
			if (operator instanceof OpDefNode) {
				// Special cases for operator stubs in the standard modules.
				if (operator.getName() == BOOLEAN.get()) {
					return true;
				}
				final ModuleNode moduleNode = ((OpDefNode) operator).getOriginallyDefinedInModuleNode();
				if (moduleNode != null && (moduleNode.getName() == INTEGERS.get() && operator.getName() == INT.get()
						|| moduleNode.getName() == NATURALS.get() && operator.getName() == NAT.get()
						|| moduleNode.getName() == REALS.get() && operator.getName() == REALS.get())) {
					return true;
				}
				// Follow the operator definition to see if it is built from declarations.
				if (isBuiltFromDeclarations(operator)) {
					return true;
				}
			}
			for (final ExprNode x : a.getBdedQuantBounds()) {
				if (x != null && isBuiltFromDeclarations(x)) {
					return true;
				}
			}
			for (final ExprOrOpArgNode x : a.getArgs()) {
				if (x != null && isBuiltFromDeclarations(x)) {
					return true;
				}
			}
			return false;
		}
		if (node instanceof NumeralNode || node instanceof StringNode) {
			return false;
		}
		// Definitions are used again and again. Nothing changes them here, so what is known about one stays.
		final boolean def = node instanceof OpDefNode;
		if (def && (node.getKind() == ASTConstants.BuiltInKind || nothing.contains(node))) {
			return false;
		}
		final SemanticNode[] children = node.getChildren();
		if (children != null) {
			for (final SemanticNode x : children) {
				if (x != null && isBuiltFromDeclarations(x)) {
					return true;
				}
			}
		}
		if (def) {
			nothing.add(node);
		}
		return false;
	}

	/** sTLA+: definitions that aren't built from a declaration. One that uses itself never gets in here before the end, so TLC's endless recursion for it stays one. */
	private final java.util.Set<SemanticNode> nothing = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

}
