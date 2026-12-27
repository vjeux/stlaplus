---- MODULE ListedByAnotherWorker ----
(* With several workers it depends on the timing whether R has a list when a state looks at it. The states with k % 2 = 0 fail once R is listed, and that happens one level later, when k = 1. In TLC with four workers there are always some left then. The code had done all of
   them before, as one worker does it, and found no error. *)
\* workers: 4
\* timing: 0 75
EXTENDS Integers, FiniteSets
VARIABLES n, k, o
R == [{1} -> {5}] \cup [{1} -> {3}]
Init == n = 0 /\ k = 0 /\ o = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0 /\ o' = 0
Spread == n = 24 /\ n' = 25 /\ k' \in 0..60 /\ o' = 0
Go == n = 25 /\ k % 2 = 1 /\ n' = 26 /\ k' = k /\ o' = 0
Use == n = 26 /\ k % 2 = 1 /\ n' = 27 /\ k' = k /\ o' = 0 /\ (k = 1 => Cardinality(R) > 1)
Look == n = 25 /\ k % 2 = 0 /\ n' = 99 /\ k' = k /\ o' = IF ENABLED (o' \in R /\ (o'[1] = 5 \/ o'[2] = n)) THEN 1 ELSE 2
Next == Up \/ Spread \/ Use \/ Look \/ Go
====
