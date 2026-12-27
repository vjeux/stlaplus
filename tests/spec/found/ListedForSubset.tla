---- MODULE ListedForSubset ----
(* To go through SUBSET Q, TLC counts the members of Q, and lists Q for that. In state 25 a next state is made for each member of SUBSET Q. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, o
Q == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
R == SUBSET Q
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ IF n = 25 THEN o' \in R ELSE o' = 0
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in Q ELSE o' = 0
Next == A \/ B
====
