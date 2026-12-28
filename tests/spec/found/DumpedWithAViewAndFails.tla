---- MODULE DumpedWithAViewAndFails ----
\* Without -dump TLC keeps f as it was written here, since the VIEW doesn't have it, and the error says it in one way. With -dump it has listed f to write it, and the error says it in another way.
EXTENDS Integers
VARIABLES n, f
Init == n = 0 /\ f = [p \in {1, 2} \X {1} |-> 1]
Next == n < 4 /\ n' = n + 1 /\ f' = [p \in {1, 2} \X {1} |-> 1]
Inv == n < 2 \/ f[3, 1] = 1
Vw == n
====
