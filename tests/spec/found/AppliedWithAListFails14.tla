---- MODULE AppliedWithAListFails14 ----
\* An argument that isn't there, or that TLC can't compare with those that are: the text and the place of the error, or none.
EXTENDS Integers, TLC
CONSTANT M
VARIABLES n, out
F == [k \in {1, 5, 9} |-> k * k]
G == [k \in {"a", "b"} |-> k]
D(f, g, i) == IF i = 4 THEN ("a" :> 1 @@ 1 :> 2)[1] ELSE ("a" :> 1 @@ 1 :> 2)["a"]
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = D(F, G, n)
====
