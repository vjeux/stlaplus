---- MODULE HeardInAnOperatorOfALet ----
\* An operator of a LET prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET Says(i) == IF PrintT(<<"let", i>>) THEN i + 1 ELSE 0 IN Says(k) + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
