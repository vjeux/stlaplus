---- MODULE EndWithSymmetry ----
\* Up to symmetry, with an implied action that a step to a known state violates: then the last state has no place in the file.
EXTENDS Naturals, FiniteSets, TLC
CONSTANT P
VARIABLES in, n
vars == <<in, n>>
Init == in = {} /\ n = 0
Join == n < 12 /\ \E p \in P \ in : in' = in \cup {p} /\ n' = n + 1
Leave == n < 12 /\ \E p \in in : in' = in \ {p} /\ n' = n + 1
Reset == n = 12 /\ in = {} /\ n' = 0 /\ in' = in
Next == Join \/ Leave \/ Reset
Spec == Init /\ [][Next]_vars
Up == [][n' > n]_vars
Perms == Permutations(P)
====
