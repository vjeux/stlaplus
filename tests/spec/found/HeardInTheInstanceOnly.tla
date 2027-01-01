---- MODULE HeardInTheInstanceOnly ----
\* The operator that the instance gets as an argument prints: K(F(_)) == INSTANCE M WITH Op <- F.
EXTENDS Integers, Sequences, FiniteSets, TLC
K(F(_)) == INSTANCE HeardInst WITH Op <- F
Says(k) == IF PrintT(<<"says", k>>) THEN k + 1 ELSE 0
Still(k) == k + 2
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<K(Says)!In(1), K(Says)!In(1), K(Still)!In(1), K(Still)!In(1), K(Says)!Own(1)>>
====
