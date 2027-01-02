---- MODULE SkippedInitialStateWithAMemberTwice ----
\* As SkippedInitialStateIsListed, with a member that both sides have: without a list it gives two states. Only the number of generated states was wrong.
EXTENDS Integers
\* compiler: -Dstla.compile.first=400
VARIABLES n, s, q
Init == n \in 0..200 /\ s = [a : {n % 3}, b : {1, 0}] \cup [a : {n % 2}, b : {0, 1}] /\ (q = [a |-> 0, b |-> 0] \/ q \in s)
Next == FALSE /\ UNCHANGED <<n, s, q>>
====
