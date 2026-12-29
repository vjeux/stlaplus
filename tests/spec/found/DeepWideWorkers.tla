---- MODULE DeepWideWorkers ----
\* or: Error: TLC threw an unexpected exception.
\* or: Error: when writing the disk (StatePoolWriter.run):
\* DeepWide with four workers. While one of them adds states, the others take some, so fewer wait than with one worker, and TLC does not have to write them to the disk, which it can't after so many steps.
\* workers: 4
EXTENDS Integers
VARIABLES n, k
N == 33000
W == 9000
Init == n = 0 /\ k = 0
Up == n < N /\ n' = n + 1 /\ k' = 0
Fan == n = N /\ k = 0 /\ k' \in 1..W /\ n' = n
On == n = N /\ k # 0 /\ n' = N + 1 /\ k' = k
Next == Up \/ Fan \/ On
Inv == n >= 0
====
