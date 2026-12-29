---- MODULE EnabledTwice ----
\* A value that was given to ENABLED is still there for others.
EXTENDS Integers
CONSTANT c
VARIABLES x, out
On(a) == ENABLED (a /\ x' = 1)
To(b, k) == <<On(b), b, On(b), k, b>>
R(u) == [v \in {u} |-> To(v, v)]
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<R(TRUE), R(FALSE), IF x = 2 THEN R(3) ELSE 0>>
====
