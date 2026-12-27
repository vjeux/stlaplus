---- MODULE ListedPrints ----
(* PrintT comes once for each next state. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => (CHOOSE q \in {R} : TRUE) = (CHOOSE q \in {R} : TRUE))
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in R /\ PrintT(o') ELSE o' = 0
Next == A \/ B
====
