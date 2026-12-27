---- MODULE LooseSetA2 ----
(* Which member comes first shows in the trace: the invariant fails for each of them, and TLC reports the first. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
K == UNION {{1, 2}, {3}}
Init == n = 0 /\ x = 0
Next == n < 14 /\ n' = n + 1 /\ x' \in (UNION {{1, 2}, {3}})
View == n
Inv == n < 12
====
