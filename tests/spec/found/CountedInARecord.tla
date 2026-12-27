---- MODULE CountedInARecord ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, o, v
vars == <<n, s, o, v>>
K == (({1, 2} \X {3}) \cup ({2, 0} \X {3}))
P == LET q == (({1, 2} \X {3}) \cup ({2, 0} \X {3})) IN <<[a : q], q>>
Init == n = 0 /\ s = {0} /\ o = 0 /\ v = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ s' = {n % 3} /\ o' = 0 /\ v' = (IF n = 25 THEN P[1] ELSE 0)
B == n < 60 /\ n % 10 = 9 /\ n > 30 /\ n' = n + 1 /\ s' = s /\ v' = 0 /\ o' \in P[2]
D == n < 60 /\ n % 10 = 9 /\ n <= 30 /\ n' = n + 1 /\ s' = s /\ o' = 0 /\ v' = 0
Next == A \/ B \/ D
====
