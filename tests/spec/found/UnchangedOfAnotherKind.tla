---- MODULE UnchangedOfAnotherKind ----
\* y becomes a string, which TLC can't compare with a number. x is different and comes first, so it doesn't get there.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == UNCHANGED <<x, y>>
B(k) == UNCHANGED <<y, x>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = "a" /\ out' = A(x)
====
