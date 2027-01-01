---- MODULE NestedWithItself ----
EXTENDS Integers
\* TLC keeps v \cup v as it was written, and lists it once. The set has the one before in it twice, as the same object, and that one the one before. Our compiler copied it part by part: after 30 steps it came to no end.
VARIABLES n, v
Init == n = 0 /\ v = SUBSET {1}
Next == n < 100 /\ n' = n + 1 /\ v' = v \cup v
====
