---- MODULE EvaluatedAny ----
(* TLCEval of a value that is a tuple or a record: a function in both cases. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, x, y
Init == n = 0 /\ x = <<1, 2>> /\ y = <<1, 2>>
Next == n < 60 /\ n' = n + 1 /\ y' = (IF n % 2 = 0 THEN <<1, 2>> ELSE [a |-> 1]) /\ x' = TLCEval(y) /\ (n \in 50..52 => IF x THEN TRUE ELSE FALSE)
====
