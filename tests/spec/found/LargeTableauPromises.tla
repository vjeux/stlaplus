---- MODULE LargeTableauPromises ----
\* A tableau with more than 64 nodes. Only in the last state all promises are kept. What was found out about the others must not count for it, also if there is only room for two of them.
\* compiler: -Dstla.compile.seen=2
EXTENDS Integers
VARIABLES n
Init == n = 0
Next == n < 5 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Not == ~(/\ (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2) /\ (n = 2 ~> n = 3)
         /\ (n = 3 ~> n = 4) /\ (n = 4 ~> n = 5))
====
