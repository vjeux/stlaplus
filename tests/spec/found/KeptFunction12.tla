---- MODULE KeptFunction12 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [s \in SUBSET {1, 2} |-> {}]
Next == n < 14 /\ n' = n + 1 /\ v' = [v EXCEPT ![{1}] = {n}]
Inv == v[{}] = {}
====
