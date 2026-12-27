---- MODULE KeptFunction11 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [p \in D |-> 0]
Next == n < 14 /\ n' = n + 1 /\ v' = (IF n % 2 = 0 THEN [q \in D |-> n] ELSE v)
Inv == n # 8 \/ v \in [D -> 0..20]
====
