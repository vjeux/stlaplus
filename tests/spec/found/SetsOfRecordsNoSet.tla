---- MODULE SetsOfRecordsNoSet ----
\* [a : S, b : T] where T is no set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == \A r \in [a : {k}, b : P("b", 4)] : r.a = 1
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = A(x)
====
