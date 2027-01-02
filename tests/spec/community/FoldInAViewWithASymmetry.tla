---- MODULE FoldInAViewWithASymmetry ----
EXTENDS Integers, FiniteSets, FiniteSetsExt, TLC
CONSTANTS a, b
VARIABLES n, m, t
Sym == Permutations({a, b})
\* TLC only lists `t` if the permutation gets that far: it does for m = b, and not for m = a.
Look == <<n, FoldSet(LAMBDA x, y : x.b + y, 0, t)>>
Init == n = 0 /\ m \in {a, b} /\ t = {}
Next == n < 600 /\ n' = n + 1 /\ m' \in {a, b} /\ t' = [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}]
====
