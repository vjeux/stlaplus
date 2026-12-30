---- MODULE ViolatedInTheFirstStates ----
\* One first state with four next states, and First does not hold for the last one of them. Later does not hold one step further. TLC reports First, with a trace of two states: the other workers have nothing to do before the first one has found something, and in Java they need some time to begin.
\* Here they stood still until then, and 1.27.0 gave them as much as the first one had done. So one of them came to Later before First was reported.
\* workers: 2 4 8
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 9 /\ n' = n + 1 /\ (IF n = 0 THEN k' \in 1..4 ELSE k' = k)
First == ~(n = 1 /\ k = 4)
Later == n < 2
====
