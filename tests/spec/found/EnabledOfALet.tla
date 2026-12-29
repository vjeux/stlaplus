---- MODULE EnabledOfALet ----
\* The same for a name of a LET, whose value is there already.
EXTENDS Integers
CONSTANT c
VARIABLES x, out
On(a) == ENABLED (a /\ x' = 1)
R(u) == LET z == u + 1 IN z > 0 /\ On(z)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<x, IF x = 2 THEN R(3) ELSE 0>>
====
