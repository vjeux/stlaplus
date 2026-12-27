---- MODULE KnownInAViewW7 ----
EXTENDS Integers, TLC
CONSTANTS m1
VARIABLES n, v
K == (m1 :> 2 @@ 1 :> 1)
Init == n = 0 /\ v = [f |-> <<7>>]
Next == n < 7 /\ n' = n + 1 /\ v' = [f |-> K]
Vw == <<n, v.f[1]>>
====
