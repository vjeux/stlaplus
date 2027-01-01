---- MODULE HeardInAnOperatorThatIsPassedOn ----
\* Twice passes on what it gets, to one that passes it on again.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"says", k>>) THEN k + 1 ELSE 0
Once(F(_), k) == F(k)
Twice(F(_), k) == Once(F, k) + Once(F, k + 1)
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN Twice(Says, k) ELSE 0
E(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN Twice(LAMBDA i : i + k, k) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), E(1), E(1)>>
====
