---- MODULE FailsBehindOthers ----
\* One state has 4,000 next states, and the invariant fails for the 3,901st. While one worker of TLC still makes them, the others take the first ones, and the action fails there. So TLC always reports the action, and one worker alone the invariant.
\* with a store
\* workers: 4
EXTENDS Integers
VARIABLES n, k, s, o
R == [{1, 2} -> {0, 3}] \cup [{1, 2} -> {0, 4}]
Init == n = 0 /\ k = 0 /\ s = {0} /\ o = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0 /\ s' = {n % 3} /\ o' = o
Spread == n = 24 /\ n' = 25 /\ k' \in 0..3999 /\ s' = s /\ o' = o
Fail == n = 25 /\ k % 3 = 0 /\ n' = 26 /\ k' = k /\ s' = s /\ o' \in R \ {s}
Next == Up \/ Spread \/ Fail
Inv == (n = 25 /\ k = 3900) => s \subseteq R
====
