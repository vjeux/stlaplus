---- MODULE WrittenDomainAsked ----
\* 3 is compared with the names one after the other if nobody has sorted the record yet: the first one of the text is in the error.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, bb |-> i, aa |-> i]
Init == First.aa = 0 /\ n = 0 /\ out = TRUE
Next == n < 3 /\ n' = n + 1 /\ out' = IF n = 2 THEN 3 \in DOMAIN R(n) ELSE "bb" \in DOMAIN R(n)
====
