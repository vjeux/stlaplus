---- MODULE HeardInATheorem ----
\* The name of a theorem stands for its formula, and that prints. D has a loop: a small definition would be worked out where it is called, and nobody asks for an answer there.
EXTENDS Integers, Sequences, FiniteSets, TLC
THEOREM Th == PrintT("theorem")
D(k) == IF Th THEN Cardinality({i \in 1..5 : i # k}) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
