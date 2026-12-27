---- MODULE EnabledAfterList ----
(* The other way round: once TLC has listed R, <<3>> comes first and fails. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == [{1} -> {5}] \cup [{1} -> {3}]
P == <<R, 1>>
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(P[1]) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = IF ENABLED (\E i \in {n} : o' \in P[1] /\ (o'[1] = 5 \/ o'[2] = i)) THEN 1 ELSE 2 ELSE o' = 0
Next == A \/ B
====
