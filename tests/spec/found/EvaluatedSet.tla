---- MODULE EvaluatedSet ----
(* TLCEval lists the members of an interval, and then TLC prints them one by one. *)
EXTENDS Integers, Sequences, TLC
CONSTANT NIL
VARIABLES n, x, y
Init == n = 0 /\ x = 1..2 /\ y = 0
Next == n < 60 /\ n' = n + 1 /\ y' = n % 3 /\ x' = TLCEval(1..(y + 1)) /\ (n \in 50..52 => PrintT(x))
====
