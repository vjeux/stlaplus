---- MODULE LargeTableauLater ----
\* A tableau with more than 64 nodes. m = 1 holds for one state, then it does not, and then it does for ever. So a behavior has to go on with the second node that the state with n = 1 goes with: the first one says that m = 1 stays from here on.
\* count: components: not enough
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m = 0
Next == n < 5 /\ n' = n + 1 /\ m' = IF n' \in {1, 4, 5} THEN 1 ELSE 0
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Turns == (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2) /\ (n = 2 ~> n = 3)
Not == ~(Turns /\ <>(m = 1 /\ [](m = 1)))
====
