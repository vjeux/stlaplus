---- MODULE CountedInAFunction ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, o, v
vars == <<n, s, o, v>>
K == (((SUBSET {1, 2}) \cup (SUBSET {2, 3})) \ {{3}})
P == LET q == (((SUBSET {1, 2}) \cup (SUBSET {2, 3})) \ {{3}}) IN <<[a : q], q>>
Init == n = 0 /\ s = {0} /\ o = 0 /\ v = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ s' = {n % 3} /\ o' = 0 /\ v' = (IF n = 38 THEN [zx \in {1, 2} |-> P[1]] ELSE 0)
B == n < 60 /\ n % 10 = 9 /\ n > 30 /\ n' = n + 1 /\ s' = s /\ v' = 0 /\ o' \in P[2]
D == n < 60 /\ n % 10 = 9 /\ n <= 30 /\ n' = n + 1 /\ s' = s /\ o' = 0 /\ v' = 0
Next == A \/ B \/ D
====
