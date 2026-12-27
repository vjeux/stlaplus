---- MODULE DomainIsListed ----
\* TLC counts the domain of a function before it makes a list of all values. So Q has a list from then on, and x' \in Q has each member only once.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o, f
Q == (({1, 2} \X {3}) \cup ({2, 0} \X {3}))
Init == n = 0 /\ o = 0 /\ f = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ f' = 0 /\ (n = 25 => [<<x, y>> \in Q |-> x + y] # <<n>>)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ f' = 0 /\ (IF n > 30 THEN o' \in Q ELSE o' = 0)
Next == A \/ B
====
