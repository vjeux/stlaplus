---- MODULE AppliedWithAListFails10 ----
\* An argument that isn't there, or that TLC can't compare with those that are: the text and the place of the error, or none.
EXTENDS Integers, TLC
CONSTANT M
VARIABLES n, out
F == [k \in {1, 5, 9} |-> k * k]
G == [k \in {"a", "b"} |-> k]
H == [k \in {1, 5, M} |-> k]
D(f, g, h, i) == <<M \in DOMAIN f, M \in DOMAIN g, M \in DOMAIN h, i \in DOMAIN h>>
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = D(F, G, H, n)
====
