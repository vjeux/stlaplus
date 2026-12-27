---- MODULE HiddenInEvalFunction ----
(* The same with the number of next states. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, o
P == IF n < 0 THEN <<>> ELSE TLCEval([i \in 1..2 |-> UNION {SUBSET {1, 2}, SUBSET {2, 3}}])
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 7 => Cardinality(P[1]) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ o' \in P[1]
Next == A \/ B
====
