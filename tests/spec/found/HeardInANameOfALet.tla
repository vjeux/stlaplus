---- MODULE HeardInANameOfALet ----
\* A name of a LET prints, and only if somebody asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET s == Print(<<"name", k>>, k) IN IF k > 1 THEN s + Cardinality({i \in 1..5 : i # k}) ELSE Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2), D(2)>>
====
