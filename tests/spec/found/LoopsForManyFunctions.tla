---- MODULE LoopsForManyFunctions ----
\* 1..n is known here, because n is 5 in all of these states, and q' gets 3,125 functions in loops. The first one that is wrong decides which trace TLC prints, so the loops have to keep its order.
EXTENDS Integers
VARIABLES q, n, k
Init == q = [i \in 1..2 |-> 0] /\ n = 5 /\ k = 0
Next == /\ k < 3 /\ k' = k + 1 /\ n' = n
        /\ q' \in [1..n -> 1..n]
        /\ \A i \in 1..n : \A j \in 2..n : i < j => q'[i] # q'[j] /\ q'[i] + i - j # q'[j] /\ q'[i] - i + j # q'[j]
Inv == k = 3 => q[1] < 4
====
