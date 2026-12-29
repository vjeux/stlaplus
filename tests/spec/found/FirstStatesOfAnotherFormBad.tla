---- MODULE FirstStatesOfAnotherFormBad ----
\* The same with an invariant that the second initial state violates.
EXTENDS Integers
VARIABLES n, v
Init == n = 0 /\ (\E i \in 0..3 : v = IF i = 0 THEN <<{0}, 0..i>> ELSE <<0..i, {0}>>)
Next == n < 7 /\ n' = n + 1 /\ v' = v
Inv == 2 \notin v[1]
====
