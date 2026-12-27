---- MODULE LooksFromTheLeftInCap ----
(* The same for S \cap T, with functions over 1..2, {1, 2} and {2, m2}. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS B_2, j, B_1, T_a, k, T_b, m2
VARIABLES n, v

Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ (({<<1, 1>>, [z \in 1..2 |-> 1]} \cap {[z \in {2, m2} |-> 2], [z \in {1, 2} |-> 1]}) = {}) \/ TRUE
====
