---- MODULE ListedTooEarly ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
f[i \in 0..3] == IF i = 0 THEN 1 ELSE 2 * f[i - 1]
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = IF n = 50 THEN f[9] ELSE IF n = 1000 /\ f \in [0..3 -> Nat] THEN 1 ELSE 0
====
