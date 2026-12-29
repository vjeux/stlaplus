---- MODULE LimitInNext ----
\* TLC lists the filter before it takes the first next state from it.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ IF n < 499 THEN a' = 0 ELSE a' \in {x \in 0..(n + 19501) : x % 7 # 9}
====
