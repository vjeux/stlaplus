---- MODULE WideCount ----
EXTENDS Integers, FiniteSets
\* TLC fails when it has to count such a set.
VARIABLES x, s
Init == x = 0 /\ s = {1}
Next == x < 60 /\ x' = x + 1 /\ s' = IF x = 40 THEN 0..2147483647 ELSE IF x % 2 = 0 THEN x..x + 3 ELSE {x, x + 7}
Inv == x < 41 \/ Cardinality(s) > 0
====
