---- MODULE LooksFromTheLeft ----
(* TLC looks for v in a set that nobody has sorted from the left on, and refuses to compare a function over 0..2 with one that has a model value among its arguments. By halves it would find the equal one over {0, 1, 2} first. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS m1, m2, m3
VARIABLES n, v
Init == n = 0 /\ v = [z \in 0..2 |-> 1]
Next == n < 30 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ v \in {[z \in {m1, 1, 2} |-> 1], [z \in {0, 1, 2} |-> 1]}
====
