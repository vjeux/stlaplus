---- MODULE DomainOfAnother ----
(* As SortedByAnotherWorker, but the fields of the argument stand in order. Once it is sorted, the set of its fields has a mark, and the error for 1 \in DOMAIN q has another text. The state with k = 60 takes some milliseconds before it looks, and in TLC with four workers another one sorts q meanwhile.
   One state after the other, as the store does them, it is not sorted yet. *)
\* workers: 4
\* whole error
EXTENDS Integers, FiniteSets
Order == [a |-> 0, b |-> 0]
VARIABLES n, k, o
Init == n = 0 /\ k = 0 /\ o = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0 /\ o' = 0
Spread == n = 24 /\ n' = 25 /\ k' \in 0..60 /\ o' = 0
Go == n = 25 /\ k % 2 = 1 /\ n' = 26 /\ k' = k /\ o' = 0
Use(q) == n = 26 /\ k % 2 = 1 /\ n' = 27 /\ k' = k /\ o' = 0 /\ (k = 1 => q = q)
Look(q) == n = 25 /\ k % 2 = 0 /\ n' = 99 /\ k' = k /\ o' = (k = 60 /\ Cardinality({x \in SUBSET (1..15) : Cardinality(x) = k % 7}) > 1 /\ 1 \in DOMAIN q)
Next == Up \/ Spread \/ Go \/ \E r \in {[a |-> 2, b |-> 1]} : Use(r) \/ Look(r)
====
