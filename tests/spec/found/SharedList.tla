---- MODULE SharedList ----
(* With b = 1 the first condition lists s, and then the second one can say that 5 is not in it. The next step changes only b. Nobody lists s in that state, and then TLC can't tell. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET s == {x \in SUBSET {1, 2} : Cardinality(x) > 7} IN (b = 1 => s = {}) /\ (a = 2 => 5 \notin s)
====
