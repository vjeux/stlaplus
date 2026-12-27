---- MODULE KeptName13 ----
(* In front of the last variable that gets a value, TLC works out a name of a LET at each place again, and the argument of an operator again after another variable has got its value. So an error in a value that was not needed before comes there. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
vars == <<n, o>>
Q(f) == f[1] = 1 /\ DOMAIN f = {1, 2}
Init == n = 0 /\ o = 0
Next == n < 12 /\ n' = n + 1 /\ (LET f == [a \in 1..2 |-> IF n = 6 /\ a = 2 THEN Head(<<>>) ELSE 1] IN f[1] = 1 /\ DOMAIN f = {1, 2}) /\ o' = 0
====
