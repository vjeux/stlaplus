---- MODULE LooksFromTheLeftLet ----
(* The same with a set that is another one in each state. *)
EXTENDS Integers, TLC
CONSTANTS m1, m2, m3
VARIABLES n, v
Init == n = 0 /\ v = [z \in 0..2 |-> 1]
Next == n < 30 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ LET s == {[z \in {m1, 1, 2} |-> n], [z \in {0, 1, 2} |-> 1]} IN v \in s
====
