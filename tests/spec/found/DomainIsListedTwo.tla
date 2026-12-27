---- MODULE DomainIsListedTwo ----
\* As DomainIsListed, with two arguments.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o, f
Q == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
Init == n = 0 /\ o = 0 /\ f = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ f' = 0 /\ (n = 25 => [x, y \in Q |-> n] # <<n>>)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ f' = 0 /\ (IF n > 30 THEN o' \in Q ELSE o' = 0)
Next == A \/ B
====
