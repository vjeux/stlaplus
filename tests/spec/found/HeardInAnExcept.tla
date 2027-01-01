---- MODULE HeardInAnExcept ----
\* The place that an EXCEPT changes prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN [i \in 1..3 |-> i] ELSE <<>>
E(f, k) == IF k > 0 /\ k < 9 /\ k # 7 THEN [f EXCEPT ![Print(<<"place", k>>, 1)] = @ + k] ELSE f
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<E(<<1, 2>>, 1), E(<<1, 2>>, 1), D(1), D(1)>>
====
