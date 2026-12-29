---- MODULE AskedByJavaMissed ----
\* The same, and TLC finds a violation: E is FALSE for w' = 5.
EXTENDS Integers, Sequences, TLC, Bags
VARIABLES v, w, n, out
J == INSTANCE AskedByJavaInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2 /\ n = 0 /\ out = TRUE
Next == n < 400 /\ n' = n + 1 /\ UNCHANGED <<v, w>> /\ out' = J!E(2, IF n < 300 THEN 2 ELSE 5)
Inv == out
====
