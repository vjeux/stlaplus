---- MODULE SmallSets ----
\* options: -maxSetSize 10
EXTENDS Naturals
VARIABLES n, x
Init == n = 0 /\ x = {}
Next == n < 40 /\ n' = n + 1 /\ x' = IF n < 14 THEN {n} ELSE x \cup {n - 14}
====
