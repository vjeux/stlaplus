---- MODULE So2835 ----
EXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt
CONSTANTS A_a, A_b, B_c, m1, m2
VARIABLES n, a, b, v
vars == <<n, a, b, v>>
Init == n = 0 /\ a = 0 /\ b = 0 /\ v = [f |-> <<7>>]
Next == \/ n < 7 /\ n' = n + 1 /\ a' = n % 2 /\ b' = 0 /\ v' = [f |-> (2 :> 1 @@ m1 :> 2 @@ m2 :> 1 @@ 3 :> 2 @@ 1 :> 1)]
Vw == <<n, a, (n = 4 => (v.f[2] = 1))>>
====
