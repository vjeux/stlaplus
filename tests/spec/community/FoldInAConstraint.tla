---- MODULE FoldInAConstraint ----
\* A constraint comes before the fingerprint, which lists s. FoldSet goes through it as it was written until then, and meets a member of both sides twice. The number of such a set stands for its list (Compiler.raw).
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, s
Init == n = 0 /\ s = {}
Next == n < 3000 /\ \E r \in 0..1 : n' = n + 1 /\ s' = IF n % 4 = 3 THEN {} ELSE s \cup [a : {n % 3, 1}, b : {r, 1}]
Count(x) == FoldSet(LAMBDA m, c : c + 1, 0, x)
Con == Count(s) % 3 # 1 \/ n % 5 = 0
====
