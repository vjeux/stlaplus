---- MODULE PartOfAWholeListAndAPlaceOfAnother ----
\* The loop asks for the length of one list and for places of two other ones: all of the first list counts, and the places of the others have to count beside it, also if all are fields with the same name.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, r, t, out
A(x, y, z) == {i \in 1..96 : y.p[i] = Len(x.p) /\ z.q[i] > 0}
Init == n = 0 /\ r = [p |-> <<1, 2, 3>>] /\ t = [p |-> [i \in 1..96 |-> i % 5], q |-> [i \in 1..96 |-> i % 7]] /\ out = <<>>
Next == n < 30 /\ n' = n + 1 /\ r' = r /\ t' = [t EXCEPT !.p[n + 40] = 3] /\ out' = A(r, t, t)
====
