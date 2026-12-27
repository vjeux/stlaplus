---- MODULE FailsBesideOthers ----
\* Four ways side by side. At n = 3 the first one fails, and one step later another one violates the invariant. While one worker of TLC fails, the others go on, so TLC always reports the invariant. One worker alone would report the error.
\* Without a store each worker has code of its own, and then the error can come first. TLC only ends like that if its workers are held up.
\* with a store
\* workers: 4
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n' = n + 1 /\ k' = k /\ (IF n = 3 /\ k = 0 THEN n = {} ELSE TRUE)
Inv == ~(k = 1 /\ n >= 4)
====
