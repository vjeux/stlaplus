---- MODULE HeardInANamedPartOfALet ----
\* D asks for an operator that stands in a LET of P. Its text isn't a part of D, so only who follows the name finds out that it prints. E asks for the other one, and keeps its answers.
EXTENDS Integers, Sequences, FiniteSets, TLC
P(k) == LET Says(i) == IF PrintT(<<"let of P", i>>) THEN i + k ELSE 0
            Still(i) == i + k IN Says(k) + Still(k)
D(k) == P(k)!:!Says(k) + Cardinality({i \in 1..5 : i # k})
E(k) == P(k)!:!Still(k) + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2), E(1), E(1)>>
====
