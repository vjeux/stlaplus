---- MODULE KnownInAViewW2 ----
EXTENDS Integers, TLC
CONSTANTS m1
VARIABLES n, v

Init == n = 0 /\ v = [f |-> <<7>>]
Next == n < 7 /\ n' = n + 1 /\ v' = [f |-> (m1 :> 2 @@ 1 :> 1)]
Vw == <<n, (n > 1 => v.f[1] = 1)>>
====
