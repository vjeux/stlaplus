---- MODULE HeardInAFunction ----
\* A function whose values print.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN [i \in 1..2 |-> Print(<<"value", i>>, i + k)] ELSE <<>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(1)[1]>>
====
