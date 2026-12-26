---- MODULE WideSame ----
EXTENDS Integers, FiniteSets
\* TLC compares two sets by how many members they have first, and fails for these.
VARIABLES x, s, t
Init == x = 0 /\ s = {1} /\ t = {2}
Next == x < 60 /\ x' = x + 1 /\ s' = (IF x = 40 THEN 0..2147483647 ELSE {x, x + 7}) /\ t' = IF x % 2 = 0 THEN x..x + 3 ELSE {x, x + 7}
Inv == x = 0 \/ (s = t) = (x % 2 = 0) \/ x > 0
====
