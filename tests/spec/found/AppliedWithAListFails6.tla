---- MODULE AppliedWithAListFails6 ----
\* An argument that isn't there, or that TLC can't compare with those that are: the text and the place of the error, or none.
EXTENDS Integers, TLC
CONSTANT M
VARIABLES n, out
F == [k \in {1, 5, 9} |-> k * k]
G == [k \in {"a", "b"} |-> k]
H == [k \in {1, 5, M} |-> k]
D(f, g, h, i) == IF i < 5 THEN <<h[1], h[5], h[M]>> ELSE h["a"]
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = D(F, G, H, n)
====
