---- MODULE LookedUpInSetsFails13 ----
\* Kinds that TLC can't compare, or can: the text and the place of the error.
EXTENDS Integers
CONSTANT M
VARIABLES n, out
D(x, y) == IF y > 1 THEN [<<1>> EXCEPT ![1] = @ \in {"a"}] ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = D(1, n)
====
