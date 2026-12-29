---- MODULE UnchangedBeforeItsValue ----
\* UNCHANGED <<x, y>> before y has its next value: an error, although x is the same.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == IF k > 90 THEN TRUE ELSE UNCHANGED <<x, y>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x /\ out' = A(x) /\ y' = y
====
