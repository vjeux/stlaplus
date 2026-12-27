---- MODULE KeptEmpty205 ----
(* An empty function with two arguments is no sequence as long as TLC keeps it as it was written. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
vars == <<n, o>>
Q(f) == f[1] = 1 /\ DOMAIN f = {1, 2}
Init == n = 0 /\ o = 0
Next == n < 12 /\ n' = n + 1 /\ o' = 0
Inv == LET f == <<[a \in {}, b \in {1} |-> 1]>> IN n < 5 \/ Len(f[1]) = 0
====
