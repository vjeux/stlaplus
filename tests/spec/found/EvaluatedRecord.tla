---- MODULE EvaluatedRecord ----
(* TLCEval makes a function of a record. It is printed like the record, but TLC says something else if a field is missing. *)
EXTENDS Integers, Sequences, TLC
CONSTANT NIL
VARIABLES n, x, y
Init == n = 0 /\ x = [a |-> 1] /\ y = 0
Next == n < 60 /\ n' = n + 1 /\ y' = n % 3 /\ x' = TLCEval([a |-> y]) /\ (n \in 50..52 => x.b = 1)
====
