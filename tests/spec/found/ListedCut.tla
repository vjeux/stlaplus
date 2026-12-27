---- MODULE ListedCut ----
(* The same for R as a part of `\` and of `\cap`, reached by CHOOSE. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == ((SUBSET {1, 2}) \cup (SUBSET {2, 3})) \ {{3}}
T == ((SUBSET {1, 2}) \cup (SUBSET {2, 3})) \cap (SUBSET {1, 2, 3})
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => (CHOOSE q \in {R} : TRUE) # {{n}} /\ (CHOOSE q \in {T} : TRUE) # {{n}})
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in R \/ o' \in T ELSE o' = 0
Next == A \/ B
====
