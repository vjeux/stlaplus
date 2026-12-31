---- MODULE LongerOutside ----
(* Many states lead to one outside of the constraint, and q is longer there than in any state inside. TLC never asks for such a state, so nobody noticed that q had no place, and TLC did every state that leads to one, half of the 10,000 here. As soon as that takes more than to write all rows and all code again, q gets room for five elements. Slow makes it
   worth it: TLC goes through 200 numbers there. With q comes how long it is, so the analysis can't know how long q gets. *)
EXTENDS Integers, Sequences
VARIABLES q, k, m, n
\* form of q: sequence of 4 x 0..1
\* count: total: 9942 by code, 17 with TLC, entered 1 times, 0 initial states by code
Slow == \A x \in 1..200 : x + k > m - 20
Init == q = <<>> /\ k = 0 /\ m = 0 /\ n = 0
Next == \/ n < 5 /\ n' = n + 1 /\ Slow /\ q' = Append(q, (k + m) % 2) /\ UNCHANGED <<k, m>>
        \/ k < 17 /\ k' = k + 1 /\ UNCHANGED <<q, m, n>>
        \/ m < 17 /\ m' = m + 1 /\ UNCHANGED <<q, k, n>>
Inside == n < 5
====
