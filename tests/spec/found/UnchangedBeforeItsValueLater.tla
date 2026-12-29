---- MODULE UnchangedBeforeItsValueLater ----
\* The same with an x that is different: TLC makes both tuples before it compares, so it's still an error.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == IF k > 90 THEN TRUE ELSE UNCHANGED <<x, y>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ out' = A(x) /\ y' = y
====
