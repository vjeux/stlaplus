---- MODULE SetsOfFunctionsNoRange ----
\* [S -> T] where T is no set, for a quantifier.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == \E f \in [{1} -> P("R", k)] : TRUE
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = A(x)
====
