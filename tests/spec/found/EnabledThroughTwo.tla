---- MODULE EnabledThroughTwo ----
\* The same through two definitions: TLC follows the name to the place where it began.
EXTENDS Integers
CONSTANT c
VARIABLES x, out
On(a) == ENABLED (a /\ x' = 1)
To(b) == On(b)
R(u) == \E v \in {u} : To(v)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<R(TRUE), IF x = 2 THEN R(3) ELSE 0>>
====
