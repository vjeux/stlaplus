---- MODULE OwnListInAState ----
EXTENDS Integers, OwnLists
\* java: OwnLists
\* The same for a list that comes into a state in the middle of the search.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
S == IF n < 30 THEN {1, 2, 3} ELSE Claims(1)
Inv == n < 40 \/ n > 43 \/ n = 40 \/ (n - 40) \in S
====
