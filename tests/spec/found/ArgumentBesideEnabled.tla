---- MODULE ArgumentBesideEnabled ----
\* `y` and the `x` in the second argument are the same name of `E`. ENABLED asks for `x` in another state, so TLC forgets that value, but `y` keeps its own: `V` is printed twice for each state.
EXTENDS Integers, TLC
VARIABLES n, g
V == IF PrintT(<<"V", n>>) THEN n ELSE 0
K(y, z) == y >= 0 /\ z /\ y >= 0
E(x) == K(x, ENABLED (n' = x + 1 /\ g' = 0))
Init == n = 0 /\ g = 0
Next == n < 4 /\ n' = n + 1 /\ g' = 0
Inv == E(V)
====
