---- MODULE TypedValues ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
CONSTANTS T_a, T_b
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = IF n > 50 /\ Nat \in {T_a, T_b} THEN 1 ELSE 0
====
