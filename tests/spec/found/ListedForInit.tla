---- MODULE ListedForInit ----
(* The same for the initial states. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, o
Q == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
Init == n = 0 /\ o \in SUBSET Q
A == n < 50 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0
B == n < 50 /\ n % 10 = 9 /\ n' = n + 1 /\ o' \in Q
Next == A \/ B
====
