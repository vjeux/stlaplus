---- MODULE WrittenDomainAskedAgain ----
\* The same after somebody has sorted the record: then TLC looks by halves, and another name is in the error, the one in the middle.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> i, aa |-> i]
S(i) == [aa |-> i, bb |-> i, cc |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = TRUE
Next == n < 3 /\ n' = n + 1 /\ \E r \in {R(n)} : \E s \in {r = S(n)} : out' = IF n = 2 THEN 3 \in DOMAIN r ELSE s
====
