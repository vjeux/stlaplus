---- MODULE StringOrder ----
\* TLC has strings in the order in which they were made: CHOOSE takes the one that came first. Which one that is depends on the order of the states here, so nobody may make one of them ahead of time.
EXTENDS Naturals, Sequences, TLC, FiniteSets
VARIABLES n, s, c
L == <<"a", "b", "c", "d">>
Init == n = 0 /\ s = {} /\ c = "none"
Add(i) == /\ n < 7 /\ (n * i) % 3 # 1 /\ n' = n + 1
          /\ s' = (IF Cardinality(s) > 3 THEN {} ELSE s) \cup {L[1 + ((n * 3 + i) % 4)] \o L[1 + ((i * 7) % 4)]}
          /\ c' = CHOOSE x \in s' : TRUE
Next == \E i \in 1..5 : Add(i)
Inv == ~(n = 7 /\ c = "cd" /\ Cardinality(s) = 2 /\ "ab" \in s)
====
