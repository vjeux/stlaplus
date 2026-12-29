---- MODULE FirstStatesOfAnotherForm ----
\* All initial states need a place for the form of v, so the code for them is laid out twice. The constraint and the invariant count for the second one, too: here no state is inside of the constraint.
EXTENDS Integers
VARIABLES n, v
Init == n = 0 /\ (\E i \in 0..1 : v = IF i = 0 THEN <<{0}, 0..0>> ELSE <<0..0, {0}>>)
Next == n < 7 /\ n' = n + 1 /\ v' = v
Con == v[1] # {0}
Inv == n < 9
====
