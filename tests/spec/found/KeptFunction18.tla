---- MODULE KeptFunction18 ----
(* A function in a state that TLC keeps as it was written, beside the list of its values. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = <<>>
Next == n < 14 /\ n' = n + 1 /\ LET f == [i \in 1..2, j \in 1..2 |-> n + i] IN f[1, 1] = n + 1 /\ v' = f
Inv == n = 0 \/ v[2, 1] = n + 1

====
