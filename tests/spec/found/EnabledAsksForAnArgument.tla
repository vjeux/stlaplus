---- MODULE EnabledAsksForAnArgument ----
\* `y` and `z` are both `x`. ENABLED asks for `z` in another state, so TLC forgets the value of `z` and works it out again. `y` keeps its own: `V` is printed twice in each state, not three times.
EXTENDS Integers, TLC
VARIABLES n, v
V == IF PrintT(<<"V", n>>) THEN n ELSE 0
O2(y, z) == y >= 0 /\ (ENABLED (n' = z /\ v' = 0)) /\ y >= 0
O1(x) == O2(x, x)
Init == n = 0 /\ v = 0
Next == n < 3 /\ n' = n + 1 /\ v' = 0
Inv == O1(V)
====
