---- MODULE EnabledOfANumber ----
\* The same for a number that stands there.
EXTENDS Integers
CONSTANT c
VARIABLES x, out
On(a) == ENABLED (a /\ x' = 1)
R(u) == u /\ On(5)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<R(FALSE), IF x = 2 THEN R(TRUE) ELSE 0>>
====
