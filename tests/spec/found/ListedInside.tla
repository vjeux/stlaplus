---- MODULE ListedInside ----
(* To compare SUBSET Q with itself, TLC compares Q, and lists it. Then the record with 1 comes first, and .b fails. The code had bits for SUBSET Q, whose members come in order in any case. *)
EXTENDS Integers, FiniteSets
VARIABLES n, o, t
Q == [a : {2}] \cup [a : {1}]
R == SUBSET Q
Init == n = 0 /\ o = 0 /\ t = {}
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ t' = {} /\ o' = 0 /\ (n = 25 => R = R)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ t' = {} /\ IF n > 30 THEN o' = IF ENABLED (\E i \in {n} : o' \in Q /\ (o' = [a |-> 2] \/ o'.b = i)) THEN 1 ELSE 2 ELSE o' = 0
Next == A \/ B
====
