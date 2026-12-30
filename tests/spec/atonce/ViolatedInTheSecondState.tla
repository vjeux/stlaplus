---- MODULE ViolatedInTheSecondState ----
\* The first state has one next state, and that violates Inv. The worker that finds it can only know its place among the others when one of them has done a state.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 40 /\ n' = n + 1 /\ k' = 0
Inv == n # 1
====
