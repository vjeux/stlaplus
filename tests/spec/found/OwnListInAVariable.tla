---- MODULE OwnListInAVariable ----
EXTENDS Integers, OwnLists
\* java: OwnLists
\* An operator of the user's says of {3, 1, 2} that it is sorted. Here the list comes into a variable: the store put it into its row, and TLC no longer had its own.
VARIABLES n, s
Init == n = 0 /\ s = {1, 2, 3}
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Claims(1) ELSE s
Inv == n < 40 \/ 3 \in s
====
