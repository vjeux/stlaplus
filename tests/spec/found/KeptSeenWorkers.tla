---- MODULE KeptSeenWorkers ----
\* KeptSeen with four workers. After the error TLC does the state once more, for the positions. By then the others have found all next states, so nothing fails, and the exit code is another one than with one worker.
\* with a store
\* workers: 4
EXTENDS Integers, FiniteSets
VARIABLES n, a
h == [i \in 1..2 |-> n + i]
Seen(g) == g[1] > 0 /\ (n = 50 => IsFiniteSet(g))
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2
Inv == Seen(h)
====
