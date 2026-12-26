---- MODULE KeptSeen ----
(* A function in an invariant: it was applied first, so TLC keeps it as it was written, and IsFiniteSet fails for it. *)
EXTENDS Integers, FiniteSets
VARIABLES n, a
h == [i \in 1..2 |-> n + i]
Seen(g) == g[1] > 0 /\ (n = 50 => IsFiniteSet(g))
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2
Inv == Seen(h)
====
