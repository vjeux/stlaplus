---- MODULE ViewStepToItselfSortsNothing ----
EXTENDS Naturals, TLC
\* The step from a state to itself compares f with itself and sorts it. TLC asks about the real steps first, and there n is another one already, so it never comes to f before it fails (Live.tried).
Names == [a |-> 1, b |-> 0]
VARIABLES n, f, out
Init == n = 0 /\ f = ([b |-> 0, a |-> 0] :> 7) /\ out = 0
Next == n < 9 /\ n' = n + 1 /\ f' = ([a |-> n' % 3, b |-> 0] :> 7) /\ \E o \in {1, 2} : out' = IF o = 1 THEN <<2>> ELSE 0
vars == <<n, f, out>>
Seen == <<n, out>>
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Pro == <>(n = 30)
====
