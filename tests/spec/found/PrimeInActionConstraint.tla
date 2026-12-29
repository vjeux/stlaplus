---- MODULE PrimeInActionConstraint ----
\* Definitions with x' and UNCHANGED in an action constraint and in [][A]_v.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
Grows(k) == x' >= k /\ (UNCHANGED y \/ y' > y)
Step == [][Grows(x)]_vars
Con == Grows(x) /\ {y'} \subseteq 0..9
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<>>
====
