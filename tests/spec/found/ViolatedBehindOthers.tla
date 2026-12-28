---- MODULE ViolatedBehindOthers ----
\* The same with an invariant that is violated for the 3,901st next state.
\* with a store
\* workers: 4
\* timing: 12 75
EXTENDS Integers
VARIABLES n, k, s, o
R == [{1, 2} -> {0, 3}] \cup [{1, 2} -> {0, 4}]
Init == n = 0 /\ k = 0 /\ s = {0} /\ o = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0 /\ s' = {n % 3} /\ o' = o
Spread == n = 24 /\ n' = 25 /\ k' \in 0..3999 /\ s' = s /\ o' = o
Fail == n = 25 /\ k % 3 = 0 /\ n' = 26 /\ k' = k /\ s' = s /\ o' \in R \ {s}
Next == Up \/ Spread \/ Fail
Inv == ~(n = 25 /\ k = 3900)
====
