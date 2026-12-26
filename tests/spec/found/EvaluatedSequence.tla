---- MODULE EvaluatedSequence ----
(* TLCEval of a sequence that grows: a function on 1..n. *)
EXTENDS Integers, Sequences, TLC
CONSTANT NIL
VARIABLES n, x, y
Init == n = 0 /\ x = NIL /\ y = <<>>
Next == n < 60 /\ n' = n + 1 /\ y' = (IF Len(y) < 4 THEN Append(y, n % 2) ELSE <<1>>) /\ x' = TLCEval(y) /\ (n \in 50..52 => IF x THEN TRUE ELSE FALSE)
====
