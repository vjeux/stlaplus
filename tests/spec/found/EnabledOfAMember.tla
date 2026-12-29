---- MODULE EnabledOfAMember ----
\* A member of a set goes into ENABLED, and isn't a condition. TLC says where it stands at the call, not where the definition has its name.
EXTENDS Integers
CONSTANT c
VARIABLES x, out
On(a) == ENABLED (a /\ x' = 1)
R(u) == \E v \in {u} : On(v)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<R(TRUE), IF x = 2 THEN R(3) ELSE 0>>
====
