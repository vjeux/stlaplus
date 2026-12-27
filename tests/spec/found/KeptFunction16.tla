---- MODULE KeptFunction16 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = [q \in SUBSET {1, 2} |-> IF q = {1} THEN 1 + "a" ELSE 0]
Inv == n < 20
Con == v = 0 \/ v[{}] = 0
====
