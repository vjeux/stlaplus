---- MODULE LooseSetB11 ----
(* Which member comes first shows in the trace: the invariant fails for each of them, and TLC reports the first. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
K == (({2, 1} \X {1}) \cup ({1} \X {2, 1}))
Init == n = 0 /\ x = 0
Next == n < 14 /\ n' = n + 1 /\ x' \in K
View == n
Inv == n < 12
====
