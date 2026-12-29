---- MODULE LimitOfAnImage ----
\* The image has seven members only, but TLC puts 20,001 into its list before it drops equal ones.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x % 7 : x \in 0..(n + 19501)})
====
