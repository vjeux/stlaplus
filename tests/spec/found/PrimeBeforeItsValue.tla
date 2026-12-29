---- MODULE PrimeBeforeItsValue ----
\* A definition asks for y' in a value, before y has its next one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == IF k > 90 THEN 0 ELSE k + y'
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ out' = A(x) /\ y' = y
====
