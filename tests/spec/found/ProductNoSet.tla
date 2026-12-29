---- MODULE ProductNoSet ----
\* S \X T where T is no set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == P("1", {k}) \X P("2", 3)
B(k) == Cardinality(A(k))
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = B(x)
====
