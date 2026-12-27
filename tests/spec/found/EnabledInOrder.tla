---- MODULE EnabledInOrder ----
(* ENABLED ends at the first member of R for which there is a next state. As written, <<5>> comes first, and x[2] fails. With a list, <<3>> comes first. The code had always gone through the list. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == [{1} -> {5}] \cup [{1} -> {3}]
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => TRUE)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = IF ENABLED (o' \in R /\ (o'[1] = 3 \/ o'[2] = n)) THEN 1 ELSE 2 ELSE o' = 0
Next == A \/ B
====
