---- MODULE HeardInALetOfALet ----
\* The name of a LET has a LET itself, and that one prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET a == LET b == Print(<<"inner", k>>, k) IN b + 1 IN a + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
