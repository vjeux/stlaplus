---- MODULE ListedNotYet ----
(* TLC makes F(0) anew each time, so it never has a list, and fails in state 39. Here one object of it was kept, the comparison in state 0 had listed it, and the string was simply not in it: an error was missing. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
F(z) == {x \in (SUBSET {1, 2}) \cup (SUBSET {2, 3}) : Cardinality(x) > 7}
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = IF F(0) = {n % 3} THEN 1 ELSE 2
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ o' = IF n > 30 THEN (IF n > 3 THEN "a" ELSE "b") \in F(0) ELSE 0
Next == A \/ B
====
