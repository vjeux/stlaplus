---- MODULE LongBeforeTheFirstState ----
\* TLC works on one set of functions for a long time before it has the first state. The code comes in the middle of that, and TLC must not go on with half of the set.
EXTENDS Integers
VARIABLES x, y
Perm(f) == \A i, j \in 1..5 : i # j => f[i] # f[j]
Init == x \in {f \in [1..5 -> 1..5] : Perm(f)} /\ y = 0
Next == y < 2 /\ y' = y + 1 /\ x' = x
Inv == y >= 0
====
