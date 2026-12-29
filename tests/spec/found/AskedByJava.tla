---- MODULE AskedByJava ----
\* Java asks the LAMBDA of SelectSeq, and says nothing of ENABLED or a prime. So in the next state v is the w of this module, and not the instance's own v: E is TRUE for all of them.
EXTENDS Integers, Sequences, TLC, Bags
VARIABLES v, w, n, out
J == INSTANCE AskedByJavaInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2 /\ n = 0 /\ out = TRUE
Next == n < 400 /\ n' = n + 1 /\ UNCHANGED <<v, w>> /\ out' = J!E(n % 3, 2)
Inv == out
====
