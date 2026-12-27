---- MODULE LooksFromTheLeftForSubset ----
(* The same for a set of functions. *)
EXTENDS Integers, TLC
CONSTANTS m1, m2, m3
VARIABLES n, v
Init == n = 0 /\ v = {[z \in 0..2 |-> 1]}
Next == n < 30 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ v \subseteq {[z \in {m1, 1, 2} |-> 1], [z \in {0, 1, 2} |-> 1]}
====
