---- MODULE PartThatFailsLater ----
\* A part was there before, and then one of its places gets a value that the loop can't compare: the error has to come, and at TLC's member.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, out
Low(t) == {i \in 1..Len(t) : t[i] < 3}
Init == n = 0 /\ s = [i \in 1..130 |-> i % 5] /\ out = <<>>
Next == n < 6 /\ n' = n + 1 /\ s' = [s EXCEPT ![n + 60] = IF n = 4 THEN "a" ELSE 1] /\ out' = Low(s)
====
