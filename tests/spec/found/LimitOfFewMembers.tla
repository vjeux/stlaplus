---- MODULE LimitOfFewMembers ----
\* With a small limit, TLC does everything: here `\cup` makes a set of 110 members.
\* options: -maxSetSize 100
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x \in 0..(n - 350) : x < 60} \cup {x \in 0..(n - 350) : x >= 100})
====
