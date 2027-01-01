---- MODULE HeardInAnInvariantOnly ----
\* The invariant asks the same thing again and again, and something else in the specification prints. E and D keep their answers there, too.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Says(k) == PrintT(<<"says", k>>)
D(k) == IF k > 0 /\ k < 9 THEN {i \in 1..9 : i # k} ELSE {}
E(k) == IF k > 0 /\ k < 9 THEN Cardinality(D(k)) + Cardinality(D(k)) ELSE 0
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<n>> /\ Says(n)
Inv == E(1) = E(1) /\ E(2) > n
====
