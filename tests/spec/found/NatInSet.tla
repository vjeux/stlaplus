---- MODULE NatInSet ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
CONSTANTS m1, m2
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = IF n > 50 /\ (Nat \in {m1, 3, m2} \/ {Nat} \subseteq {1, m1}) THEN 1 ELSE 0
====
