---- MODULE DeepWide ----
\* or: Error: TLC threw an unexpected exception.
\* or: Error: when writing the disk (StatePoolWriter.run):
\* long states
(* Which error comes first: the thread that writes the queue and the worker that waits for it can both find the state that is too deep. And the file of -dump ends wherever TLC was when the other thread has ended the program. *)
(* More than 32,767 steps, and then so many states wait that TLC has to write some of them to the disk: it can't, and says so. *)
EXTENDS Integers
CONSTANTS N, W
VARIABLES n, k
Init == n = 0 /\ k = 0
Up == n < N /\ n' = n + 1 /\ k' = 0
Fan == n = N /\ k = 0 /\ k' \in 1..W /\ n' = n
On == n = N /\ k # 0 /\ n' = N + 1 /\ k' = k
Next == Up \/ Fan \/ On
Inv == n >= 0
====
