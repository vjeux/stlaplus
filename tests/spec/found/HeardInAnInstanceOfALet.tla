---- MODULE HeardInAnInstanceOfALet ----
\* The LET has an instance, and an operator of that one prints. E only asks for another one, but the LET brings all of them, so E counts as one that prints, too: that only costs time.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET I == INSTANCE HeardInLets WITH K <- 3 IN I!Says(k) + Cardinality({i \in 1..5 : i # k})
E(k) == LET I == INSTANCE HeardInLets WITH K <- 3 IN I!Still(k) + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2), E(1), E(1)>>
====
