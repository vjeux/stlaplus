---- MODULE KeptEmpty210 ----
(* An empty function with two arguments is no sequence as long as TLC keeps it as it was written. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = <<>>
Next == n < 14 /\ n' = n + 1 /\ v' = [a \in 1..0, b \in 1..2 |-> n]
Inv == Len(v) = 0

====
