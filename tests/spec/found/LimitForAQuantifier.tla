---- MODULE LimitForAQuantifier ----
\* A quantifier over such a filter lists it, too.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE IF \A y \in {x \in 0..(n + 19501) : x % 7 # 9} : y >= 0 THEN 1 ELSE 2
====
