---- MODULE FailsInFrontOfOthers ----
(* 450 states of one level: the 100th fails, and what comes out of the 180th violates the invariant. While one worker of TLC fails, the others don't come that far, so TLC with four workers reports the error. Here they got the time for 150 states, and the invariant was reported. *)
\* with a store
\* workers: 4
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Up == n < 24 /\ n' = n + 1 /\ k' = 0
Spread == n = 24 /\ n' = 25 /\ k' \in 1..450
Go == n = 25 /\ n' = 26 /\ k' = k
Use == n = 26 /\ n' = 27 /\ k' = k /\ (k = 100 => 1 + "x" = 2)
Next == Up \/ Spread \/ Go \/ Use
Inv == n # 27 \/ k # 180
====
