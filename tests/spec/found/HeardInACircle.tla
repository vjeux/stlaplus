---- MODULE HeardInACircle ----
\* Even and Odd use each other, and only Odd prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE Even(_), Odd(_)
Even(k) == IF k = 0 THEN TRUE ELSE Odd(k - 1) /\ k > 0 /\ k < 9
Odd(k) == IF k = 0 THEN PrintT("odd") = FALSE ELSE Even(k - 1) /\ k > 0 /\ k < 9
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<Even(3), Even(3), Even(4), Even(4), Odd(1)>>
====
