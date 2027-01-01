---- MODULE KeptWithEqualMembers ----
EXTENDS Integers
\* The constraint sees the set before TLC sorts it, with both members. One of them can't be compared with what it asks for, and TLC ends with an error (Questions.loses).
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = [a : {{7}}]
Next == n < 900 /\ n' = n + 1 /\ v' = IF n = 850 THEN [a : {[z \in {1, 2} |-> 1], <<1, 1>>}] ELSE v
Con == n # 851 \/ [a |-> [z \in {m1, m2} |-> 1]] \in v \/ TRUE
====
