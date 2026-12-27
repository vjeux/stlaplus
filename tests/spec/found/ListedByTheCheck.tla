---- MODULE ListedByTheCheck ----
(* Whether the members of SUBSET Q come in order: to look at that in TLC's own object lists Q. State 19 comes before state 25, in which TLC lists Q itself, so it has to find the members of Q as they were written. *)
\* compiler: -Dstla.compile.after=5
EXTENDS Integers, FiniteSets
VARIABLES n, o
Q == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
R == SUBSET Q
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => R = R)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 10 THEN o' \in Q ELSE o' = 0
Next == A \/ B
====
