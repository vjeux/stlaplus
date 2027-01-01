---- MODULE HeardInAnAssumption ----
\* Only an assumption prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
ASSUME PrintT("assumed")
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1)>>
====
