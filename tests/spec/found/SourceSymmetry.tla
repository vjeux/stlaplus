---- MODULE SourceSymmetry ----
\* The same up to symmetry: the trace leads to one of the states with this fingerprint, and that need not be the one that TLC has.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = Dom
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ s' = (IF n > 8 THEN b \cup {<<x>>, "a"} ELSE s) /\ b' = b
Perms == Permutations({n1, n2})
====
