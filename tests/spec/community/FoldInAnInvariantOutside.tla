---- MODULE FoldInAnInvariantOutside ----
\* As FoldInAConstraint: TLC asks the invariants for a state outside of the constraint, too, and nobody has listed s there. This one is violated only there.
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, s
Init == n = 0 /\ s = {}
Next == n < 3000 /\ \E r \in 0..1 : n' = n + 1 /\ s' = IF n % 4 = 3 THEN {} ELSE s \cup [a : {n % 3, 1}, b : {r, 1}]
Count(x) == FoldSet(LAMBDA m, c : c + 1, 0, x)
Small == n < 2990
Inv == n < 2990 \/ Count(s) = Cardinality(s)
====
