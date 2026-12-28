---- MODULE RereadCall ----
\* `StatesFromTheDisk` with 30 states: with room for two in the queue (`DISK` in Found.java), each of them goes to the disk and comes back.
EXTENDS Integers
VARIABLES r, k
Name(q) == q.name
Other(q) == IF q.name = "a" THEN "b" ELSE "a"
Step(q) == [q EXCEPT !.n = @ + 1, !.name = Other(q)]
Init == r = [name |-> "a", n |-> 0] /\ k \in 0..5
Next == r.n < 4 /\ r' = Step(r) /\ k' = k
Inv == Name(r) = IF r.n % 2 = 0 THEN "a" ELSE "b"
====
