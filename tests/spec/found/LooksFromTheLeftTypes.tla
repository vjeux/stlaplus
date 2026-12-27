---- MODULE LooksFromTheLeftTypes ----
(* TLC goes through the set from the left on and compares B_2 with T_a, two types. Sorted, the function over model values without a type stands between the two, and by halves nobody gets to B_1 and B_2. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS B_2, j, B_1, T_a, k, T_b, m2
VARIABLES n, v

Init == n = 0 /\ v = [z \in {T_a, T_b} |-> 1]
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ ({v} \cap {[z \in {B_1, B_2} |-> 1], [z \in {k, j} |-> 1]}) # {} \/ TRUE
====
