---- MODULE ListedInAStateByName ----
EXTENDS Integers, FiniteSets
VARIABLES n, o, p
K == UNION {SUBSET {1, 2}, SUBSET {2, 3}}
Op(S) == S
A == ~(n % 8 = 7) /\ n < 60 /\ n' = n + 1 /\ (LET z == K IN IF n = 16 THEN o' = z ELSE o' = {}) /\ p' = 0
B == n % 8 = 7 /\ n < 60 /\ n' = n + 1 /\ o' = o /\ p' \in K
Init == n = 0 /\ o = {} /\ p = 0
Next == B \/ A
====
