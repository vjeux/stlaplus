---- MODULE EvaluatedPlace ----
(* TLCEval of a value that is NIL or one of two tuples: a function, if it is a tuple. *)
EXTENDS Integers, Sequences, TLC
CONSTANT NIL
VARIABLES n, x, y
Init == n = 0 /\ x = NIL /\ y = NIL
Next == n < 60 /\ n' = n + 1 /\ y' = (IF n % 2 = 0 THEN NIL ELSE IF n % 3 = 0 THEN <<1, 2>> ELSE <<2, 1>>) /\ x' = TLCEval(y) /\ (n \in 50..52 => x = NIL \/ (IF x THEN TRUE ELSE FALSE))
====
