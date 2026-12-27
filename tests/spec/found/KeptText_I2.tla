---- MODULE KeptText_I2 ----
(* The text of an error tells whether TLC has kept a function as it was written, also in a state. *)
EXTENDS Integers, TLC
VARIABLES n, v
Init == n = 0 /\ v = 0
Next == n < 10 /\ n' = n + 1 /\ v' = [p \in {1, 2} \X {1} |-> 1]
Inv == n = 6 => v + 1 = 2
====
