---- MODULE PartOfAnotherLoopWithTheSameObjects ----
\* Two loops read the same places of the same list and ask something else of them, and one loop asks the same of two parts that are equal. A part only has its own answers (`Parts.Part`).
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, out
Low(t) == {i \in 1..Len(t) : t[i] < 3}
High(t) == {i \in 1..Len(t) : t[i] > 2}
Last(t) == {i \in 1..Len(t) : t[i] = 4 /\ i > 70}
Init == n = 0 /\ s = [i \in 1..130 |-> (i % 2) + 1] /\ out = <<>>
Next == n < 6 /\ n' = n + 1 /\ s' = [s EXCEPT ![33 * (n % 3) + 1] = n] /\ out' = <<Low(s), High(s), Last(s), Cardinality(Low(s))>>
====
