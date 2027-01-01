---- MODULE QuietInAnInstance ----
\* The instance puts an operator that prints in place of Op. In asks it, Own does not.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"for the instance", k>>) THEN k + 1 ELSE 0
I == INSTANCE QuietInst WITH K <- 2, Op <- Says
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<I!In(1), I!In(1), I!Own(1), I!Own(1), Q(4), Q(4)>>
====
