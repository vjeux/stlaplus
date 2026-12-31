---- MODULE OwnList ----
EXTENDS Integers, OwnLists
\* java: OwnLists
\* An operator of the user's says of {3, 1, 2} that it is sorted. TLC doesn't find 3 in it then, and the code did: a broken invariant was not found.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
C == Claims(1)
Inv == n < 40 \/ n > 43 \/ n = 40 \/ (n - 40) \in C
====
