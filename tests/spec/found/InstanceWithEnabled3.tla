---- MODULE InstanceWithEnabled3 ----
\* Two constants change places in an instance, and definitions with arguments call others that use them. Something prints, and there is an ENABLED, so every argument goes along as in TLC.
EXTENDS Integers, Sequences, TLC
CONSTANTS k, l
VARIABLES n, out
Swap == INSTANCE InstanceWithEnabled3a WITH k <- l, l <- k
Both(q) == INSTANCE InstanceWithEnabled3a WITH k <- q, l <- IF PrintT("i") THEN k ELSE 0
Fun(a) == [j \in 0..5 |-> a + j]
Init == n = 0 /\ out = <<Swap!Third(1), Both(3)!Third(2)>>
Step == /\ n < 3 /\ n' = n + 1
        /\ out' = <<Swap!Third(n), Both(n)!Third(n + 1), Both(l)!Later(Fun(IF PrintT("i") THEN k ELSE 0), n), LET f == Fun(Print("f", n)) IN IF f[1] > 2 THEN f[2] ELSE f[3]>>
Next == Step
Can == n < 3 => ENABLED Step
May == LET f == Fun(Print("g", n)) IN ENABLED (n' = f[1] /\ out' = <<f[2], Swap!Third(f[3])>>)
Spec == Init /\ [][Next]_<<n, out>> /\ WF_<<n, out>>(Step)
====
