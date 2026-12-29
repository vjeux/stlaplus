---- MODULE EnabledInEnabledMissed ----
\* The same, and TLC finds a violation.
EXTENDS Integers
VARIABLES x, y, n, out
J == INSTANCE EnabledInEnabledInst WITH v <- y, w <- x
Init == x = 5 /\ y = 5 /\ n = 0 /\ out = TRUE
Next == n < 1500 /\ n' = n + 1 /\ UNCHANGED <<x, y>> /\ out' = (J!Tuple(2, 5) \/ n < 1200)
Inv == out
====
