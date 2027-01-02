---- MODULE SkippedInitialStateIsListed ----
\* TLC lists s for the fingerprint of the first state that has it, and q \in s goes through the list then. Of the 400 states that were there before code was to make them, nobody did that again (Few.behind), and three others never came: one of them violates Inv.
EXTENDS Integers
\* compiler: -Dstla.compile.first=400
VARIABLES n, s, q
Init == n \in 0..200 /\ s = [a : {3, 4}, b : {0, 1}] \cup [a : {1, 2}, b : {0, 1}] /\ (q = [a |-> 0, b |-> 0] \/ q \in s)
Next == FALSE /\ UNCHANGED <<n, s, q>>
Inv == ~(n = 44 /\ q.a = 3)
====
