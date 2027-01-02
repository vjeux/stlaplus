---- MODULE FoldThroughAnOperator ----
\* As FoldInAConstraint, but the constraint only hands FoldSet on.
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, s
Init == n = 0 /\ s = {}
Next == n < 3000 /\ \E r \in 0..1 : n' = n + 1 /\ s' = IF n % 4 = 3 THEN {} ELSE s \cup [a : {n % 3, 1}, b : {r, 1}]
Count(x) == FoldSet(LAMBDA m, c : c + 1, 0, x)
Apply(F(_), x) == F(x)
Con == Apply(LAMBDA z : Apply(Count, z), s) % 3 # 1 \/ n % 5 = 0
====
