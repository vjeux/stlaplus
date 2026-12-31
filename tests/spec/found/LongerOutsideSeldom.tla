---- MODULE LongerOutsideSeldom ----
(* The same without Slow, and with fewer states: TLC has little to do for the states that lead to one outside of the constraint, less than it takes to write all code again. So everything stays as it is. *)
EXTENDS Integers, Sequences
VARIABLES q, k, m, n
\* form of q: sequence of 4 x 0..1
\* count: total: 211 by code, 200 with TLC, entered 1 times, 0 initial states by code
Init == q = <<>> /\ k = 0 /\ m = 0 /\ n = 0
Next == \/ n < 5 /\ n' = n + 1 /\ q' = Append(q, (k + m) % 2) /\ UNCHANGED <<k, m>>
        \/ k < 3 /\ k' = k + 1 /\ UNCHANGED <<q, m, n>>
        \/ m < 3 /\ m' = m + 1 /\ UNCHANGED <<q, k, n>>
Inside == n < 5
====
