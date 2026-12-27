---- MODULE KnownStateOtherOrder ----
(* The second time a state comes, it is written in another way: TLC looks for 2 from the left, and has to compare it with A_a. A constraint is looked at before anybody sorts the state, and also if it is known already. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES n, k, v
Init == n = 0 /\ k = 0 /\ v = {}
Next == \/ n < 5 /\ n' = n + 1 /\ k' = 0 /\ v' = v
        \/ n = 5 /\ n' = 6 /\ k' \in {0, 1} /\ v' = v
        \/ n = 6 /\ n' = 7 /\ k' = 0 /\ v' = (IF k = 0 THEN {2, m1, A_a} ELSE {A_a, m1, 2})
        \/ n > 6 /\ n < 40 /\ n' = n + 1 /\ k' = 0 /\ v' = v
Con == n >= 7 => 2 \in v
====
