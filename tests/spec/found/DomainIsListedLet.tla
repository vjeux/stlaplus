---- MODULE DomainIsListedLet ----
\* As DomainIsListed, for a function with a name.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o, f
Q == (({1, 2} \X {3}) \cup ({2, 0} \X {3}))
Init == n = 0 /\ o = 0 /\ f = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ f' = 0 /\ (n = 25 => LET g == [x \in Q |-> x[1]] IN g[<<1, 3>>] = 1 /\ g # <<n>>)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ f' = 0 /\ (IF n > 30 THEN o' \in Q ELSE o' = 0)
Next == A \/ B
====
