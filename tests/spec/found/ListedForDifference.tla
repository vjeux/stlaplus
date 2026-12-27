---- MODULE ListedForDifference ----
(* The left side of a `\` is gone through, so SUBSET Q lists Q here, too. The code had bits for R. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, o
Q == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
R == (SUBSET Q) \ {{}}
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => R \subseteq R)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in Q ELSE o' = 0
Next == A \/ B
====
