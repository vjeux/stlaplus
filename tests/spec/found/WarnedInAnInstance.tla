---- MODULE WarnedInAnInstance ----
\* TLC warns that w was changed: it compares v, which stands in place of the instance's w, with the instance's own w in the next state. The evaluator that answers questions of the code looked at the w of this module. That one has the same value as the next state's, so it didn't stop in front of the warning, and printed it itself. TLC prints its first warning twice, and here it came once.
\* warnings
EXTENDS Integers
VARIABLES v, w, n, out
J == INSTANCE WarnedInAnInstanceInst WITH v <- w, w <- v
Init == v \in 0..2 /\ w \in 0..2 /\ n = 0 /\ out = TRUE
Next == n < 40 /\ n' = n + 1 /\ v' = (v + 1) % 3 /\ w' = (w + v) % 3 /\ out' = IF n < 30 THEN TRUE ELSE J!One(1, 2)
====
