---- MODULE OwnListLong ----
\* As OwnList, with enough states that there is code by itself: 1.43.0 ended with "No error has been found".
EXTENDS Integers, OwnLists
\* java: OwnLists
VARIABLES n, k, s
Init == n = 0 /\ k = 0 /\ s = {1}
Next == \/ n' = (n + 1) % 300 /\ s' = (IF n = 250 THEN Claims(1) ELSE s) /\ k' = k
        \/ k' = (k + 1) % 200 /\ UNCHANGED <<n, s>>
C == Claims(1)
Inv == n < 290 \/ n > 293 \/ n = 290 \/ ((n - 290) \in C /\ (n - 290) \in s)
====
