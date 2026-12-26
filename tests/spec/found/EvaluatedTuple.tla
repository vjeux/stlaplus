---- MODULE EvaluatedTuple ----
(* TLCEval makes a function of a tuple. It is printed like the tuple, but the error at the end tells the difference. *)
EXTENDS Integers, Sequences, TLC
CONSTANT NIL
VARIABLES n, x, y
Init == n = 0 /\ x = <<1, 2>> /\ y = 0
Next == n < 60 /\ n' = n + 1 /\ y' = n % 3 /\ x' = TLCEval(<<y, 2>>) /\ (n \in 50..52 => IF x THEN TRUE ELSE FALSE)
====
