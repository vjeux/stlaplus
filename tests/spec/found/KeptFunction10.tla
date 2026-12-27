---- MODULE KeptFunction10 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [p \in D |-> 0]
Next == n < 14 /\ n' = n + 1 /\ v' = [v EXCEPT ![<<9, m1>>] = 1]
Inv == n # 8 \/ DOMAIN v = D
====
