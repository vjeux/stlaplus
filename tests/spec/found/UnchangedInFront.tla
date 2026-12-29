---- MODULE UnchangedInFront ----
\* UNCHANGED through a definition in front of the assignment.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == k >= 0 /\ UNCHANGED <<x, y>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x /\ A(x) /\ y' = y /\ out' = 1
====
