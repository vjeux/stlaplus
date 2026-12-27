---- MODULE SortedByAnotherWorker ----
(* As ListedByAnotherWorker: the states with k % 2 = 0 fail once the argument is sorted, and that happens one level later, when k = 1. In TLC with four workers there are always some left then. *)
\* workers: 4
\* timing: 0 75
EXTENDS Integers, TLC
Order == [a |-> 0, b |-> 0]
VARIABLES n, k, o
Init == n = 0 /\ k = 0 /\ o = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0 /\ o' = 0
Spread == n = 24 /\ n' = 25 /\ k' \in 0..60 /\ o' = 0
Go == n = 25 /\ k % 2 = 1 /\ n' = 26 /\ k' = k /\ o' = 0
Use(q) == n = 26 /\ k % 2 = 1 /\ n' = 27 /\ k' = k /\ o' = 0 /\ (k = 1 => q = q)
Look(q) == n = 25 /\ k % 2 = 0 /\ n' = 99 /\ k' = k /\ o' = IF ToString(q) = "[a |-> 2, b |-> 1]" THEN 1 + "x" ELSE 2
Next == Up \/ Spread \/ Go \/ \E r \in {[b |-> 1, a |-> 2]} : Use(r) \/ Look(r)
====
