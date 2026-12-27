---- MODULE LookedAtInARecord ----
EXTENDS Integers, FiniteSets, TLC
K == ((SUBSET {1, 2}) \cup (SUBSET {2, 3}))
VARIABLES n, o
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ (IF n = 25 THEN o' = [a : K] ELSE o' = 0)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ (IF n > 30 THEN o' \in K ELSE o' = 0)
Next == A \/ B
Look == PrintT(<<n, o>>)
====
