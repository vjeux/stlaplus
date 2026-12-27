---- MODULE ListedCount ----
(* A verdict that depends on the number of next states: with too many of them the invariant was violated. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
P == [a |-> R]
Inv == TLCGet("generated") < 88
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => P.a = P.a)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in R ELSE o' = 0
Next == A \/ B
====
