---- MODULE LimitOfSubsetsInAQuantifier ----
\* The same for a quantifier: that code lists the members.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 41 /\ n' = n + 1 /\ a' = IF \A s \in {s \in SUBSET (1..15) : n = 40 \/ n \in s} : Cardinality(s) >= 0 THEN 1 ELSE 2
====
