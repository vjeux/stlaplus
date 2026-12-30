---- MODULE DeadlocksWithContinue ----
\* Eight ways side by side, and a deadlock on each of them. TLC stops after the first one, with `-continue` as well. But each of its other workers goes on until the trace of the first one is out, and prints what it comes to: as many deadlocks as there are workers.
\* Until 1.29.0 this program printed one.
\* workers: 2 4 8
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k \in 0..7
Next == n < 60 /\ n' = n + 1 /\ k' = k /\ ~(n = 6 + k /\ k < 5)
====
