---- MODULE KeptFunction13 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [i \in 1..3, j \in 1..2 |-> i + j]
Next == n < 14 /\ n' = n + 1 /\ v' = [v EXCEPT ![1, 2] = @ + 1]
Inv == v[1, 1] = 2
====
