---- MODULE FieldsInOrder ----
\* TLC orders fields by when it has met their names: here c, b, a, and the set is written the other way around. It sorts the names and their sets in place, for each set of records anew.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
First == [c |-> 1, b |-> 2, a |-> 3]
R(k) == [a : {k, 3}, b : {"q"}, c : {7, k + 1}]
A(k) == <<R(k), [First EXCEPT !.b = "q", !.a = k, !.c = 7] \in R(k), Cardinality(R(k)), CHOOSE r \in R(k) : r.a = 3>>
B(k) == {r.c : r \in R(k)} \cup {r.a : r \in R(k)}
C(k) == [a |-> k, b |-> "q", c |-> 7] \in R(k) /\ R(k) = R(k)
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(x), A(x), C(x)>>
====
