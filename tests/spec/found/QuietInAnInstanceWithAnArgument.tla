---- MODULE QuietInAnInstanceWithAnArgument ----
\* The same with an instance that gets its constant as an argument, and prints in there.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"for the instance", k>>) THEN k + 1 ELSE 0
I(K) == INSTANCE QuietInst WITH Op <- Says
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<I(2)!In(1), I(2)!In(1), I(3)!Own(1), I(3)!Own(1), Q(4), Q(4)>>
====
